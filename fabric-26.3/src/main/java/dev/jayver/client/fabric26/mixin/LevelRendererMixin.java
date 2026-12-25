package dev.jayver.client.fabric26.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.modules.BlockOverlayModule;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Custom Block Overlay (MC 26.3): emits crisp custom-colored wireframe and
 * optional translucent fill via native Vulkan-safe {@link Gizmos}.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {

    @Inject(method = "submitBlockOutline", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$customBlockOverlay(PoseStack poseStack, SubmitNodeCollector collector,
                                           LevelRenderState levelRenderState, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || levelRenderState == null) {
            return;
        }
        BlockOverlayModule mod = state.blockOverlayModule();
        if (!mod.isEnabled()) {
            return;
        }
        BlockOutlineRenderState outline = levelRenderState.blockOutlineRenderState;
        if (outline == null || outline.pos() == null || outline.shape() == null) {
            return;
        }
        BlockPos pos = outline.pos();
        int strokeColor = mod.effectiveOutlineColor();
        float lineWidth = mod.lineWidth();
        boolean showFill = mod.showFill();
        int fillColor = showFill ? mod.effectiveFillColor() : 0;

        GizmoStyle style = showFill
                ? GizmoStyle.strokeAndFill(strokeColor, lineWidth, fillColor)
                : GizmoStyle.stroke(strokeColor, lineWidth);

        double ox = pos.getX();
        double oy = pos.getY();
        double oz = pos.getZ();
        for (AABB localBox : outline.shape().toAabbs()) {
            AABB worldBox = localBox.move(ox, oy, oz).inflate(0.002);
            Gizmos.cuboid(worldBox, style);
        }
        ci.cancel();
    }
}
