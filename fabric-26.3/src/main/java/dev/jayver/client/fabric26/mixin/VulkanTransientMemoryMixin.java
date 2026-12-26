package dev.jayver.client.fabric26.mixin;

import com.mojang.renderpearl.backend.util.TransientBlockAllocator;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanTransientMemory;
import dev.jayver.client.fabric26.perf.JayverPulse;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lazy transient command buffer allocation for {@link VulkanTransientMemory}.
 *
 * <p>Skips allocating, beginning, executing, and ending an empty transient
 * {@link VkCommandBuffer} every submit when no GPU-mapped buffer copy occurs
 * (for example on integrated GPUs where {@code useDeviceMemoryForMappedGpuStaging}
 * is {@code true}). When a real {@code cpu != gpu} copy is recorded, the command
 * buffer is allocated on demand and prepended to stage 0 index 0 of the
 * submission so copy ordering before draw commands is strictly preserved.</p>
 */
@Mixin(value = VulkanTransientMemory.class, remap = false)
public abstract class VulkanTransientMemoryMixin {

    @Shadow @Final private VulkanCommandEncoder encoder;
    @Shadow @Final private boolean useDeviceMemoryForMappedGpuStaging;
    @Shadow @Final private TransientBlockAllocator<?> cpuBlockAllocator;
    @Shadow @Final private TransientBlockAllocator<?> stagingBlockAllocator;
    @Shadow @Final private TransientBlockAllocator<?> gpuBlockAllocator;
    @Shadow @Final private TransientBlockAllocator<?> gpuMappedBlockAllocator;
    @Shadow private long submitIndex;
    @Shadow private boolean anyCommandRecorded;
    @Shadow private VkCommandBuffer commandBuffer;

    @Unique private boolean jayver$lazyActive;

    @Inject(method = "beginSubmit", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$deferTransientBegin(CallbackInfo ci) {
        if (!JayverPulse.isLazyTransientEnabled()) {
            jayver$lazyActive = false;
            return;
        }
        jayver$lazyActive = true;
        this.anyCommandRecorded = false;
        ci.cancel();
    }

    @Inject(
            method = "recordGpuMappedCopy",
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/system/MemoryStack;stackPush()Lorg/lwjgl/system/MemoryStack;"),
            require = 0
    )
    private void jayver$ensureTransientCmdForCopy(CallbackInfo ci) {
        if (!jayver$lazyActive) {
            return;
        }
        if (this.commandBuffer == null) {
            this.commandBuffer = this.encoder.allocateAndBeginTransientCommandBuffer();
        }
    }

    @Inject(method = "endSubmit", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$finishLazyTransientSubmit(CallbackInfo ci) {
        if (!jayver$lazyActive) {
            return;
        }
        jayver$lazyActive = false;
        this.cpuBlockAllocator.rotate().run();
        Runnable stagingRelease = this.stagingBlockAllocator.rotate();
        this.encoder.queueForDestroy(stagingRelease::run);
        if (this.useDeviceMemoryForMappedGpuStaging) {
            Runnable gpuRelease = this.gpuBlockAllocator.rotate();
            this.encoder.queueForDestroy(gpuRelease::run);
        } else {
            this.gpuBlockAllocator.rotate().run();
        }
        // Rotating gpuMappedBlockAllocator triggers recordGpuMappedCopy for any cpu != gpu blocks.
        Runnable gm = this.gpuMappedBlockAllocator.rotate();
        if (gm != null) {
            this.encoder.queueForDestroy(gm::run);
        }

        VkCommandBuffer cmd = this.commandBuffer;
        if (cmd != null) {
            if (this.anyCommandRecorded) {
                try (MemoryStack stack = MemoryStack.stackPush()) {
                    VulkanCommandEncoder.memoryBarrier(cmd, stack);
                }
            }
            VK12.vkEndCommandBuffer(cmd);
            ((JayverPulse.VulkanEncoderExt) this.encoder).jayver$prependTransientCommandBuffer(cmd);
            this.commandBuffer = null;
        }
        this.submitIndex++;
        ci.cancel();
    }
}
