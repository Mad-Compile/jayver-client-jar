package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.fabric26.freelook.FreelookState;
import net.minecraft.client.Minecraft;

/**
 * Freelook — orbits the camera while V is held without moving the player.
 * Fair-play servers (e.g. hypixel.net) lock this module; the lock is enforced
 * by {@link dev.jayver.client.core.fairplay.FairPlayManager} and surfaces as
 * a quiet monochrome notice instead of an error.
 */
public final class FreelookModule extends ClientModule {

    public FreelookModule() {
        super("freelook", "Freelook", "Orbit the camera while V is held");
        settings().defineDouble("sensitivity", 1.0, 0.20, 3.00);
    }

    public double sensitivity() {
        return settings().getDouble("sensitivity");
    }

    @Override
    protected void onDisable() {
        Minecraft client = Minecraft.getInstance();
        if (client != null) {
            FreelookState.end(client);
        }
    }
}
