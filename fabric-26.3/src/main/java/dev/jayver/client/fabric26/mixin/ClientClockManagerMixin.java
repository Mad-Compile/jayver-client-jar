package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.ClientClockManager;
import net.minecraft.core.Holder;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Client-Side Time Changer (MC 26.3). Every day-cycle visual — sun/moon/star
 * angle, sky light level, fog colours, fireflies — is a timeline sampled
 * against {@code ClientClockManager#getTotalTicks}, so returning the module's
 * preset for the overworld clock re-times the whole sky while the server's
 * clock (and every gameplay system) stays untouched.
 *
 * <p>{@code require = 0}: if the clock internals move the game still boots
 * with vanilla time.</p>
 */
@Mixin(ClientClockManager.class)
public abstract class ClientClockManagerMixin {

    @Inject(method = "getTotalTicks", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$timeOverride(Holder<WorldClock> definition, CallbackInfoReturnable<Long> cir) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        long preset = state.timeChangerModule().presetTicks();
        if (preset >= 0L && definition.is(WorldClocks.OVERWORLD)) {
            cir.setReturnValue(preset);
        }
    }
}
