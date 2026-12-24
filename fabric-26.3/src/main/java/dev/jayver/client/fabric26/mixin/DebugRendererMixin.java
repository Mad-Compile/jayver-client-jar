package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Custom Hitboxes (MC 26.3) using native {@link Gizmos}. FairPlay-gated and
 * strictly skips invisible entities.
 */
@Mixin(DebugRenderer.class)
public abstract class DebugRendererMixin {

    @Inject(method = "emitGizmos", at = @At("TAIL"), require = 0)
    private void jayver$customHitboxes(Frustum frustum, double camX, double camY, double camZ,
                                       float partialTicks, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || !state.customHitboxesModule().isEnabled()
                || state.fairPlay().isLocked("custom_hitboxes")) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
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

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity == mc.player && mc.options.getCameraType().isFirstPerson()) {
                continue;
            }
            if (entity.isInvisible() || entity.isRemoved()) {
                continue;
            }
            int color;
            if (entity instanceof Player) {
                if (!showPlayers) continue;
                color = playerColor;
            } else if (entity instanceof Projectile) {
                if (!showProjectiles) continue;
                color = projectileColor;
            } else if (entity instanceof ItemEntity) {
                if (!showItems) continue;
                color = itemColor;
            } else {
                continue;
            }

            Vec3 base = entity.position();
            Vec3 lerped = entity.getPosition(partialTicks);
            Vec3 delta = lerped.subtract(base);
            AABB box = entity.getBoundingBox().move(delta);
            Gizmos.cuboid(box, GizmoStyle.stroke(color));

            if (eyeLine && entity instanceof Player) {
                double ey = lerped.y + entity.getEyeHeight();
                AABB eyeBand = new AABB(box.minX, ey - 0.01, box.minZ, box.maxX, ey + 0.01, box.maxZ);
                Gizmos.cuboid(eyeBand, GizmoStyle.stroke(0xFFFF4444));
            }
            if (lookVec && entity instanceof Player) {
                Vec3 eye = lerped.add(0.0, entity.getEyeHeight(), 0.0);
                Vec3 dir = entity.getViewVector(partialTicks).scale(2.0);
                Gizmos.line(eye, eye.add(dir), 0xFF38BDF8);
            }
        }
    }
}
