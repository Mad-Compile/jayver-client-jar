package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Client-side visual Weather Changer (Yarn 1.21.11).
 */
@Mixin(World.class)
public abstract class WorldWeatherMixin {

    @Inject(method = "getRainGradient", at = @At("RETURN"), cancellable = true, require = 0)
    private void jayver$rainOverride(float delta, CallbackInfoReturnable<Float> cir) {
        World self = (World) (Object) this;
        if (!self.isClient()) {
            return;
        }
        JayverClientState state = JayverClientMod.state();
        if (state == null) {
            return;
        }
        float override = state.weatherChangerModule().rainOverride();
        if (override >= 0.0f) {
            cir.setReturnValue(override);
        }
    }

    @Inject(method = "getThunderGradient", at = @At("RETURN"), cancellable = true, require = 0)
    private void jayver$thunderOverride(float delta, CallbackInfoReturnable<Float> cir) {
        World self = (World) (Object) this;
        if (!self.isClient()) {
            return;
        }
        JayverClientState state = JayverClientMod.state();
        if (state == null) {
            return;
        }
        float override = state.weatherChangerModule().thunderOverride();
        if (override >= 0.0f) {
            cir.setReturnValue(override);
        }
    }
}
