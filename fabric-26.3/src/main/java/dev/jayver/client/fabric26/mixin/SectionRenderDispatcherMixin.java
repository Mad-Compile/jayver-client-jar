package dev.jayver.client.fabric26.mixin;

import com.mojang.blaze3d.vertex.StagingBuffer;
import com.mojang.blaze3d.vertex.UberGpuBuffer;
import com.mojang.renderpearl.api.device.GpuDevice;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Render-thread count-capped and 1.8ms time-sliced chunk buffer upload budget.
 * Never returns {@code null} from worker queues, so background chunk threads
 * never stall or leave terrain holes while standing still.
 */
@Mixin(SectionRenderDispatcher.class)
public abstract class SectionRenderDispatcherMixin {

    @Unique
    private boolean jayver$skipPairedIndex;

    @Inject(method = "uploadTerrainBuffersToGpu", at = @At("HEAD"), require = 0)
    private void jayver$beginUploadSlice(CallbackInfo ci) {
        jayver$skipPairedIndex = false;
        JayverClientState state = JayverClient26Mod.state();
        if (state != null) {
            state.perf().beginChunkUploadSlice();
        }
    }

    @Redirect(
            method = "uploadTerrainBuffersToGpu",
            at = @At(value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/vertex/UberGpuBuffer;uploadStagedAllocations(Lcom/mojang/renderpearl/api/device/GpuDevice;Lcom/mojang/blaze3d/vertex/StagingBuffer$Uploader;)Z",
                    ordinal = 0),
            require = 0)
    private boolean jayver$budgetVertexUpload(UberGpuBuffer buffer, GpuDevice device, StagingBuffer.Uploader uploader) {
        if (dev.jayver.client.fabric26.perf.JayverPulse.SAFE_MODE) {
            jayver$skipPairedIndex = false;
            return buffer.uploadStagedAllocations(device, uploader);
        }
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && !state.perf().allowChunkUpload()) {
            jayver$skipPairedIndex = true;
            return true; // Leave staged buffers for next frame.
        }
        jayver$skipPairedIndex = false;
        return buffer.uploadStagedAllocations(device, uploader);
    }

    @Redirect(
            method = "uploadTerrainBuffersToGpu",
            at = @At(value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/vertex/UberGpuBuffer;uploadStagedAllocations(Lcom/mojang/renderpearl/api/device/GpuDevice;Lcom/mojang/blaze3d/vertex/StagingBuffer$Uploader;)Z",
                    ordinal = 1),
            require = 0)
    private boolean jayver$budgetIndexUpload(UberGpuBuffer buffer, GpuDevice device, StagingBuffer.Uploader uploader) {
        if (jayver$skipPairedIndex) {
            jayver$skipPairedIndex = false;
            return false; // Keep vertex/index buffers paired.
        }
        return buffer.uploadStagedAllocations(device, uploader);
    }
}
