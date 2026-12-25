package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Resets Jayver's per-frame chunk upload/compile budget after each GPU upload pass.
 */
@Mixin(SectionRenderDispatcher.class)
public abstract class SectionRenderDispatcherMixin {

    @Inject(method = "uploadTerrainBuffersToGpu", at = @At("TAIL"), require = 0)
    private void jayver$resetChunkBudget(CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null) {
            state.perf().beginFrame();
        }
    }
}
