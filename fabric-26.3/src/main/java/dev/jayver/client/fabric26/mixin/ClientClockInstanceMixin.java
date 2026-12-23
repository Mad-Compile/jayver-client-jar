package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClockAccess;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.core.Holder;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Client-Side Time Changer, part 2 — read hook (MC 26.3).
 *
 * <p>Since 26.3 the overworld clock is read through
 * {@code ClockInstance#totalTicks()} instead of the former
 * {@code ClockManager#getTotalTicks(Holder)} (verified against real 26.3 —
 * LiquidBounce injects this exact method on this exact target). Returning the
 * module's preset for the overworld clock re-times every day-cycle visual —
 * sun/moon/star angle, sky light level, fog colours — while the server's
 * clock and every gameplay system stay untouched. The definition comes from
 * {@link ClientClockManagerMixin}, which tags instances at creation.</p>
 *
 * <p>Target class name copied verbatim from LiquidBounce
 * ({@code net.minecraft.client.ClientClockManager$ClientClockInstance}).
 * {@code require = 0}: if the clock internals move the game still boots with
 * vanilla time.</p>
 */
@Mixin(targets = "net.minecraft.client.ClientClockManager$ClientClockInstance")
public abstract class ClientClockInstanceMixin implements JayverClockAccess {

    @Unique
    private Holder<WorldClock> jayver$definition;

    @Override
    public void jayver$setClockDefinition(Holder<WorldClock> definition) {
        this.jayver$definition = definition;
    }

    @Inject(method = "totalTicks", at = @At("RETURN"), cancellable = true, require = 0)
    private void jayver$timeOverride(CallbackInfoReturnable<Long> cir) {
        if (this.jayver$definition == null || !this.jayver$definition.is(WorldClocks.OVERWORLD)) {
            return;
        }
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        long preset = state.timeChangerModule().presetTicks();
        if (preset >= 0L) {
            cir.setReturnValue(preset);
        }
    }
}
