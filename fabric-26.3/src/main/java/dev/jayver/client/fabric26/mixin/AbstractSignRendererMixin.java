package dev.jayver.client.fabric26.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.perf.RenderPerfState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import net.minecraft.client.renderer.blockentity.state.SignRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Skips sign text submission beyond configured distance (MC 26.3).
 */
@Mixin(AbstractSignRenderer.class)
public abstract class AbstractSignRendererMixin<S extends SignRenderState> {

    @Inject(method = "submitSignText", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$cullDistantSignText(S renderState, PoseStack poseStack,
                                            SubmitNodeCollector collector, SignText signText,
                                            CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || renderState == null || renderState.blockPos == null) {
            return;
        }
        RenderPerfState perf = state.perf();
        if (!perf.signTextCull) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gameRenderer == null) {
            return;
        }
        Vec3 cam = mc.gameRenderer.mainCamera().position();
        BlockPos pos = renderState.blockPos;
        double dx = (pos.getX() + 0.5) - cam.x;
        double dy = (pos.getY() + 0.5) - cam.y;
        double dz = (pos.getZ() + 0.5) - cam.z;
        if (dx * dx + dy * dy + dz * dz > perf.maxSignDistSq) {
            ci.cancel();
        }
    }
}
