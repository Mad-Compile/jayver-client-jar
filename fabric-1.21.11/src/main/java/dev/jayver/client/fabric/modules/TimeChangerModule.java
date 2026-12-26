package dev.jayver.client.fabric.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;
import net.minecraft.client.MinecraftClient;

/**
 * Client-Side Time Changer — visual-only day-time override.
 *
 * <p>Each tick (after any server time packet) the client world's day time is
 * pinned to the chosen preset with {@code shouldTickTimeOfDay=false}, so the
 * sky, sun and darkness follow the preset while the server clock is untouched.
 * Switching the mode back to Vanilla (or disabling the module) resumes normal
 * local time ticking.</p>
 */
public final class TimeChangerModule extends ClientModule {

    /** Tracks whether this module currently holds the client world clock. */
    private boolean applied;

    public TimeChangerModule() {
        super("time_changer", "Time Changer",
                "Visual-only day time override: Dawn, Noon, Sunset or Midnight.",
                ModuleCategory.VISUAL);
        settings().defineChoice("mode", "Vanilla",
                "Vanilla", "Dawn", "Noon", "Sunset", "Midnight");
    }

    /** Called once per client tick from {@code JayverClientState#tick}. */
    public void tick(MinecraftClient client) {
        if (client == null || client.world == null) {
            return;
        }
        long preset = presetTicks();
        if (preset < 0L) {
            if (applied) {
                applied = false;
                client.world.setTime(client.world.getTime(), client.world.getTimeOfDay(), true);
            }
            return;
        }
        // Pin the visual day time; game time keeps ticking normally.
        client.world.setTime(client.world.getTime(), preset, false);
        applied = true;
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

    @Override
    protected void onDisable() {
        if (applied) {
            applied = false;
            MinecraftClient client = MinecraftClient.getInstance();
            if (client != null && client.world != null) {
                client.world.setTime(client.world.getTime(), client.world.getTimeOfDay(), true);
            }
        }
    }
}
