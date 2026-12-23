package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClockAccess;
import net.minecraft.client.ClientClockManager;
import net.minecraft.core.Holder;
import net.minecraft.world.clock.WorldClock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Client-Side Time Changer, part 1 — definition tagging (MC 26.3).
 *
 * <p>26.3 removed the old {@code ClientClockManager#getTotalTicks(Holder)}
 * read path (per LiquidBounce: "the overworld clock is read through
 * {@code ClockInstance#totalTicks()} instead of the former
 * {@code ClockManager#getTotalTicks(Holder)}") and clock instances do not
 * know their own {@link WorldClock} definition. Every instance created by
 * {@code getInstance}'s {@code computeIfAbsent} is therefore tagged here with
 * the definition it was created for; {@link ClientClockInstanceMixin} applies
 * the module preset when the instance is read.</p>
 *
 * <p>Hook target and handler copied from LiquidBounce's
 * {@code MixinClientClockManager}, which ships against the real 26.3 jar.
 * {@code require = 0}: if the creation path moves, the game still boots with
 * vanilla time.</p>
 */
@Mixin(ClientClockManager.class)
public abstract class ClientClockManagerMixin {

    @Inject(method = "lambda$getInstance$0", at = @At("RETURN"), require = 0)
    private static void jayver$tagClockInstance(Holder<WorldClock> definition,
                                                CallbackInfoReturnable<ClientClockManager.ClientClockInstance> cir) {
        ClientClockManager.ClientClockInstance instance = cir.getReturnValue();
        if (instance instanceof JayverClockAccess access) {
            access.jayver$setClockDefinition(definition);
        }
    }
}
