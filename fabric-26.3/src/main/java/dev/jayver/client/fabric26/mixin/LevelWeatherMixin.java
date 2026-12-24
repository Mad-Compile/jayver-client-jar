package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Client-side visual Weather Changer (MC 26.3).
 */
@Mixin(Level.class)
public abstract class LevelWeatherMixin {

    @Inject(method = "getRainLevel", at = @At("RETURN"), cancellable = true, require = 0)
    private void jayver$rainOverride(float partialTicks, CallbackInfoReturnable<Float> cir) {
        Level self = (Level) (Object) this;
        if (!self.isClientSide()) {
            return;
        }
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        float override = state.weatherChangerModule().rainOverride();
        if (override >= 0.0f) {
            cir.setReturnValue(override);
        }
    }

    @Inject(method = "getThunderLevel", at = @At("RETURN"), cancellable = true, require = 0)
    private void jayver$thunderOverride(float partialTicks, CallbackInfoReturnable<Float> cir) {
        Level self = (Level) (Object) this;
        if (!self.isClientSide()) {
            return;
        }
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        float override = state.weatherChangerModule().thunderOverride();
        if (override >= 0.0f) {
            cir.setReturnValue(override);
        }
    }
}
