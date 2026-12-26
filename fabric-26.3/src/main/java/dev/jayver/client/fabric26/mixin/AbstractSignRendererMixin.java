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
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Skips sign text submission beyond configured distance AND culls back-facing
 * sign text using the camera-relative sign-face normal (MC 26.3).
 */
@Mixin(AbstractSignRenderer.class)
public abstract class AbstractSignRendererMixin<S extends SignRenderState> {

    @Inject(method = "submitSignText", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$cullSignText(S renderState, PoseStack poseStack,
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

        // Back-face cull using PoseStack's camera-relative translation & orthonormal normal Z axis.
        if (poseStack != null) {
            PoseStack.Pose last = poseStack.last();
            Matrix4f pose = last.pose();
            Matrix3f norm = last.normal();
            float tx = pose.m30();
            float ty = pose.m31();
            float tz = pose.m32();
            float distSqPose = tx * tx + ty * ty + tz * tz;
            if (distSqPose > 2.25f) {
                float nx = norm.m20();
                float ny = norm.m21();
                float nz = norm.m22();
                float dot = tx * nx + ty * ny + tz * nz;
                if (dot > 0.08f) {
                    ci.cancel();
                    return;
                }
            }
        }

        double camX;
        double camY;
        double camZ;
        if (perf.hasCamera) {
            camX = perf.camX;
            camY = perf.camY;
            camZ = perf.camZ;
        } else {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.gameRenderer == null) {
                return;
            }
            Vec3 cam = mc.gameRenderer.mainCamera().position();
            camX = cam.x;
            camY = cam.y;
            camZ = cam.z;
        }
        BlockPos pos = renderState.blockPos;
        double dx = (pos.getX() + 0.5) - camX;
        double dy = (pos.getY() + 0.5) - camY;
        double dz = (pos.getZ() + 0.5) - camZ;
        if (dx * dx + dy * dy + dz * dz > perf.maxSignDistSq) {
            ci.cancel();
        }
    }
}
