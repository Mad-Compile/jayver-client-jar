package dev.jayver.client.fabric26.mixin;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.backend.vulkan.Destroyable;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuSampler;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTextureView;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPass;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPipeline;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import dev.jayver.client.fabric26.perf.JayverPulse;
import it.unimi.dsi.fastutil.objects.ReferenceList;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkAllocationCallbacks;
import org.lwjgl.vulkan.VkBufferViewCreateInfo;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkDevice;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.LongBuffer;
import java.util.List;

/**
 * Per-render-pass Vulkan state deduplication and per-submit texel buffer view
 * caching (MC 26.3 / RenderPearl).
 *
 * <p>Eliminates redundant {@code vkCmdSetScissor}, {@code vkCmdBindPipeline},
 * {@code vkCmdBindVertexBuffers}, {@code vkCmdBindIndexBuffer}, and identical
 * {@code vkCmdPushDescriptorSetKHR} calls, and reuses per-submit
 * {@code VkBufferView} handles through {@link VulkanCommandEncoderMixin}.</p>
 */
@Mixin(value = VulkanRenderPass.class, remap = false)
public abstract class VulkanRenderPassMixin {

    @Unique private static final int JAYVER_MAX_VB_SLOTS = 8;
    @Unique private static final int JAYVER_MAX_DESC_SLOTS = 16;

    @Shadow @Final private VulkanCommandEncoder encoder;
    @Shadow @Final private RenderPass.RenderArea renderArea;
    @Shadow protected VulkanRenderPipeline pipeline;
    @Shadow private boolean anyDescriptorDirty;
    @Shadow @Final protected ReferenceList<Object> uniforms;

    @Unique private boolean jayver$scissorValid;
    @Unique private int jayver$scissorX;
    @Unique private int jayver$scissorY;
    @Unique private int jayver$scissorW;
    @Unique private int jayver$scissorH;

    @Unique private long jayver$lastPipeline;

    @Unique private final long[] jayver$vbBuffers = new long[JAYVER_MAX_VB_SLOTS];
    @Unique private final long[] jayver$vbOffsets = new long[JAYVER_MAX_VB_SLOTS];
    @Unique private int jayver$vbValidMask;

    @Unique private boolean jayver$ibValid;
    @Unique private long jayver$ibBuffer;
    @Unique private int jayver$ibType;

    @Unique private boolean jayver$descCacheValid;
    @Unique private long jayver$lastDescLayout;
    @Unique private int jayver$lastDescCount;
    @Unique private final int[] jayver$lastDescTypes = new int[JAYVER_MAX_DESC_SLOTS];
    @Unique private final long[] jayver$lastDescH1 = new long[JAYVER_MAX_DESC_SLOTS];
    @Unique private final long[] jayver$lastDescH2 = new long[JAYVER_MAX_DESC_SLOTS];
    @Unique private final long[] jayver$lastDescH3 = new long[JAYVER_MAX_DESC_SLOTS];

    @Unique private boolean jayver$lastTexelViewReused;

    @Inject(method = "<init>", at = @At("TAIL"), require = 0)
    private void jayver$initScissor(CallbackInfo ci) {
        if (this.renderArea != null) {
            jayver$scissorX = this.renderArea.x();
            jayver$scissorY = this.renderArea.y();
            jayver$scissorW = this.renderArea.width();
            jayver$scissorH = this.renderArea.height();
            jayver$scissorValid = true;
        }
    }

    @Inject(method = "enableScissor", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$dedupScissor(int x, int y, int width, int height, CallbackInfo ci) {
        if (JayverPulse.SAFE_MODE) {
            return;
        }
        if (jayver$scissorValid
                && jayver$scissorX == x && jayver$scissorY == y
                && jayver$scissorW == width && jayver$scissorH == height) {
            ci.cancel();
            return;
        }
        jayver$scissorX = x;
        jayver$scissorY = y;
        jayver$scissorW = width;
        jayver$scissorH = height;
        jayver$scissorValid = true;
    }

    @Inject(method = "disableScissor", at = @At("HEAD"), require = 0)
    private void jayver$invalidateScissor(CallbackInfo ci) {
        jayver$scissorValid = false;
    }

    @Redirect(
            method = "setPipeline",
            at = @At(value = "INVOKE",
                    target = "Lorg/lwjgl/vulkan/VK12;vkCmdBindPipeline(Lorg/lwjgl/vulkan/VkCommandBuffer;IJ)V"),
            require = 0
    )
    private void jayver$dedupBindPipeline(VkCommandBuffer cmd, int bindPoint, long vkPipeline) {
        if (!JayverPulse.SAFE_MODE && vkPipeline != 0L && vkPipeline == jayver$lastPipeline) {
            return;
        }
        jayver$lastPipeline = vkPipeline;
        VK12.vkCmdBindPipeline(cmd, bindPoint, vkPipeline);
    }

    @Inject(method = "setVertexBuffer", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$dedupVertexBuffer(int slot, GpuBufferSlice slice, CallbackInfo ci) {
        if (JayverPulse.SAFE_MODE || slice == null || slot < 0 || slot >= JAYVER_MAX_VB_SLOTS) {
            return;
        }
        if (!(slice.buffer() instanceof VulkanGpuBuffer vgb)) {
            jayver$vbValidMask &= ~(1 << slot);
            return;
        }
        long buf = vgb.vkBuffer();
        long off = slice.offset();
        int bit = 1 << slot;
        if ((jayver$vbValidMask & bit) != 0 && jayver$vbBuffers[slot] == buf && jayver$vbOffsets[slot] == off) {
            ci.cancel();
            return;
        }
        jayver$vbBuffers[slot] = buf;
        jayver$vbOffsets[slot] = off;
        jayver$vbValidMask |= bit;
    }

    @Inject(method = "setIndexBuffer", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$dedupIndexBuffer(GpuBuffer buffer, IndexType indexType, CallbackInfo ci) {
        if (JayverPulse.SAFE_MODE || !(buffer instanceof VulkanGpuBuffer vgb) || indexType == null) {
            jayver$ibValid = false;
            return;
        }
        long buf = vgb.vkBuffer();
        int typeOrd = indexType.ordinal();
        if (jayver$ibValid && jayver$ibBuffer == buf && jayver$ibType == typeOrd) {
            ci.cancel();
            return;
        }
        jayver$ibBuffer = buf;
        jayver$ibType = typeOrd;
        jayver$ibValid = true;
    }

    @Inject(method = "pushDescriptors", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$dedupPushDescriptors(CallbackInfo ci) {
        if (JayverPulse.SAFE_MODE || !this.anyDescriptorDirty || this.pipeline == null) {
            return;
        }
        List<BindGroupLayout.UniformDescription> descs = this.pipeline.uniforms();
        int count = descs.size();
        if (count > JAYVER_MAX_DESC_SLOTS || this.uniforms.size() < count) {
            jayver$descCacheValid = false;
            return;
        }
        long layout = this.pipeline.pipelineLayout();
        boolean matches = jayver$descCacheValid
                && jayver$lastDescLayout == layout
                && jayver$lastDescCount == count;

        for (int i = 0; i < count; i++) {
            BindGroupLayout.UniformDescription desc = descs.get(i);
            UniformType type = desc.type();
            Object raw = this.uniforms.get(i);
            if (raw == null) {
                // Let vanilla throw its expected IllegalStateException.
                jayver$descCacheValid = false;
                return;
            }
            int t;
            long h1;
            long h2;
            long h3;
            if (type == UniformType.UNIFORM_BUFFER || type == UniformType.TEXEL_BUFFER) {
                if (!(raw instanceof GpuBufferSlice slice) || !(slice.buffer() instanceof VulkanGpuBuffer vgb)) {
                    jayver$descCacheValid = false;
                    return;
                }
                if (type == UniformType.UNIFORM_BUFFER) {
                    t = 1;
                } else {
                    int fmtOrd = desc.gpuFormat() != null ? desc.gpuFormat().ordinal() + 1 : 0;
                    t = 3 | (fmtOrd << 8);
                }
                h1 = vgb.vkBuffer();
                h2 = slice.offset();
                h3 = slice.length();
            } else if (type == UniformType.COMBINED_IMAGE_SAMPLER) {
                if (!(raw instanceof TextureViewAndSampler tvs)
                        || !(tvs.sampler() instanceof VulkanGpuSampler vs)
                        || !(tvs.view() instanceof VulkanGpuTextureView vv)) {
                    jayver$descCacheValid = false;
                    return;
                }
                t = 2;
                h1 = vs.vkSampler();
                h2 = vv.vkImageView();
                h3 = 1L;
            } else {
                jayver$descCacheValid = false;
                return;
            }
            if (matches && (jayver$lastDescTypes[i] != t
                    || jayver$lastDescH1[i] != h1
                    || jayver$lastDescH2[i] != h2
                    || jayver$lastDescH3[i] != h3)) {
                matches = false;
            }
            jayver$lastDescTypes[i] = t;
            jayver$lastDescH1[i] = h1;
            jayver$lastDescH2[i] = h2;
            jayver$lastDescH3[i] = h3;
        }
        if (matches) {
            this.anyDescriptorDirty = false;
            ci.cancel();
            return;
        }
        jayver$lastDescLayout = layout;
        jayver$lastDescCount = count;
        jayver$descCacheValid = true;
    }

    @Redirect(
            method = "pushDescriptors",
            at = @At(value = "INVOKE",
                    target = "Lorg/lwjgl/vulkan/VK12;vkCreateBufferView(Lorg/lwjgl/vulkan/VkDevice;Lorg/lwjgl/vulkan/VkBufferViewCreateInfo;Lorg/lwjgl/vulkan/VkAllocationCallbacks;Ljava/nio/LongBuffer;)I"),
            require = 0
    )
    private int jayver$cachedCreateBufferView(VkDevice device, VkBufferViewCreateInfo info,
                                              VkAllocationCallbacks allocator, LongBuffer outView) {
        jayver$lastTexelViewReused = false;
        if (!JayverPulse.SAFE_MODE && this.encoder instanceof JayverPulse.VulkanEncoderExt ext) {
            long buf = info.buffer();
            long off = info.offset();
            long range = info.range();
            int fmt = info.format();
            long cached = ext.jayver$findTexelBufferView(buf, off, range, fmt);
            if (cached != 0L) {
                outView.put(0, cached);
                jayver$lastTexelViewReused = true;
                return 0; // VK_SUCCESS
            }
            int res = VK12.vkCreateBufferView(device, info, allocator, outView);
            if (res == 0) {
                ext.jayver$putTexelBufferView(buf, off, range, fmt, outView.get(0));
            }
            return res;
        }
        return VK12.vkCreateBufferView(device, info, allocator, outView);
    }

    @Redirect(
            method = "pushDescriptors",
            at = @At(value = "INVOKE",
                    target = "Lcom/mojang/renderpearl/backend/vulkan/VulkanCommandEncoder;queueForDestroy(Lcom/mojang/renderpearl/backend/vulkan/Destroyable;)V"),
            require = 0
    )
    private void jayver$skipDuplicateViewDestroy(VulkanCommandEncoder enc, Destroyable destroyable) {
        if (jayver$lastTexelViewReused) {
            jayver$lastTexelViewReused = false;
            return;
        }
        enc.queueForDestroy(destroyable);
    }
}
