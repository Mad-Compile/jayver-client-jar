package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.perf.JayverPulse;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Zero-allocation cached light lookup for particles (MC 26.3).
 *
 * <p>Replaces per-frame {@code BlockPos.containing(x, y, z)} heap allocations
 * and redundant {@code hasChunkAt}/{@code LightCoordsUtil.getLightCoords}
 * calls with a reusable {@link BlockPos.MutableBlockPos} and per-particle
 * block-coordinate cache.</p>
 */
@Mixin(Particle.class)
public abstract class ParticleLightMixin {

    @Unique private static final ThreadLocal<BlockPos.MutableBlockPos> JAYVER_PROBE =
            ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);

    @Shadow @Final protected ClientLevel level;
    @Shadow protected double x;
    @Shadow protected double y;
    @Shadow protected double z;

    @Unique private int jayver$lastBx = Integer.MIN_VALUE;
    @Unique private int jayver$lastBy = Integer.MIN_VALUE;
    @Unique private int jayver$lastBz = Integer.MIN_VALUE;
    @Unique private int jayver$cachedLight;
    @Unique private long jayver$lastLightTick = Long.MIN_VALUE;

    @Inject(method = "getLightCoords", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$cachedParticleLight(float partialTick, CallbackInfoReturnable<Integer> cir) {
        if (JayverPulse.SAFE_MODE || this.level == null) {
            return;
        }
        int bx = Mth.floor(this.x);
        int by = Mth.floor(this.y);
        int bz = Mth.floor(this.z);
        long gameTime = this.level.getGameTime();
        if (bx == jayver$lastBx && by == jayver$lastBy && bz == jayver$lastBz
                && (gameTime - jayver$lastLightTick) < 4L) {
            cir.setReturnValue(jayver$cachedLight);
            return;
        }
        BlockPos.MutableBlockPos probe = JAYVER_PROBE.get();
        probe.set(bx, by, bz);
        int light = this.level.hasChunk(bx >> 4, bz >> 4)
                ? LightCoordsUtil.getLightCoords(this.level, probe)
                : 0x00F00000;
        jayver$lastBx = bx;
        jayver$lastBy = by;
        jayver$lastBz = bz;
        jayver$cachedLight = light;
        jayver$lastLightTick = gameTime;
        cir.setReturnValue(light);
    }
}
