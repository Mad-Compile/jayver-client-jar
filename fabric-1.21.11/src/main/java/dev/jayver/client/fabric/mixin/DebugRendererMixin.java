package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.debug.DebugRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Custom Hitboxes (Yarn 1.21.11) using native {@link GizmoDrawing}. FairPlay-gated
 * and strictly skips invisible entities.
 */
@Mixin(DebugRenderer.class)
public abstract class DebugRendererMixin {

    @Inject(method = "render", at = @At("TAIL"), require = 0)
    private void jayver$customHitboxes(Frustum frustum, double camX, double camY, double camZ,
                                       float tickDelta, CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        if (state == null || !state.customHitboxesModule().isEnabled()
                || state.fairPlay().isLocked("custom_hitboxes")) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) {
            return;
        }
        var s = state.customHitboxesModule().settings();
        boolean showPlayers = s.getBoolean("players");
        boolean showProjectiles = s.getBoolean("projectiles");
        boolean showItems = s.getBoolean("items");
        boolean eyeLine = s.getBoolean("eyeHeightLine");
        boolean lookVec = s.getBoolean("lookVector");
        int playerColor = s.getColor("playerColor");
        int projectileColor = s.getColor("projectileColor");
        int itemColor = s.getColor("itemColor");

        for (Entity entity : mc.world.getEntities()) {
            if (entity == mc.player && mc.options.getPerspective().isFirstPerson()) {
                continue;
            }
            if (entity.isInvisible() || entity.isRemoved()) {
                continue;
            }
            int color;
            if (entity instanceof PlayerEntity) {
                if (!showPlayers) continue;
                color = playerColor;
            } else if (entity instanceof ProjectileEntity) {
                if (!showProjectiles) continue;
                color = projectileColor;
            } else if (entity instanceof ItemEntity) {
                if (!showItems) continue;
                color = itemColor;
            } else {
                continue;
            }

            Vec3d base = entity.getEntityPos();
            Vec3d lerped = entity.getLerpedPos(tickDelta);
            Vec3d delta = lerped.subtract(base);
            Box box = entity.getBoundingBox().offset(delta);
            GizmoDrawing.box(box, DrawStyle.stroked(color));

            if (eyeLine && entity instanceof PlayerEntity) {
                double ey = lerped.y + entity.getStandingEyeHeight();
                Box eyeBand = new Box(box.minX, ey - 0.01, box.minZ, box.maxX, ey + 0.01, box.maxZ);
                GizmoDrawing.box(eyeBand, DrawStyle.stroked(0xFFFF4444));
            }
            if (lookVec && entity instanceof PlayerEntity) {
                Vec3d eye = lerped.add(0.0, entity.getStandingEyeHeight(), 0.0);
                Vec3d dir = entity.getRotationVec(tickDelta).multiply(2.0);
                GizmoDrawing.line(eye, eye.add(dir), 0xFF38BDF8);
            }
        }
    }
}
