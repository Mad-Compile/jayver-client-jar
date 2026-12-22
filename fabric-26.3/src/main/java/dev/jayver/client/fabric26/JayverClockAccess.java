package dev.jayver.client.fabric26;

import net.minecraft.core.Holder;
import net.minecraft.world.clock.WorldClock;

/**
 * Carries the {@link WorldClock} definition on a 26.3
 * {@code ClientClockManager$ClientClockInstance} — since 26.3 instances do
 * not retain the definition they were created for, so
 * {@code ClientClockManagerMixin} tags each new instance through this
 * interface and {@code ClientClockInstanceMixin} reads it back on
 * {@code totalTicks()}. Mirrors LiquidBounce's
 * {@code ClientClockInstanceAddition} on the real 26.3 jar.
 */
public interface JayverClockAccess {

    /**
     * Called once per instance at creation with the definition the clock was
     * requested for (e.g. {@code WorldClocks.OVERWORLD}).
     */
    void jayver$setClockDefinition(Holder<WorldClock> definition);
}
