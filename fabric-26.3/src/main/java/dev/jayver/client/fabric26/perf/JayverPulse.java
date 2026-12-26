package dev.jayver.client.fabric26.perf;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.jayver.client.fabric26.ui.JayverLogoCache;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Jayver Pulse runtime hub: global safe-mode kill-switch, pure-ASCII text
 * fast-path helpers, bounded zero-allocation {@link Font#width(String)} cache,
 * and short-TTL per-entity nametag {@link Component} cache.
 *
 * <p>Pass {@code -Djayver.perf.safe=true} to bypass all Pulse mixins for instant
 * A/B benchmarking or safe-mode troubleshooting.</p>
 */
public final class JayverPulse {

    private static final Logger LOGGER = LoggerFactory.getLogger("jayver");

    public static final boolean SAFE_MODE = Boolean.getBoolean("jayver.perf.safe");
    private static final AtomicBoolean LAZY_TRANSIENT_DISABLED = new AtomicBoolean(false);
    private static volatile boolean submissionReflectChecked;
    private static java.lang.reflect.Field stagesField;
    private static java.lang.reflect.Field cmdBufsField;

    private static final int WIDTH_CACHE_SIZE = 2048; // power of 2
    private static final int WIDTH_CACHE_MASK = WIDTH_CACHE_SIZE - 1;
    private static final int WIDTH_MAX_LEN = 128;

    private static final Font[] WIDTH_FONTS = new Font[WIDTH_CACHE_SIZE];
    private static final String[] WIDTH_KEYS = new String[WIDTH_CACHE_SIZE];
    private static final int[] WIDTH_VALS = new int[WIDTH_CACHE_SIZE];

    private static final int NAMETAG_CACHE_SIZE = 512; // power of 2
    private static final int NAMETAG_CACHE_MASK = NAMETAG_CACHE_SIZE - 1;
    private static final long NAMETAG_TTL_MS = 250L;

    private static final int[] NT_ENTITY_IDS = new int[NAMETAG_CACHE_SIZE];
    private static final int[] NT_LATENCY = new int[NAMETAG_CACHE_SIZE];
    private static final int[] NT_FLAGS = new int[NAMETAG_CACHE_SIZE];
    private static final long[] NT_EXPIRY = new long[NAMETAG_CACHE_SIZE];
    private static final Component[] NT_BASE = new Component[NAMETAG_CACHE_SIZE];
    private static final Component[] NT_OUT = new Component[NAMETAG_CACHE_SIZE];

    private static final int BE_CACHE_SIZE = 512; // power of 2
    private static final int BE_CACHE_MASK = BE_CACHE_SIZE - 1;
    private static final long[] BE_POS = new long[BE_CACHE_SIZE];
    private static final int[] BE_FRAME = new int[BE_CACHE_SIZE];
    private static final byte[] BE_RESULT = new byte[BE_CACHE_SIZE]; // 1 = visible, 2 = culled
    private static int beFrameStamp = 1;

    static {
        Arrays.fill(NT_ENTITY_IDS, Integer.MIN_VALUE);
        Arrays.fill(BE_POS, Long.MIN_VALUE);
    }

    private JayverPulse() {
    }

    public static boolean active() {
        return !SAFE_MODE;
    }

    /** Resolves and validates VulkanQueue.Submission reflection handles once up front. */
    private static boolean ensureSubmissionHandles() {
        if (submissionReflectChecked) {
            return stagesField != null && cmdBufsField != null;
        }
        synchronized (JayverPulse.class) {
            if (submissionReflectChecked) {
                return stagesField != null && cmdBufsField != null;
            }
            try {
                Class<?> subClass = Class.forName(
                        "com.mojang.renderpearl.backend.vulkan.VulkanQueue$Submission");
                Class<?> stageClass = Class.forName(
                        "com.mojang.renderpearl.backend.vulkan.VulkanQueue$Submission$SubmitStage");
                java.lang.reflect.Field sf = subClass.getDeclaredField("stages");
                sf.setAccessible(true);
                java.lang.reflect.Field cf = stageClass.getDeclaredField("commandBuffers");
                cf.setAccessible(true);
                if (!java.util.List.class.isAssignableFrom(sf.getType())
                        || !java.util.List.class.isAssignableFrom(cf.getType())) {
                    disableLazyTransient("unexpected field types on VulkanQueue.Submission", null);
                } else {
                    stagesField = sf;
                    cmdBufsField = cf;
                }
            } catch (Throwable ex) {
                disableLazyTransient("could not resolve VulkanQueue.Submission stage fields", ex);
            } finally {
                submissionReflectChecked = true;
            }
            return stagesField != null && cmdBufsField != null;
        }
    }

    public static boolean isLazyTransientEnabled() {
        if (SAFE_MODE || LAZY_TRANSIENT_DISABLED.get()) {
            return false;
        }
        return ensureSubmissionHandles();
    }

    @SuppressWarnings("unchecked")
    public static boolean prependSubmissionCommandBuffer(Object submissionBuilder, VkCommandBuffer cmd) {
        if (cmd == null) {
            return true;
        }
        if (!isLazyTransientEnabled()) {
            return false;
        }
        if (submissionBuilder == null) {
            disableLazyTransient("submissionBuilder is null", null);
            return false;
        }
        try {
            java.util.List<Object> stages = (java.util.List<Object>) stagesField.get(submissionBuilder);
            if (stages == null || stages.isEmpty()) {
                disableLazyTransient("submission stages list is empty", null);
                return false;
            }
            Object firstStage = stages.get(0);
            if (firstStage == null) {
                disableLazyTransient("first SubmitStage is null", null);
                return false;
            }
            java.util.List<VkCommandBuffer> list =
                    (java.util.List<VkCommandBuffer>) cmdBufsField.get(firstStage);
            if (list == null) {
                disableLazyTransient("SubmitStage.commandBuffers is null", null);
                return false;
            }
            list.add(0, cmd);
            return true;
        } catch (Throwable ex) {
            disableLazyTransient("failed to prepend transient command buffer at stage 0", ex);
            return false;
        }
    }

    /** Permanently disables the lazy transient command buffer optimization, logging once. */
    public static void disableLazyTransient(String reason, Throwable cause) {
        if (LAZY_TRANSIENT_DISABLED.compareAndSet(false, true)) {
            if (cause != null) {
                LOGGER.warn("Disabling lazy Vulkan transient submit optimization ({}): {}", reason, cause.toString());
            } else {
                LOGGER.warn("Disabling lazy Vulkan transient submit optimization: {}", reason);
            }
        }
    }

    /** Returns {@code true} when every character is strictly 7-bit ASCII ({@code < 0x80}). */
    public static boolean isAscii(CharSequence s) {
        if (s == null) {
            return true;
        }
        int len = s.length();
        for (int i = 0; i < len; i++) {
            if (s.charAt(i) >= 0x80) {
                return false;
            }
        }
        return true;
    }

    /** Returns {@code true} when a string is pure printable ASCII without legacy section codes or bidi chars. */
    public static boolean isPlainAscii(String s) {
        if (s == null) {
            return true;
        }
        int len = s.length();
        for (int i = 0; i < len; i++) {
            char c = s.charAt(i);
            if (c >= 0x80) {
                return false;
            }
        }
        return true;
    }

    /**
     * Render-thread direct-mapped width lookup. Returns {@code -1} on miss or
     * when caching is bypassed (safe mode, off-render-thread, or overly long text).
     */
    public static int getCachedWidth(Font font, String text) {
        if (SAFE_MODE || font == null || text == null || text.isEmpty() || text.length() > WIDTH_MAX_LEN) {
            return -1;
        }
        if (!RenderSystem.isOnRenderThread()) {
            return -1;
        }
        int slot = mix(System.identityHashCode(font) * 31 + text.hashCode()) & WIDTH_CACHE_MASK;
        if (WIDTH_FONTS[slot] == font && text.equals(WIDTH_KEYS[slot])) {
            return WIDTH_VALS[slot];
        }
        return -1;
    }

    public static void putCachedWidth(Font font, String text, int width) {
        if (SAFE_MODE || font == null || text == null || text.isEmpty() || text.length() > WIDTH_MAX_LEN) {
            return;
        }
        if (!RenderSystem.isOnRenderThread()) {
            return;
        }
        int slot = mix(System.identityHashCode(font) * 31 + text.hashCode()) & WIDTH_CACHE_MASK;
        WIDTH_FONTS[slot] = font;
        WIDTH_KEYS[slot] = text;
        WIDTH_VALS[slot] = width;
    }

    /**
     * Looks up a decorated player nametag component from a short-TTL primitive-backed cache.
     */
    public static Component getCachedNametag(int entityId, int latencyMs, int flags, Component baseName, long nowMs) {
        if (SAFE_MODE || baseName == null || !RenderSystem.isOnRenderThread()) {
            return null;
        }
        int slot = mix(entityId) & NAMETAG_CACHE_MASK;
        if (NT_ENTITY_IDS[slot] == entityId
                && NT_LATENCY[slot] == latencyMs
                && NT_FLAGS[slot] == flags
                && nowMs < NT_EXPIRY[slot]
                && Objects.equals(NT_BASE[slot], baseName)) {
            return NT_OUT[slot];
        }
        return null;
    }

    public static void putCachedNametag(int entityId, int latencyMs, int flags,
                                        Component baseName, Component decorated, long nowMs) {
        if (SAFE_MODE || baseName == null || decorated == null || !RenderSystem.isOnRenderThread()) {
            return;
        }
        int slot = mix(entityId) & NAMETAG_CACHE_MASK;
        NT_ENTITY_IDS[slot] = entityId;
        NT_LATENCY[slot] = latencyMs;
        NT_FLAGS[slot] = flags;
        NT_EXPIRY[slot] = nowMs + NAMETAG_TTL_MS;
        NT_BASE[slot] = baseName;
        NT_OUT[slot] = decorated;
    }

    /**
     * Advances the per-frame block-entity visibility cache stamp (called once per frame).
     */
    public static void nextBlockEntityFrame() {
        if (!RenderSystem.isOnRenderThread()) {
            return;
        }
        int next = beFrameStamp + 1;
        if (next == 0) {
            Arrays.fill(BE_FRAME, 0);
            next = 1;
        }
        beFrameStamp = next;
    }

    /** Returns {@code 0} on miss, {@code 1} for visible, {@code 2} for culled in the current frame. */
    public static int getBlockEntityVisibility(long posKey) {
        if (SAFE_MODE || !RenderSystem.isOnRenderThread()) {
            return 0;
        }
        int slot = mix((int) (posKey ^ (posKey >>> 32))) & BE_CACHE_MASK;
        if (BE_POS[slot] == posKey && BE_FRAME[slot] == beFrameStamp) {
            return BE_RESULT[slot];
        }
        return 0;
    }

    public static void putBlockEntityVisibility(long posKey, boolean culled) {
        if (SAFE_MODE || !RenderSystem.isOnRenderThread()) {
            return;
        }
        int slot = mix((int) (posKey ^ (posKey >>> 32))) & BE_CACHE_MASK;
        BE_POS[slot] = posKey;
        BE_FRAME[slot] = beFrameStamp;
        BE_RESULT[slot] = (byte) (culled ? 2 : 1);
    }

    public static void clearNametags() {
        Arrays.fill(NT_ENTITY_IDS, Integer.MIN_VALUE);
        Arrays.fill(NT_BASE, null);
        Arrays.fill(NT_OUT, null);
        Arrays.fill(BE_POS, Long.MIN_VALUE);
        Arrays.fill(BE_FRAME, 0);
        dev.jayver.client.fabric26.nametags.JayverUserCache.clearTabCache();
    }

    public static void clearWidthCache() {
        Arrays.fill(WIDTH_FONTS, null);
        Arrays.fill(WIDTH_KEYS, null);
    }

    public static void clearOnReload() {
        clearWidthCache();
        clearNametags();
        JayverLogoCache.clear();
    }

    private static final ThreadLocal<AsciiScan> ASCII_SCAN = ThreadLocal.withInitial(AsciiScan::new);

    public static AsciiScan acquireAsciiScan() {
        AsciiScan s = ASCII_SCAN.get();
        s.reset();
        return s;
    }

    /** Thread-local scratch state for single-span ASCII FormattedBidiReorder fast path. */
    public static final class AsciiScan {
        public String firstText;
        public net.minecraft.network.chat.Style firstStyle;
        public int spanCount;

        public void reset() {
            firstText = null;
            firstStyle = null;
            spanCount = 0;
        }
    }

    private static int mix(int h) {
        h ^= (h >>> 16);
        h *= 0x7feb352d;
        h ^= (h >>> 15);
        h *= 0x846ca68b;
        h ^= (h >>> 16);
        return h;
    }

    /** Duck interface implemented by {@code VulkanCommandEncoderMixin}. */
    public interface VulkanEncoderExt {
        void jayver$prependTransientCommandBuffer(VkCommandBuffer cmd);

        long jayver$findTexelBufferView(long vkBuffer, long offset, long range, int vkFormat);

        void jayver$putTexelBufferView(long vkBuffer, long offset, long range, int vkFormat, long vkBufferView);
    }
}
