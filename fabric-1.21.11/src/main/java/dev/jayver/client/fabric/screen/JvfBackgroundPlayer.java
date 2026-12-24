package dev.jayver.client.fabric.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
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
 * Lightweight background player for big-endian {@code JVF1} animated title
 * backdrops (concatenated baseline RGB JPEG frames with a frame offset table).
 *
 * <p>All JPEG decoding happens on a single daemon thread via LWJGL's bundled
 * {@link STBImage#stbi_load_from_memory} into a single reusable native RGBA
 * buffer. The render thread only copies bytes and calls
 * {@link NativeImageBackedTexture#upload()} when the decoded frame index
 * advances — zero render-thread decoding and zero per-frame allocations.</p>
 *
 * <p>Playback plays smoothly once from frame {@code 0} to
 * {@code frameCount - 1} at the header {@code fps}, then holds cleanly on the
 * final frame so the worker thread exits and CPU usage drops to zero.</p>
 */
public final class JvfBackgroundPlayer implements AutoCloseable {

    private static final int MAGIC_JVF1 = ('J' << 24) | ('V' << 16) | ('F' << 8) | '1';
    private static final int HEADER_BYTES = 20;
    private static final int MAX_DIM = 4096;
    private static final int MAX_FPS = 120;

    private final TextureManager textureManager;
    private final Identifier textureId;
    private final int width;
    private final int height;
    private final int fps;
    private final int frameCount;
    private final int[] offsets;
    private final int[] lengths;
    private final int rgbaByteCount;

    // Native buffers owned by refCount (1 = worker thread, 1 = owner close()).
    private final ByteBuffer fileBuffer;
    private final ByteBuffer rgbaBuffer;
    private final long rgbaAddress;
    private final AtomicInteger refCount = new AtomicInteger(2);

    private final Object frameLock = new Object();
    private int decodedFrame = -1;
    private int uploadedFrame = -1;

    private final AtomicBoolean running = new AtomicBoolean(true);
    private volatile boolean paused;
    private final Thread worker;

    /** Pauses or resumes background JPEG decoding (e.g. when window loses focus). */
    public void setPaused(boolean paused) {
        this.paused = paused;
    }

    // Render-thread only.
    private LinearDynamicTexture texture;
    private long pixelAddress;
    private boolean closed;

    private JvfBackgroundPlayer(TextureManager textureManager, Identifier textureId,
                                int width, int height, int fps, int frameCount,
                                int[] offsets, int[] lengths, ByteBuffer fileBuffer) {
        this.textureManager = textureManager;
        this.textureId = textureId;
        this.width = width;
        this.height = height;
        this.fps = fps;
        this.frameCount = frameCount;
        this.offsets = offsets;
        this.lengths = lengths;
        this.rgbaByteCount = width * height * 4;
        this.fileBuffer = fileBuffer;
        this.rgbaBuffer = MemoryUtil.memAlloc(this.rgbaByteCount);
        this.rgbaAddress = MemoryUtil.memAddress(this.rgbaBuffer);

        this.worker = new Thread(this::decodeLoop, "Jayver-JVF-Decoder");
        this.worker.setDaemon(true);
        this.worker.setPriority(Math.max(Thread.MIN_PRIORITY, Thread.NORM_PRIORITY - 1));
        this.worker.start();
    }

    /**
     * Loads and starts a {@link JvfBackgroundPlayer} for {@code resourceId}, or
     * returns {@code null} if the resource is missing or invalid.
     */
    public static JvfBackgroundPlayer open(ResourceManager resourceManager,
                                           TextureManager textureManager,
                                           Identifier resourceId,
                                           Identifier textureId) {
        Optional<Resource> resource = resourceManager.getResource(resourceId);
        if (resource.isEmpty()) {
            return null;
        }
        byte[] raw;
        try (InputStream stream = resource.get().getInputStream()) {
            raw = stream.readAllBytes();
        } catch (IOException ignored) {
            return null;
        }
        if (raw.length < HEADER_BYTES) {
            return null;
        }

        int magic = readIntBE(raw, 0);
        if (magic != MAGIC_JVF1) {
            return null;
        }
        int width = readIntBE(raw, 4);
        int height = readIntBE(raw, 8);
        int fps = readIntBE(raw, 12);
        int frameCount = readIntBE(raw, 16);
        if (width <= 0 || height <= 0 || width > MAX_DIM || height > MAX_DIM
                || fps <= 0 || fps > MAX_FPS || frameCount <= 0) {
            return null;
        }
        long rgbaSize = (long) width * height * 4L;
        if (rgbaSize > Integer.MAX_VALUE) {
            return null;
        }
        long indexEnd = HEADER_BYTES + (long) frameCount * 8L;
        if (indexEnd > raw.length) {
            return null;
        }

        int[] offsets = new int[frameCount];
        int[] lengths = new int[frameCount];
        for (int i = 0; i < frameCount; i++) {
            int entryPos = HEADER_BYTES + i * 8;
            long off = Integer.toUnsignedLong(readIntBE(raw, entryPos));
            long len = Integer.toUnsignedLong(readIntBE(raw, entryPos + 4));
            if (len == 0 || off + len > raw.length) {
                return null;
            }
            offsets[i] = (int) off;
            lengths[i] = (int) len;
        }

        ByteBuffer fileBuffer = MemoryUtil.memAlloc(raw.length);
        fileBuffer.put(raw).flip();
        return new JvfBackgroundPlayer(textureManager, textureId, width, height, fps, frameCount,
                offsets, lengths, fileBuffer);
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
        if (closed) {
            return null;
        }
        boolean shouldUpload = false;
        int targetFrame;
        synchronized (frameLock) {
            targetFrame = decodedFrame;
            if (targetFrame >= 0 && targetFrame != uploadedFrame) {
                if (texture == null) {
                    NativeImage image = new NativeImage(NativeImage.Format.RGBA, width, height, false);
                    pixelAddress = image.imageId();
                    texture = new LinearDynamicTexture("jayver_title_bg_jvf", image);
                    textureManager.registerTexture(textureId, texture);
                }
                MemoryUtil.memCopy(rgbaAddress, pixelAddress, rgbaByteCount);
                shouldUpload = true;
            }
        }
        if (shouldUpload && texture != null) {
            texture.upload();
            uploadedFrame = targetFrame;
        }
        return texture != null ? textureId : null;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        running.set(false);
        worker.interrupt();
        if (texture != null) {
            textureManager.destroyTexture(textureId);
            texture = null;
            pixelAddress = 0L;
        }
        releaseRef();
    }

    private void decodeLoop() {
        ByteBuffer slice = fileBuffer.duplicate();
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
                        i--; // Retry same frame after focus returns.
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
                    if (xBuf.get(0) == width && yBuf.get(0) == height && running.get()) {
                        long srcAddr = MemoryUtil.memAddress(pixels);
                        synchronized (frameLock) {
                            if (running.get()) {
                                MemoryUtil.memCopy(srcAddr, rgbaAddress, rgbaByteCount);
                                decodedFrame = i;
                            }
                        }
                    }
                } finally {
                    STBImage.stbi_image_free(pixels);
                }
            }
        } finally {
            releaseRef();
        }
    }

    private void releaseRef() {
        if (refCount.decrementAndGet() == 0) {
            MemoryUtil.memFree(rgbaBuffer);
            MemoryUtil.memFree(fileBuffer);
        }
    }

    private static int readIntBE(byte[] data, int off) {
        return ((data[off] & 0xFF) << 24)
                | ((data[off + 1] & 0xFF) << 16)
                | ((data[off + 2] & 0xFF) << 8)
                | (data[off + 3] & 0xFF);
    }

    /** NativeImageBackedTexture configured with bilinear clamp-to-edge sampling. */
    private static final class LinearDynamicTexture extends NativeImageBackedTexture {
        LinearDynamicTexture(String label, NativeImage image) {
            super(() -> label, image);
            this.sampler = RenderSystem.getSamplerCache().get(
                    AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
                    FilterMode.LINEAR, FilterMode.LINEAR, false);
        }
    }
}
