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
            jayver$emitChunkOverlay(mc);
            jayver$emitWaypoints(mc);
            ci.cancel();
        }
    }

    @Inject(method = "emitGizmos", at = @At("TAIL"), require = 0)
    private void jayver$customHitboxesTail(Frustum frustum, double camX, double camY, double camZ,
                                           float partialTicks, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null) {
            jayver$emitCustomHitboxes(mc, frustum, partialTicks);
            jayver$emitChunkOverlay(mc);
            jayver$emitWaypoints(mc);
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

    @Unique private static int[] jayver$lightX = new int[256];
    @Unique private static int[] jayver$lightY = new int[256];
    @Unique private static int[] jayver$lightZ = new int[256];
    @Unique private static int[] jayver$lightCol = new int[256];
    @Unique private static int jayver$lightCount;
    @Unique private static int jayver$lightLastPx = Integer.MIN_VALUE;
    @Unique private static int jayver$lightLastPy = Integer.MIN_VALUE;
    @Unique private static int jayver$lightLastPz = Integer.MIN_VALUE;
    @Unique private static int jayver$lightLastRadius = -1;
    @Unique private static Object jayver$lightLastLevel;
    @Unique private static long jayver$lightLastTick = Long.MIN_VALUE;

    @Unique
    private static void jayver$emitChunkOverlay(Minecraft mc) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || !state.chunkOverlayModule().isEnabled()
                || mc.level == null || mc.player == null) {
            jayver$lightCount = 0;
            jayver$lightLastLevel = null;
            return;
        }
        var mod = state.chunkOverlayModule();
        if (mod.showChunkBorders()) {
            int cx = mc.player.getBlockX() >> 4;
            int cz = mc.player.getBlockZ() >> 4;
            double x0 = cx << 4;
            double z0 = cz << 4;
            double x1 = x0 + 16.0;
            double z1 = z0 + 16.0;
            double minY = mc.level.getMinY();
            double maxY = Math.min(mc.level.getMaxY(), mc.player.getY() + 48.0);
            int cornerCol = mod.borderColor();
            int subCol = mod.subBorderColor();

            Gizmos.line(new Vec3(x0, minY, z0), new Vec3(x0, maxY, z0), cornerCol);
            Gizmos.line(new Vec3(x1, minY, z0), new Vec3(x1, maxY, z0), cornerCol);
            Gizmos.line(new Vec3(x0, minY, z1), new Vec3(x0, maxY, z1), cornerCol);
            Gizmos.line(new Vec3(x1, minY, z1), new Vec3(x1, maxY, z1), cornerCol);

            int baseY = (mc.player.getBlockY() >> 4) << 4;
            for (int y = Math.max(mc.level.getMinY(), baseY - 16); y <= Math.min(mc.level.getMaxY(), baseY + 32); y += 16) {
                Gizmos.line(new Vec3(x0, y, z0), new Vec3(x1, y, z0), subCol);
                Gizmos.line(new Vec3(x1, y, z0), new Vec3(x1, y, z1), subCol);
                Gizmos.line(new Vec3(x1, y, z1), new Vec3(x0, y, z1), subCol);
                Gizmos.line(new Vec3(x0, y, z1), new Vec3(x0, y, z0), subCol);
            }
        }

        if (mod.showLightOverlay()) {
            int r = Math.min(12, mod.lightRadius());
            int px = mc.player.getBlockX();
            int py = mc.player.getBlockY();
            int pz = mc.player.getBlockZ();
            long gameTick = mc.level.getGameTime();
            boolean dirty = jayver$lightLastLevel != mc.level
                    || jayver$lightLastRadius != r
                    || px != jayver$lightLastPx
                    || py != jayver$lightLastPy
                    || pz != jayver$lightLastPz
                    || (gameTick - jayver$lightLastTick) >= 10L
                    || gameTick < jayver$lightLastTick;

            if (dirty) {
                jayver$lightLastLevel = mc.level;
                jayver$lightLastRadius = r;
                jayver$lightLastPx = px;
                jayver$lightLastPy = py;
                jayver$lightLastPz = pz;
                jayver$lightLastTick = gameTick;
                int count = 0;
                net.minecraft.core.BlockPos.MutableBlockPos mpos = new net.minecraft.core.BlockPos.MutableBlockPos();
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        for (int dy = -2; dy <= 2; dy++) {
                            mpos.set(px + dx, py + dy, pz + dz);
                            if (!mc.level.getBlockState(mpos).isAir()) {
                                continue;
                            }
                            int blockLight = mc.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, mpos);
                            if (blockLight > 0) {
                                continue;
                            }
                            mpos.setY(py + dy - 1);
                            if (!mc.level.getBlockState(mpos).isSolidRender()) {
                                continue;
                            }
                            mpos.setY(py + dy);
                            int skyLight = mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, mpos);
                            int markCol = skyLight == 0 ? 0xCCF87171 : 0xAAFACC15;
                            if (count >= jayver$lightX.length) {
                                int next = jayver$lightX.length * 2;
                                jayver$lightX = java.util.Arrays.copyOf(jayver$lightX, next);
                                jayver$lightY = java.util.Arrays.copyOf(jayver$lightY, next);
                                jayver$lightZ = java.util.Arrays.copyOf(jayver$lightZ, next);
                                jayver$lightCol = java.util.Arrays.copyOf(jayver$lightCol, next);
                            }
                            jayver$lightX[count] = px + dx;
                            jayver$lightY[count] = py + dy;
                            jayver$lightZ[count] = pz + dz;
                            jayver$lightCol[count] = markCol;
                            count++;
                        }
                    }
                }
                jayver$lightCount = count;
            }

            for (int i = 0; i < jayver$lightCount; i++) {
                double bx = jayver$lightX[i];
                double by = jayver$lightY[i] + 0.04;
                double bz = jayver$lightZ[i];
                int markCol = jayver$lightCol[i];
                Gizmos.line(new Vec3(bx + 0.25, by, bz + 0.25), new Vec3(bx + 0.75, by, bz + 0.75), markCol);
                Gizmos.line(new Vec3(bx + 0.75, by, bz + 0.25), new Vec3(bx + 0.25, by, bz + 0.75), markCol);
            }
        } else {
            jayver$lightCount = 0;
        }
    }

    @Unique
    private static void jayver$emitWaypoints(Minecraft mc) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || !state.waypointsModule().isEnabled()
                || state.fairPlay().isLocked("waypoints")
                || mc.level == null || mc.player == null) {
            return;
        }
        var waypoints = state.config().waypoints;
        if (waypoints.isEmpty()) {
            return;
        }
        String server = dev.jayver.client.fabric26.modules.WaypointsModule.currentServerKey(mc);
        String dim = dev.jayver.client.fabric26.modules.WaypointsModule.currentDimensionKey(mc);
        double maxDist = state.waypointsModule().maxDistance();
        double maxDistSq = maxDist * maxDist;
        double px = mc.player.getX();
        double py = mc.player.getY();
        double pz = mc.player.getZ();

        for (int i = 0; i < waypoints.size(); i++) {
            var wp = waypoints.get(i);
            if (wp == null || !wp.visible || !server.equals(wp.server) || !dim.equals(wp.dimension)) {
                continue;
            }
            double wx = wp.x + 0.5;
            double wy = wp.y + 0.5;
            double wz = wp.z + 0.5;
            double dsq = (wx - px) * (wx - px) + (wy - py) * (wy - py) + (wz - pz) * (wz - pz);
            if (dsq > maxDistSq) {
                continue;
            }
            int col = wp.color;
            int fillCol = (0x38 << 24) | (col & 0x00FFFFFF);
            AABB marker = new AABB(wp.x + 0.25, wp.y + 0.1, wp.z + 0.25, wp.x + 0.75, wp.y + 0.9, wp.z + 0.75);
            Gizmos.cuboid(marker, GizmoStyle.strokeAndFill(col, 2.0f, fillCol));
            Gizmos.line(new Vec3(wx, wp.y, wz), new Vec3(wx, Math.min(mc.level.getMaxY(), wp.y + 64.0), wz),
                    (0x88 << 24) | (col & 0x00FFFFFF));
        }
    }
}
