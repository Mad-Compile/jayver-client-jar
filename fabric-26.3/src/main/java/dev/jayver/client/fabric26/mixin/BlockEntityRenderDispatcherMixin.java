package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.perf.OcclusionCuller;
import dev.jayver.client.fabric26.perf.PerfCompat;
import dev.jayver.client.fabric26.perf.RenderPerfState;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Distance fast-reject and async voxel-DDA occlusion culling for block entities (MC 26.3).
 */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityRenderDispatcherMixin {

    @Shadow
    private Vec3 cameraPos;

    @Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true, require = 0)
    private <E extends BlockEntity, S extends BlockEntityRenderState> void jayver$cullBlockEntity(
            E blockEntity, float partialTicks,
            ModelFeatureRenderer.CrumblingOverlay crumblingOverlay, boolean hasTime,
            CallbackInfoReturnable<S> cir) {
        if (blockEntity == null || !PerfCompat.shouldRunOcclusionCulling()) {
            return;
        }
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        RenderPerfState perf = state.perf();
        if (!perf.cullBlockEntities) {
            return;
        }
        BlockPos pos = blockEntity.getBlockPos();
        Vec3 cam = this.cameraPos;
        if (cam != null) {
            double dx = (pos.getX() + 0.5) - cam.x;
            double dy = (pos.getY() + 0.5) - cam.y;
            double dz = (pos.getZ() + 0.5) - cam.z;
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq <= 16.0) {
                return; // Keep nearby block entities always visible.
            }
            if (distSq > perf.maxBlockEntityDistSq) {
                cir.setReturnValue(null);
                return;
            }
        }
        OcclusionCuller culler = OcclusionCuller.instance();
        culler.registerBlockEntity(blockEntity);
        if (culler.isBlockEntityOccluded(pos.asLong())) {
            cir.setReturnValue(null);
        }
    }
}
