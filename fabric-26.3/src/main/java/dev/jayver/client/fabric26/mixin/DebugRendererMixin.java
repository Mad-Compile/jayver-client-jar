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
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Short-circuits inactive vanilla debug renderers (avoiding per-frame
 * {@code createDebugValueAccess()} overhead) and emits frustum-culled
 * FairPlay-gated Custom Hitboxes (MC 26.3) using native {@link Gizmos}.
 */
@Mixin(DebugRenderer.class)
public abstract class DebugRendererMixin {

    @Shadow
    @Final
    private List<?> renderers;

    @Shadow
    private long lastDebugEntriesVersion;

    @Inject(method = "emitGizmos", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$shortCircuitInactiveDebug(Frustum frustum, double camX, double camY, double camZ,
                                                  float partialTicks, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.debugEntries == null) {
            return;
        }
        if (mc.debugEntries.getCurrentlyEnabledVersion() == this.lastDebugEntriesVersion
                && this.renderers.isEmpty()) {
            jayver$emitCustomHitboxes(mc, frustum, partialTicks);
            ci.cancel();
        }
    }

    @Inject(method = "emitGizmos", at = @At("TAIL"), require = 0)
    private void jayver$customHitboxesTail(Frustum frustum, double camX, double camY, double camZ,
                                           float partialTicks, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null) {
            jayver$emitCustomHitboxes(mc, frustum, partialTicks);
        }
    }

    @Unique
    private static void jayver$emitCustomHitboxes(Minecraft mc, Frustum frustum, float partialTicks) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || !state.customHitboxesModule().isEnabled()
                || state.fairPlay().isLocked("custom_hitboxes")
                || mc.level == null) {
            return;
        }
        var s = state.customHitboxesModule().settings();
        boolean showPlayers = s.getBoolean("players");
        boolean showProjectiles = s.getBoolean("projectiles");
        boolean showItems = s.getBoolean("items");
        if (!showPlayers && !showProjectiles && !showItems) {
            return;
        }
        boolean eyeLine = s.getBoolean("eyeHeightLine");
        boolean lookVec = s.getBoolean("lookVector");
        int playerColor = s.getColor("playerColor");
        int projectileColor = s.getColor("projectileColor");
        int itemColor = s.getColor("itemColor");
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity == mc.player && firstPerson) {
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
            AABB box = entity.getBoundingBox().move(lerped.x - base.x, lerped.y - base.y, lerped.z - base.z);
            if (frustum != null && !frustum.isVisible(box)) {
                continue;
            }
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
