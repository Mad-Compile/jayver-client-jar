package dev.jayver.client.fabric26.screen;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;

/**
 * Lightweight asynchronous background player for big-endian {@code JVF1}
 * animated title backdrops (concatenated baseline RGB JPEG frames with a
 * frame offset table).
 *
 * <p><b>Zero render-thread hitch:</b> {@link #open} performs only a cheap
 * resource existence lookup; reading {@code stream.readAllBytes()}, parsing
 * the header/index, allocating native buffers, and decoding all JPEG frames
 * happen on the {@code Jayver-JVF-Decoder} daemon thread. The render thread
 * only copies decoded RGBA bytes and calls {@link DynamicTexture#upload()}
 * when a new frame arrives. GPU texture registration and release always run
 * on the render thread even if {@link #close()} or {@link #closeActive()}
 * is invoked from another thread.</p>
 */
public final class JvfBackgroundPlayer implements AutoCloseable {

    private static final int MAGIC_JVF1 = ('J' << 24) | ('V' << 16) | ('F' << 8) | '1';
    private static final int HEADER_BYTES = 20;
    private static final int MAX_DIM = 4096;
    private static final int MAX_FPS = 120;

    private final Resource resource;
    private final TextureManager textureManager;
    private final Identifier textureId;

    // Populated off-thread before decodedFrame >= 0 (synchronized by frameLock).
    private volatile int width;
    private volatile int height;
    private int rgbaByteCount;

    // Native buffers owned by refCount (1 = worker thread, 1 = owner close()).
    // Protected by frameLock during initialization so close() never races with allocation.
    private ByteBuffer fileBuffer;
    private ByteBuffer rgbaBuffer;
    private long rgbaAddress;
    private final AtomicInteger refCount = new AtomicInteger(2);

    private final Object frameLock = new Object();
    private int decodedFrame = -1;
    private int uploadedFrame = -1;

    private final AtomicBoolean running = new AtomicBoolean(true);
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private volatile boolean paused;
    private volatile boolean failed;
    private final Thread worker;

    // Render-thread texture ownership (volatile so off-thread close() sees registered state).
    private volatile LinearDynamicTexture texture;
    private long pixelAddress;

    // Render-thread only: tracks which player currently owns textureId in TextureManager.
    private static JvfBackgroundPlayer registeredOwner;

    private static final java.util.concurrent.atomic.AtomicReference<JvfBackgroundPlayer> ACTIVE =
            new java.util.concurrent.atomic.AtomicReference<>();

    private JvfBackgroundPlayer(Resource resource, TextureManager textureManager, Identifier textureId) {
        this.resource = resource;
        this.textureManager = textureManager;
        this.textureId = textureId;

        JvfBackgroundPlayer prev = ACTIVE.getAndSet(this);
        if (prev != null) {
            prev.close();
        }
        this.worker = new Thread(this::loadAndDecodeLoop, "Jayver-JVF-Decoder");
        this.worker.setDaemon(true);
        this.worker.setPriority(Math.max(Thread.MIN_PRIORITY, Thread.NORM_PRIORITY - 1));
        this.worker.start();
    }

    /** Guarantees title video decoding stops and GPU/native buffers release safely when entering a world. */
    public static void closeActive() {
        JvfBackgroundPlayer current = ACTIVE.getAndSet(null);
        if (current != null) {
            current.close();
        }
    }

    /**
     * Checks resource presence cheaply on the calling thread and kicks off
     * asynchronous loading and decoding on a daemon thread. Returns {@code null}
     * only if the resource does not exist.
     */
    public static JvfBackgroundPlayer open(ResourceManager resourceManager,
                                           TextureManager textureManager,
                                           Identifier resourceId,
                                           Identifier textureId) {
        Optional<Resource> resource = resourceManager.getResource(resourceId);
        if (resource.isEmpty()) {
            return null;
        }
        return new JvfBackgroundPlayer(resource.get(), textureManager, textureId);
    }

    /** Pauses or resumes background JPEG decoding (e.g. when window loses focus). */
    public void setPaused(boolean paused) {
        this.paused = paused;
    }

    public boolean isFailed() {
        return failed;
    }

    public boolean hasFrame() {
        return texture != null;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    /**
     * Render-thread entry point: uploads a new frame only if the background
     * decoder has advanced, and returns the registered texture id (or
     * {@code null} before frame {@code 0} has finished decoding).
     */
    public Identifier updateAndGetTexture() {
        if (closed.get() || failed || !RenderSystem.isOnRenderThread()) {
            return null;
        }
        boolean shouldUpload = false;
        int targetFrame;
        LinearDynamicTexture texToUpload = null;
        synchronized (frameLock) {
            if (closed.get() || failed) {
                return null;
            }
            targetFrame = decodedFrame;
            if (targetFrame >= 0 && targetFrame != uploadedFrame && rgbaAddress != 0L) {
                LinearDynamicTexture tex = texture;
                if (tex == null) {
                    NativeImage image = new NativeImage(NativeImage.Format.RGBA, width, height, false);
                    pixelAddress = image.getPointer();
                    tex = new LinearDynamicTexture("jayver_title_bg_jvf", image);
                    texture = tex;
                    registeredOwner = this;
                    textureManager.register(textureId, tex);
                }
                MemoryUtil.memCopy(rgbaAddress, pixelAddress, rgbaByteCount);
                texToUpload = tex;
                shouldUpload = true;
            }
        }
        if (shouldUpload && texToUpload != null && !closed.get()) {
            texToUpload.upload();
            uploadedFrame = targetFrame;
        }
        return (!closed.get() && texture != null) ? textureId : null;
    }

    @Override
    public void close() {
        ACTIVE.compareAndSet(this, null);
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        running.set(false);
        worker.interrupt();
        if (RenderSystem.isOnRenderThread()) {
            releaseTextureOnRenderThread();
        } else {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null) {
                mc.schedule(this::releaseTextureOnRenderThread);
            }
        }
        releaseRef();
    }

    private void releaseTextureOnRenderThread() {
        LinearDynamicTexture tex;
        synchronized (frameLock) {
            tex = texture;
            texture = null;
            pixelAddress = 0L;
        }
        if (tex == null) {
            return;
        }
        if (registeredOwner == this) {
            registeredOwner = null;
            textureManager.release(textureId);
        } else {
            tex.close();
        }
    }

    private void loadAndDecodeLoop() {
        try {
            byte[] raw;
            try (InputStream stream = resource.open()) {
                if (!running.get()) {
                    return;
                }
                raw = stream.readAllBytes();
            } catch (IOException ex) {
                failed = true;
                return;
            }
            if (!running.get() || raw.length < HEADER_BYTES) {
                if (running.get()) failed = true;
                return;
            }

            int magic = readIntBE(raw, 0);
            if (magic != MAGIC_JVF1) {
                failed = true;
                return;
            }
            int w = readIntBE(raw, 4);
            int h = readIntBE(raw, 8);
            int fps = readIntBE(raw, 12);
            int frameCount = readIntBE(raw, 16);
            if (w <= 0 || h <= 0 || w > MAX_DIM || h > MAX_DIM
                    || fps <= 0 || fps > MAX_FPS || frameCount <= 0) {
                failed = true;
                return;
            }
            long rgbaSize = (long) w * h * 4L;
            long indexEnd = HEADER_BYTES + (long) frameCount * 8L;
            if (rgbaSize > Integer.MAX_VALUE || indexEnd > raw.length) {
                failed = true;
                return;
            }

            int[] offsets = new int[frameCount];
            int[] lengths = new int[frameCount];
            for (int i = 0; i < frameCount; i++) {
                int entryPos = HEADER_BYTES + i * 8;
                long off = Integer.toUnsignedLong(readIntBE(raw, entryPos));
                long len = Integer.toUnsignedLong(readIntBE(raw, entryPos + 4));
                if (len == 0 || off + len > raw.length) {
                    failed = true;
                    return;
                }
                offsets[i] = (int) off;
                lengths[i] = (int) len;
            }

            if (!running.get()) {
                return;
            }

            ByteBuffer localFileBuf = MemoryUtil.memAlloc(raw.length);
            localFileBuf.put(raw).flip();
            ByteBuffer localRgbaBuf = MemoryUtil.memAlloc((int) rgbaSize);
            long localRgbaAddr = MemoryUtil.memAddress(localRgbaBuf);

            synchronized (frameLock) {
                if (!running.get()) {
                    MemoryUtil.memFree(localRgbaBuf);
                    MemoryUtil.memFree(localFileBuf);
                    return;
                }
                this.width = w;
                this.height = h;
                this.rgbaByteCount = (int) rgbaSize;
                this.fileBuffer = localFileBuf;
                this.rgbaBuffer = localRgbaBuf;
                this.rgbaAddress = localRgbaAddr;
            }

            decodeFrames(localFileBuf, w, h, fps, frameCount, offsets, lengths, localRgbaAddr);
        } catch (Throwable ignored) {
            failed = true;
        } finally {
            releaseRef();
        }
    }

    private void decodeFrames(ByteBuffer localFileBuf, int w, int h, int fps, int frameCount,
                              int[] offsets, int[] lengths, long localRgbaAddr) {
        ByteBuffer slice = localFileBuf.duplicate();
        long frameIntervalNs = 1_000_000_000L / fps;
        long nextFrameAt = System.nanoTime();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer xBuf = stack.mallocInt(1);
            IntBuffer yBuf = stack.mallocInt(1);
            IntBuffer compBuf = stack.mallocInt(1);

            for (int i = 0; i < frameCount && running.get(); i++) {
                boolean wasPaused = false;
                while (paused && running.get()) {
                    wasPaused = true;
                    LockSupport.parkNanos(100_000_000L);
                    if (Thread.interrupted() && !running.get()) {
                        return;
                    }
                }
                if (!running.get()) {
                    return;
                }
                if (wasPaused) {
                    nextFrameAt = System.nanoTime();
                }
                if (i > 0 && !wasPaused) {
                    nextFrameAt += frameIntervalNs;
                    long nowNs = System.nanoTime();
                    if (nowNs - nextFrameAt > frameIntervalNs * 2L) {
                        nextFrameAt = nowNs;
                    }
                    long sleepNs = nextFrameAt - nowNs;
                    while (sleepNs > 0L && running.get() && !paused) {
                        LockSupport.parkNanos(Math.min(sleepNs, 100_000_000L));
                        if (Thread.interrupted() && !running.get()) {
                            return;
                        }
                        sleepNs = nextFrameAt - System.nanoTime();
                    }
                    if (!running.get()) {
                        return;
                    }
                    if (paused) {
                        i--;
                        continue;
                    }
                }

                int off = offsets[i];
                int len = lengths[i];
                slice.limit(off + len).position(off);
                ByteBuffer pixels = STBImage.stbi_load_from_memory(slice, xBuf, yBuf, compBuf, 4);
                if (pixels == null) {
                    continue;
                }
                try {
                    if (xBuf.get(0) == w && yBuf.get(0) == h && running.get()) {
                        long srcAddr = MemoryUtil.memAddress(pixels);
                        synchronized (frameLock) {
                            if (running.get()) {
                                MemoryUtil.memCopy(srcAddr, localRgbaAddr, rgbaByteCount);
                                decodedFrame = i;
                            }
                        }
                    }
                } finally {
                    STBImage.stbi_image_free(pixels);
                }
            }
        }
    }

    private void releaseRef() {
        if (refCount.decrementAndGet() == 0) {
            ByteBuffer r;
            ByteBuffer f;
            synchronized (frameLock) {
                r = rgbaBuffer;
                f = fileBuffer;
                rgbaBuffer = null;
                fileBuffer = null;
                rgbaAddress = 0L;
            }
            if (r != null) {
                MemoryUtil.memFree(r);
            }
            if (f != null) {
                MemoryUtil.memFree(f);
            }
        }
    }

    private static int readIntBE(byte[] data, int off) {
        return ((data[off] & 0xFF) << 24)
                | ((data[off + 1] & 0xFF) << 16)
                | ((data[off + 2] & 0xFF) << 8)
                | (data[off + 3] & 0xFF);
    }

    /** DynamicTexture configured with bilinear clamp-to-edge sampling. */
    private static final class LinearDynamicTexture extends DynamicTexture {
        LinearDynamicTexture(String label, NativeImage image) {
            super(() -> label, image);
            this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }
}
