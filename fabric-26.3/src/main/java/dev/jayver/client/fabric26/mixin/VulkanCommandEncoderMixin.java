package dev.jayver.client.fabric26.mixin;

import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanQueue;
import dev.jayver.client.fabric26.perf.JayverPulse;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;

/**
 * Exposes submission stage-0 command buffer prepending for lazy
 * {@code VulkanTransientMemory} allocation and maintains a zero-allocation
 * per-submit {@code VkBufferView} cache for texel buffers so views are created
 * at most once per unique buffer range per submit and destroyed safely via the
 * encoder's existing {@code DestructionQueue}.
 */
@Mixin(value = VulkanCommandEncoder.class, remap = false)
public abstract class VulkanCommandEncoderMixin implements JayverPulse.VulkanEncoderExt {

    @Unique private static final int JAYVER_BV_MAX_CAP = 1024;
    @Unique private static final Field JAYVER_STAGES_FIELD = jayver$lookupField(VulkanQueue.Submission.class, "stages");
    @Unique private static volatile Field jayver$cmdBufsField;

    @Shadow private VulkanQueue.Submission submissionBuilder;
    @Shadow public abstract void execute(VkCommandBuffer commandBuffer);

    @Unique private long[] jayver$bvBuffers = new long[64];
    @Unique private long[] jayver$bvOffsets = new long[64];
    @Unique private long[] jayver$bvRanges = new long[64];
    @Unique private int[] jayver$bvFormats = new int[64];
    @Unique private long[] jayver$bvViews = new long[64];
    @Unique private int jayver$bvCount;

    @Unique
    private static Field jayver$lookupField(Class<?> cls, String name) {
        try {
            Field f = cls.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public void jayver$prependTransientCommandBuffer(VkCommandBuffer cmd) {
        if (cmd == null) {
            return;
        }
        VulkanQueue.Submission sub = this.submissionBuilder;
        if (sub != null && JAYVER_STAGES_FIELD != null) {
            try {
                List<Object> stages = (List<Object>) JAYVER_STAGES_FIELD.get(sub);
                if (stages != null && !stages.isEmpty()) {
                    Object firstStage = stages.get(0);
                    Field cbf = jayver$cmdBufsField;
                    if (cbf == null) {
                        cbf = jayver$lookupField(firstStage.getClass(), "commandBuffers");
                        jayver$cmdBufsField = cbf;
                    }
                    if (cbf != null) {
                        List<VkCommandBuffer> list = (List<VkCommandBuffer>) cbf.get(firstStage);
                        if (list != null) {
                            list.add(0, cmd);
                            return;
                        }
                    }
                }
            } catch (Throwable ignored) {
                // Fall back to regular submission ordering below.
            }
        }
        this.execute(cmd);
    }

    @Override
    public long jayver$findTexelBufferView(long vkBuffer, long offset, long range, int vkFormat) {
        if (vkBuffer == 0L || jayver$bvCount == 0) {
            return 0L;
        }
        long[] bufs = jayver$bvBuffers;
        int mask = bufs.length - 1;
        int idx = jayver$bvHash(vkBuffer, offset, range, vkFormat) & mask;
        for (int probes = 0; probes < bufs.length; probes++) {
            long b = bufs[idx];
            if (b == 0L) {
                return 0L;
            }
            if (b == vkBuffer
                    && jayver$bvOffsets[idx] == offset
                    && jayver$bvRanges[idx] == range
                    && jayver$bvFormats[idx] == vkFormat) {
                return jayver$bvViews[idx];
            }
            idx = (idx + 1) & mask;
        }
        return 0L;
    }

    @Override
    public void jayver$putTexelBufferView(long vkBuffer, long offset, long range, int vkFormat, long vkBufferView) {
        if (vkBuffer == 0L || vkBufferView == 0L) {
            return;
        }
        if ((jayver$bvCount + 1) * 3 >= jayver$bvBuffers.length * 2) {
            if (jayver$bvBuffers.length >= JAYVER_BV_MAX_CAP) {
                return;
            }
            jayver$rehashBv(jayver$bvBuffers.length << 1);
        }
        long[] bufs = jayver$bvBuffers;
        int mask = bufs.length - 1;
        int idx = jayver$bvHash(vkBuffer, offset, range, vkFormat) & mask;
        while (bufs[idx] != 0L) {
            if (bufs[idx] == vkBuffer
                    && jayver$bvOffsets[idx] == offset
                    && jayver$bvRanges[idx] == range
                    && jayver$bvFormats[idx] == vkFormat) {
                jayver$bvViews[idx] = vkBufferView;
                return;
            }
            idx = (idx + 1) & mask;
        }
        bufs[idx] = vkBuffer;
        jayver$bvOffsets[idx] = offset;
        jayver$bvRanges[idx] = range;
        jayver$bvFormats[idx] = vkFormat;
        jayver$bvViews[idx] = vkBufferView;
        jayver$bvCount++;
    }

    @Unique
    private void jayver$rehashBv(int newCap) {
        long[] oldBufs = jayver$bvBuffers;
        long[] oldOffs = jayver$bvOffsets;
        long[] oldRanges = jayver$bvRanges;
        int[] oldFmts = jayver$bvFormats;
        long[] oldViews = jayver$bvViews;

        long[] newBufs = new long[newCap];
        long[] newOffs = new long[newCap];
        long[] newRanges = new long[newCap];
        int[] newFmts = new int[newCap];
        long[] newViews = new long[newCap];
        int mask = newCap - 1;

        for (int i = 0; i < oldBufs.length; i++) {
            long b = oldBufs[i];
            if (b == 0L) {
                continue;
            }
            int idx = jayver$bvHash(b, oldOffs[i], oldRanges[i], oldFmts[i]) & mask;
            while (newBufs[idx] != 0L) {
                idx = (idx + 1) & mask;
            }
            newBufs[idx] = b;
            newOffs[idx] = oldOffs[i];
            newRanges[idx] = oldRanges[i];
            newFmts[idx] = oldFmts[i];
            newViews[idx] = oldViews[i];
        }
        jayver$bvBuffers = newBufs;
        jayver$bvOffsets = newOffs;
        jayver$bvRanges = newRanges;
        jayver$bvFormats = newFmts;
        jayver$bvViews = newViews;
    }

    @Unique
    private void jayver$clearBvCache() {
        if (jayver$bvCount != 0) {
            Arrays.fill(jayver$bvBuffers, 0L);
            jayver$bvCount = 0;
        }
    }

    @Unique
    private static int jayver$bvHash(long buf, long off, long range, int fmt) {
        long h = buf * 0x9E3779B97F4A7C15L;
        h ^= off * 0xBF58476D1CE4E5B9L;
        h ^= range * 0x94D049BB133111EBL;
        h ^= fmt;
        return (int) (h ^ (h >>> 32));
    }

    @Inject(method = "submit", at = @At("HEAD"), require = 0)
    private void jayver$resetBvOnSubmit(CallbackInfo ci) {
        jayver$clearBvCache();
    }

    @Inject(method = "destroy", at = @At("TAIL"), require = 0)
    private void jayver$resetBvOnDestroy(CallbackInfo ci) {
        jayver$clearBvCache();
    }
}
