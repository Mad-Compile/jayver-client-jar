package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.perf.PerfCompat;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.SectionTaskDynamicQueue;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Smooths frame pacing during camera turns by budgeting per-frame chunk section
 * task dispatches. Yields cleanly to Sodium when present.
 */
@Mixin(SectionTaskDynamicQueue.class)
public abstract class SectionTaskDynamicQueueMixin {

    @Inject(method = "poll", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$budgetChunkPoll(Vec3 cameraPos,
                                        CallbackInfoReturnable<SectionRenderDispatcher.RenderSection.SectionTask> cir) {
        if (!PerfCompat.shouldManageChunkBudget()) {
            return;
        }
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && !state.perf().allowChunkUpload()) {
            cir.setReturnValue(null);
        }
    }
}
