package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

/**
 * Client-Side Time Changer — visual-only day-time override.
 *
 * <p>MC 26.x replaced {@code Level#getDayTime} with the world-clock system:
 * every day-cycle visual (sun/moon/star angle, sky light level, fog colours,
 * fireflies) is a timeline sampled against {@code ClientClockManager#getTotalTicks}.
 * The {@code ClientClockManagerMixin} returns this module's preset for the
 * overworld clock instead of the synced value, so the override follows the
 * full vanilla timeline while the server's clock is untouched.</p>
 */
public final class TimeChangerModule extends ClientModule {

    public TimeChangerModule() {
        super("time_changer", "Time Changer",
                "Visual-only day time override: Dawn, Noon, Sunset or Midnight.",
                ModuleCategory.VISUAL);
        settings().defineChoice("mode", "Vanilla",
                "Vanilla", "Dawn", "Noon", "Sunset", "Midnight");
    }

    /**
     * @return the preset day-time in ticks (0..24000), or {@code -1} for
     * Vanilla (no override)
     */
    public long presetTicks() {
        if (!isEnabled()) {
            return -1L;
        }
        return switch (settings().getString("mode")) {
            case "Dawn" -> 0L;
            case "Noon" -> 6000L;
            case "Sunset" -> 12000L;
            case "Midnight" -> 18000L;
            default -> -1L;
        };
    }
}
