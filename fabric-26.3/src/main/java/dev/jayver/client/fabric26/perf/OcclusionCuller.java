package dev.jayver.client.fabric26.perf;

import it.unimi.dsi.fastutil.ints.Int2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Lightweight async 3D Amanatides-Woo voxel DDA occlusion culler (MC 26.3).
 *
 * <p>Runs visibility raycasts on a single low-priority daemon thread on a ~10ms
 * cadence and atomically swaps primitive-backed maps so the render thread does
 * O(1), zero-allocation visibility lookups.</p>
 *
 * <p>Safety invariants: never mutates Minecraft world state off-thread, uses
 * {@code getChunkNow} (never forces chunk loads), catches transient chunk
 * unload races gracefully, and shuts down/clears cleanly on disconnect.</p>
 */
public final class OcclusionCuller {

    private static final int MAX_DDA_STEPS = 96;
    private static final long TICK_SLEEP_MS = 10L;

    private record EntityProbe(int id, double minX, double minY, double minZ,
                               double maxX, double maxY, double maxZ) {
    }

    private record BlockProbe(long posKey, int x, int y, int z) {
    }

    private record WorkSnapshot(ClientLevel level, double camX, double camY, double camZ,
                                List<EntityProbe> entities, List<BlockProbe> blockEntities) {
    }

    private static final OcclusionCuller INSTANCE = new OcclusionCuller();

    private final AtomicBoolean running = new AtomicBoolean(false);
    private Thread worker;
    private volatile WorkSnapshot pendingWork;
    private volatile Int2BooleanOpenHashMap occludedEntities = new Int2BooleanOpenHashMap();
    private volatile Long2BooleanOpenHashMap occludedBlockEntities = new Long2BooleanOpenHashMap();
    private volatile ClientLevel trackedLevel;
    private final List<BlockProbe> pendingBlockProbes = new ArrayList<>(128);
    private final List<EntityProbe> stagingEntities = new ArrayList<>(128);
    private final List<BlockProbe> stagingBlocks = new ArrayList<>(128);
    private long lastSubmitMs;

    private OcclusionCuller() {
    }

    public static OcclusionCuller instance() {
        return INSTANCE;
    }

    /** Called on the client thread every frame/tick to keep the worker fed without stalling render. */
    public void submitFrame(Minecraft mc, boolean cullEntities, boolean cullBlockEntities, double maxEntityDistSq) {
        if (!PerfCompat.shouldRunOcclusionCulling() || (!cullEntities && !cullBlockEntities)) {
            if (running.get()) {
                reset();
            }
            return;
        }
        if (mc == null || mc.level == null || mc.player == null || mc.gameRenderer == null) {
            reset();
            return;
        }
        ClientLevel level = mc.level;
        if (trackedLevel != level) {
            reset();
            trackedLevel = level;
        }
        long now = System.currentTimeMillis();
        if (now - lastSubmitMs < TICK_SLEEP_MS) {
            return;
        }
        lastSubmitMs = now;
        ensureStarted();

        Vec3 cam = mc.gameRenderer.mainCamera().position();
        stagingEntities.clear();
        if (cullEntities) {
            double cullMaxSq = Math.max(256.0, maxEntityDistSq);
            for (Entity entity : level.entitiesForRendering()) {
                if (entity == mc.player || entity.isRemoved() || entity.isCurrentlyGlowing()) {
                    continue;
                }
                double dx = entity.getX() - cam.x;
                double dy = entity.getY() - cam.y;
                double dz = entity.getZ() - cam.z;
                double distSq = dx * dx + dy * dy + dz * dz;
                if (distSq <= 16.0 || distSq > cullMaxSq) {
                    continue; // Never cull within 4 blocks; distance fast-reject handles far entities.
                }
                AABB box = entity.getBoundingBox();
                stagingEntities.add(new EntityProbe(entity.getId(),
                        box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ));
            }
        }

        stagingBlocks.clear();
        if (cullBlockEntities && !pendingBlockProbes.isEmpty()) {
            stagingBlocks.addAll(pendingBlockProbes);
            pendingBlockProbes.clear();
        }

        pendingWork = new WorkSnapshot(level, cam.x, cam.y, cam.z,
                new ArrayList<>(stagingEntities),
                stagingBlocks.isEmpty() ? List.of() : new ArrayList<>(stagingBlocks));
    }

    /** Queues a block entity for async occlusion testing (called safely from client render extraction). */
    public void registerBlockEntity(BlockEntity be) {
        if (be == null || !running.get() || pendingBlockProbes.size() >= 256) {
            return;
        }
        BlockPos p = be.getBlockPos();
        pendingBlockProbes.add(new BlockProbe(p.asLong(), p.getX(), p.getY(), p.getZ()));
    }

    /** O(1), zero-allocation render-thread lookup for entity occlusion. */
    public boolean isEntityOccluded(int entityId) {
        return occludedEntities.get(entityId);
    }

    /** O(1), zero-allocation render-thread lookup for block entity occlusion. */
    public boolean isBlockEntityOccluded(long posKey) {
        return occludedBlockEntities.get(posKey);
    }

    public int occludedEntityCount() {
        return occludedEntities.size();
    }

    private void ensureStarted() {
        if (running.compareAndSet(false, true)) {
            Thread t = new Thread(this::workerLoop, "jayver-occlusion-culler");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY + 1);
            this.worker = t;
            t.start();
        }
    }

    public void reset() {
        running.set(false);
        pendingWork = null;
        trackedLevel = null;
        pendingBlockProbes.clear();
        occludedEntities = new Int2BooleanOpenHashMap();
        occludedBlockEntities = new Long2BooleanOpenHashMap();
        Thread t = this.worker;
        this.worker = null;
        if (t != null) {
            t.interrupt();
        }
    }

    private void workerLoop() {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        while (running.get()) {
            try {
                WorkSnapshot work = this.pendingWork;
                this.pendingWork = null;
                if (work == null || work.level != trackedLevel) {
                    Thread.sleep(TICK_SLEEP_MS);
                    continue;
                }

                Int2BooleanOpenHashMap nextEnt = new Int2BooleanOpenHashMap(Math.max(16, work.entities.size()));
                for (int i = 0; i < work.entities.size(); i++) {
                    if (!running.get() || work.level != trackedLevel) {
                        return;
                    }
                    EntityProbe p = work.entities.get(i);
                    if (isBoxOccluded(work.level, cursor, work.camX, work.camY, work.camZ,
                            p.minX, p.minY, p.minZ, p.maxX, p.maxY, p.maxZ)) {
                        nextEnt.put(p.id, true);
                    }
                }
                occludedEntities = nextEnt;

                if (!work.blockEntities.isEmpty()) {
                    Long2BooleanOpenHashMap nextBe = new Long2BooleanOpenHashMap(work.blockEntities.size());
                    for (int i = 0; i < work.blockEntities.size(); i++) {
                        if (!running.get() || work.level != trackedLevel) {
                            return;
                        }
                        BlockProbe bp = work.blockEntities.get(i);
                        if (isBoxOccluded(work.level, cursor, work.camX, work.camY, work.camZ,
                                bp.x, bp.y, bp.z, bp.x + 1.0, bp.y + 1.0, bp.z + 1.0)) {
                            nextBe.put(bp.posKey, true);
                        }
                    }
                    occludedBlockEntities = nextBe;
                }

                Thread.sleep(TICK_SLEEP_MS);
            } catch (InterruptedException ignored) {
                if (!running.get()) {
                    return;
                }
            } catch (Throwable ignored) {
                // Transient chunk unload race while reading off-thread — skip safely.
            }
        }
    }

    /**
     * Tests center + 4 corners with Amanatides-Woo 3D voxel DDA. Returns {@code true}
     * only if every sampled ray hits a fully opaque solid block before reaching the box.
     */
    private static boolean isBoxOccluded(ClientLevel level, BlockPos.MutableBlockPos cursor,
                                         double cx, double cy, double cz,
                                         double minX, double minY, double minZ,
                                         double maxX, double maxY, double maxZ) {
        double midX = (minX + maxX) * 0.5;
        double midY = (minY + maxY) * 0.5;
        double midZ = (minZ + maxZ) * 0.5;
        if (!rayBlocked(level, cursor, cx, cy, cz, midX, midY, midZ)) return false;
        if (!rayBlocked(level, cursor, cx, cy, cz, minX + 0.05, maxY - 0.05, minZ + 0.05)) return false;
        if (!rayBlocked(level, cursor, cx, cy, cz, maxX - 0.05, maxY - 0.05, maxZ - 0.05)) return false;
        if (!rayBlocked(level, cursor, cx, cy, cz, minX + 0.05, minY + 0.05, maxZ - 0.05)) return false;
        if (!rayBlocked(level, cursor, cx, cy, cz, maxX - 0.05, minY + 0.05, minZ + 0.05)) return false;
        return true;
    }

    /** Fast Amanatides-Woo 3D voxel DDA traversal. */
    private static boolean rayBlocked(ClientLevel level, BlockPos.MutableBlockPos cursor,
                                      double x0, double y0, double z0,
                                      double x1, double y1, double z1) {
        double dx = x1 - x0;
        double dy = y1 - y0;
        double dz = z1 - z0;

        int x = floor(x0);
        int y = floor(y0);
        int z = floor(z0);
        int tx = floor(x1);
        int ty = floor(y1);
        int tz = floor(z1);

        int stepX = dx > 0 ? 1 : (dx < 0 ? -1 : 0);
        int stepY = dy > 0 ? 1 : (dy < 0 ? -1 : 0);
        int stepZ = dz > 0 ? 1 : (dz < 0 ? -1 : 0);

        double tDeltaX = stepX != 0 ? Math.abs(1.0 / dx) : Double.MAX_VALUE;
        double tDeltaY = stepY != 0 ? Math.abs(1.0 / dy) : Double.MAX_VALUE;
        double tDeltaZ = stepZ != 0 ? Math.abs(1.0 / dz) : Double.MAX_VALUE;

        double tMaxX = stepX > 0 ? (x + 1.0 - x0) * tDeltaX : (stepX < 0 ? (x0 - x) * tDeltaX : Double.MAX_VALUE);
        double tMaxY = stepY > 0 ? (y + 1.0 - y0) * tDeltaY : (stepY < 0 ? (y0 - y) * tDeltaY : Double.MAX_VALUE);
        double tMaxZ = stepZ > 0 ? (z + 1.0 - z0) * tDeltaZ : (stepZ < 0 ? (z0 - z) * tDeltaZ : Double.MAX_VALUE);

        var chunkSource = level.getChunkSource();
        int lastCx = Integer.MIN_VALUE;
        int lastCz = Integer.MIN_VALUE;
        LevelChunk cachedChunk = null;

        for (int step = 0; step < MAX_DDA_STEPS; step++) {
            if (x == tx && y == ty && z == tz) {
                return false;
            }
            if (step > 0) {
                int cx = x >> 4;
                int cz = z >> 4;
                if (cx != lastCx || cz != lastCz) {
                    lastCx = cx;
                    lastCz = cz;
                    cachedChunk = chunkSource.getChunkNow(cx, cz);
                }
                if (cachedChunk == null) {
                    return false; // Conservative: never cull through unloaded chunks.
                }
                cursor.set(x, y, z);
                BlockState state = cachedChunk.getBlockState(cursor);
                if (!state.isAir() && state.canOcclude() && state.isSolidRender()) {
                    return true;
                }
            }
            if (tMaxX < tMaxY) {
                if (tMaxX < tMaxZ) {
                    x += stepX;
                    tMaxX += tDeltaX;
                } else {
                    z += stepZ;
                    tMaxZ += tDeltaZ;
                }
            } else {
                if (tMaxY < tMaxZ) {
                    y += stepY;
                    tMaxY += tDeltaY;
                } else {
                    z += stepZ;
                    tMaxZ += tDeltaZ;
                }
            }
        }
        return false;
    }

    private static int floor(double v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }
}
