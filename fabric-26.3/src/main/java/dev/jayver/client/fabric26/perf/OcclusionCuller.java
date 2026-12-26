package dev.jayver.client.fabric26.perf;

import it.unimi.dsi.fastutil.ints.Int2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Zero-allocation, generation-guarded async 3D Amanatides-Woo voxel DDA
 * occlusion culler (MC 26.3).
 *
 * <p>Uses double-buffered primitive parallel arrays so {@link #submitFrame}
 * never allocates per-frame {@code ArrayList}s or probe records, deduplicates
 * block entity probes with a {@link LongOpenHashSet}, clears stale block-entity
 * occlusion when the probe set is empty, and guards worker lifetime with a
 * monotonic {@link AtomicInteger} generation token so dimension switches can
 * never spawn duplicate daemon threads.</p>
 */
public final class OcclusionCuller {

    private static final int MAX_DDA_STEPS = 96;
    private static final long TICK_SLEEP_MS = 10L;
    private static final int MAX_BLOCK_PROBES = 512;
    private static final int INITIAL_ENT_CAP = 256;

    /** Reusable primitive probe container swapped between client and worker threads. */
    private static final class WorkBuffer {
        ClientLevel level;
        int gen;
        double camX;
        double camY;
        double camZ;

        int entCount;
        int[] entIds = new int[INITIAL_ENT_CAP];
        double[] entBounds = new double[INITIAL_ENT_CAP * 6]; // minX,minY,minZ,maxX,maxY,maxZ

        int beCount;
        long[] beKeys = new long[MAX_BLOCK_PROBES];
        int[] beCoords = new int[MAX_BLOCK_PROBES * 3]; // x,y,z

        void clear() {
            level = null;
            entCount = 0;
            beCount = 0;
        }

        void addEntity(int id, double minX, double minY, double minZ,
                       double maxX, double maxY, double maxZ) {
            if (entCount >= entIds.length) {
                int next = entIds.length * 2;
                entIds = Arrays.copyOf(entIds, next);
                entBounds = Arrays.copyOf(entBounds, next * 6);
            }
            int i = entCount++;
            entIds[i] = id;
            int b = i * 6;
            entBounds[b] = minX;
            entBounds[b + 1] = minY;
            entBounds[b + 2] = minZ;
            entBounds[b + 3] = maxX;
            entBounds[b + 4] = maxY;
            entBounds[b + 5] = maxZ;
        }

        void addBlockEntity(long posKey, int x, int y, int z) {
            if (beCount >= beKeys.length) {
                return;
            }
            int i = beCount++;
            beKeys[i] = posKey;
            int c = i * 3;
            beCoords[c] = x;
            beCoords[c + 1] = y;
            beCoords[c + 2] = z;
        }
    }

    private static final OcclusionCuller INSTANCE = new OcclusionCuller();

    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicInteger workerGen = new AtomicInteger(0);
    private final AtomicReference<WorkBuffer> pendingWork = new AtomicReference<>();
    private final WorkBuffer[] buffers = {new WorkBuffer(), new WorkBuffer()};
    private int writeIndex;

    // Client-thread-only deduplicated block entity probe queue.
    private final LongOpenHashSet pendingBlockKeys = new LongOpenHashSet(MAX_BLOCK_PROBES);
    private final long[] pendingBeKeys = new long[MAX_BLOCK_PROBES];
    private final int[] pendingBeCoords = new int[MAX_BLOCK_PROBES * 3];
    private int pendingBeCount;

    private volatile Thread worker;
    private volatile Int2BooleanOpenHashMap occludedEntities = new Int2BooleanOpenHashMap();
    private volatile Long2BooleanOpenHashMap occludedBlockEntities = new Long2BooleanOpenHashMap();
    private volatile ClientLevel trackedLevel;
    private long lastSubmitMs;

    private OcclusionCuller() {
    }

    public static OcclusionCuller instance() {
        return INSTANCE;
    }

    /** Called on the client thread every frame/tick to feed the worker with zero heap churn. */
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
        int gen = ensureStarted();

        // Pick a buffer not currently queued for the worker.
        WorkBuffer queued = pendingWork.get();
        WorkBuffer buf = buffers[writeIndex];
        if (buf == queued) {
            writeIndex ^= 1;
            buf = buffers[writeIndex];
        }
        writeIndex ^= 1;
        buf.clear();
        buf.level = level;
        buf.gen = gen;

        Vec3 cam = mc.gameRenderer.mainCamera().position();
        buf.camX = cam.x;
        buf.camY = cam.y;
        buf.camZ = cam.z;

        if (cullEntities) {
            double cullMaxSq = Math.max(256.0, maxEntityDistSq);
            for (Entity entity : level.entitiesForRendering()) {
                if (entity == mc.player || entity.isRemoved() || entity.isCurrentlyGlowing()
                        || entity == mc.crosshairPickEntity
                        || entity instanceof Projectile
                        || entity instanceof EnderDragon
                        || entity instanceof WitherBoss) {
                    continue;
                }
                double dx = entity.getX() - cam.x;
                double dy = entity.getY() - cam.y;
                double dz = entity.getZ() - cam.z;
                double distSq = dx * dx + dy * dy + dz * dz;
                if (distSq <= 16.0 || distSq > cullMaxSq) {
                    continue;
                }
                AABB box = entity.getBoundingBox();
                buf.addEntity(entity.getId(), box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
            }
        }

        if (cullBlockEntities && pendingBeCount > 0) {
            for (int i = 0; i < pendingBeCount; i++) {
                int c = i * 3;
                buf.addBlockEntity(pendingBeKeys[i], pendingBeCoords[c], pendingBeCoords[c + 1], pendingBeCoords[c + 2]);
            }
        }
        pendingBeCount = 0;
        pendingBlockKeys.clear();

        pendingWork.set(buf);
    }

    /** Queues a deduplicated block entity probe (client/render thread only). */
    public void registerBlockEntity(BlockEntity be) {
        if (be == null || !running.get() || pendingBeCount >= MAX_BLOCK_PROBES) {
            return;
        }
        BlockPos p = be.getBlockPos();
        long key = p.asLong();
        if (!pendingBlockKeys.add(key)) {
            return;
        }
        int i = pendingBeCount++;
        pendingBeKeys[i] = key;
        int c = i * 3;
        pendingBeCoords[c] = p.getX();
        pendingBeCoords[c + 1] = p.getY();
        pendingBeCoords[c + 2] = p.getZ();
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

    public int activeGeneration() {
        return workerGen.get();
    }

    private int ensureStarted() {
        if (running.compareAndSet(false, true)) {
            final int myGen = workerGen.incrementAndGet();
            Thread t = new Thread(() -> workerLoop(myGen), "jayver-occlusion-culler-" + myGen);
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY + 1);
            this.worker = t;
            t.start();
            return myGen;
        }
        return workerGen.get();
    }

    public void reset() {
        workerGen.incrementAndGet();
        running.set(false);
        pendingWork.set(null);
        trackedLevel = null;
        pendingBeCount = 0;
        pendingBlockKeys.clear();
        occludedEntities = new Int2BooleanOpenHashMap();
        occludedBlockEntities = new Long2BooleanOpenHashMap();
        Thread t = this.worker;
        this.worker = null;
        if (t != null) {
            t.interrupt();
        }
    }

    private void workerLoop(final int myGen) {
        while (running.get() && workerGen.get() == myGen) {
            try {
                WorkBuffer work = pendingWork.getAndSet(null);
                if (work == null || work.gen != myGen || work.level != trackedLevel) {
                    Thread.sleep(TICK_SLEEP_MS);
                    continue;
                }

                ClientLevel level = work.level;
                Int2BooleanOpenHashMap nextEnt = new Int2BooleanOpenHashMap(Math.max(16, work.entCount));
                for (int i = 0; i < work.entCount; i++) {
                    if (!running.get() || workerGen.get() != myGen || level != trackedLevel) {
                        return;
                    }
                    int b = i * 6;
                    if (isBoxOccluded(level, work.camX, work.camY, work.camZ,
                            work.entBounds[b], work.entBounds[b + 1], work.entBounds[b + 2],
                            work.entBounds[b + 3], work.entBounds[b + 4], work.entBounds[b + 5])) {
                        nextEnt.put(work.entIds[i], true);
                    }
                }
                if (workerGen.get() == myGen && level == trackedLevel) {
                    occludedEntities = nextEnt;
                }

                if (work.beCount == 0) {
                    if (!occludedBlockEntities.isEmpty()) {
                        occludedBlockEntities = new Long2BooleanOpenHashMap();
                    }
                } else {
                    Long2BooleanOpenHashMap nextBe = new Long2BooleanOpenHashMap(work.beCount);
                    for (int i = 0; i < work.beCount; i++) {
                        if (!running.get() || workerGen.get() != myGen || level != trackedLevel) {
                            return;
                        }
                        int c = i * 3;
                        int bx = work.beCoords[c];
                        int by = work.beCoords[c + 1];
                        int bz = work.beCoords[c + 2];
                        if (isBoxOccluded(level, work.camX, work.camY, work.camZ,
                                bx, by, bz, bx + 1.0, by + 1.0, bz + 1.0)) {
                            nextBe.put(work.beKeys[i], true);
                        }
                    }
                    if (workerGen.get() == myGen && level == trackedLevel) {
                        occludedBlockEntities = nextBe;
                    }
                }

                Thread.sleep(TICK_SLEEP_MS);
            } catch (InterruptedException ignored) {
                if (!running.get() || workerGen.get() != myGen) {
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
    private static boolean isBoxOccluded(ClientLevel level,
                                         double cx, double cy, double cz,
                                         double minX, double minY, double minZ,
                                         double maxX, double maxY, double maxZ) {
        double midX = (minX + maxX) * 0.5;
        double midY = (minY + maxY) * 0.5;
        double midZ = (minZ + maxZ) * 0.5;
        if (!rayBlocked(level, cx, cy, cz, midX, midY, midZ)) return false;
        if (!rayBlocked(level, cx, cy, cz, minX + 0.05, maxY - 0.05, minZ + 0.05)) return false;
        if (!rayBlocked(level, cx, cy, cz, maxX - 0.05, maxY - 0.05, maxZ - 0.05)) return false;
        if (!rayBlocked(level, cx, cy, cz, minX + 0.05, minY + 0.05, maxZ - 0.05)) return false;
        if (!rayBlocked(level, cx, cy, cz, maxX - 0.05, minY + 0.05, minZ + 0.05)) return false;
        return true;
    }

    /** Fast Amanatides-Woo 3D voxel DDA traversal (zero BlockPos/Vec3 allocations). */
    private static boolean rayBlocked(ClientLevel level,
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
        int lastSecY = Integer.MIN_VALUE;
        LevelChunk cachedChunk = null;
        net.minecraft.world.level.chunk.LevelChunkSection[] cachedSections = null;
        net.minecraft.world.level.chunk.LevelChunkSection cachedSection = null;
        boolean cachedSectionEmpty = true;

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
                    lastSecY = Integer.MIN_VALUE;
                    cachedChunk = chunkSource.getChunkNow(cx, cz);
                    cachedSections = cachedChunk != null ? cachedChunk.getSections() : null;
                }
                if (cachedChunk == null || cachedSections == null) {
                    return false;
                }
                int secY = y >> 4;
                if (secY != lastSecY) {
                    lastSecY = secY;
                    int secIdx = cachedChunk.getSectionIndexFromSectionY(secY);
                    if (secIdx < 0 || secIdx >= cachedSections.length) {
                        cachedSection = null;
                        cachedSectionEmpty = true;
                    } else {
                        cachedSection = cachedSections[secIdx];
                        cachedSectionEmpty = cachedSection == null || cachedSection.hasOnlyAir();
                    }
                }
                if (!cachedSectionEmpty) {
                    BlockState state = cachedSection.getBlockState(x & 15, y & 15, z & 15);
                    if (!state.isAir() && state.canOcclude() && state.isSolidRender()) {
                        return true;
                    }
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
