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
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Custom Block Overlay (MC 26.3): emits crisp custom-colored wireframe and
 * optional translucent fill via native Vulkan-safe {@link Gizmos}.
 *
 * <p>Caches inflated world-space {@link AABB} arrays keyed by
 * {@code (blockX, blockY, blockZ, VoxelShape)} reference and caches
 * {@link GizmoStyle} when color/width/fill settings are unchanged — zero
 * steady-state allocations while targeting the same block.</p>
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {

    @Unique private int jayver$lastX = Integer.MIN_VALUE;
    @Unique private int jayver$lastY = Integer.MIN_VALUE;
    @Unique private int jayver$lastZ = Integer.MIN_VALUE;
    @Unique private VoxelShape jayver$lastShape;
    @Unique private AABB[] jayver$cachedWorldBoxes = new AABB[0];

    @Unique private GizmoStyle jayver$cachedStyle;
    @Unique private int jayver$lastStroke;
    @Unique private int jayver$lastFill;
    @Unique private float jayver$lastLineWidth = -1.0f;
    @Unique private boolean jayver$lastShowFill;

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
        VoxelShape shape = outline.shape();
        int ox = pos.getX();
        int oy = pos.getY();
        int oz = pos.getZ();

        if (shape != jayver$lastShape || ox != jayver$lastX || oy != jayver$lastY || oz != jayver$lastZ) {
            jayver$lastShape = shape;
            jayver$lastX = ox;
            jayver$lastY = oy;
            jayver$lastZ = oz;
            List<AABB> localBoxes = shape.toAabbs();
            int n = localBoxes.size();
            AABB[] world = new AABB[n];
            for (int i = 0; i < n; i++) {
                world[i] = localBoxes.get(i).move(ox, oy, oz).inflate(0.002);
            }
            jayver$cachedWorldBoxes = world;
        }

        int strokeColor = mod.effectiveOutlineColor();
        float lineWidth = mod.lineWidth();
        boolean showFill = mod.showFill();
        int fillColor = showFill ? mod.effectiveFillColor() : 0;

        GizmoStyle style = jayver$cachedStyle;
        if (style == null || strokeColor != jayver$lastStroke || fillColor != jayver$lastFill
                || lineWidth != jayver$lastLineWidth || showFill != jayver$lastShowFill) {
            jayver$lastStroke = strokeColor;
            jayver$lastFill = fillColor;
            jayver$lastLineWidth = lineWidth;
            jayver$lastShowFill = showFill;
            style = showFill
                    ? GizmoStyle.strokeAndFill(strokeColor, lineWidth, fillColor)
                    : GizmoStyle.stroke(strokeColor, lineWidth);
            jayver$cachedStyle = style;
        }

        AABB[] boxes = jayver$cachedWorldBoxes;
        for (int i = 0; i < boxes.length; i++) {
            Gizmos.cuboid(boxes[i], style);
        }
        ci.cancel();
    }
}
