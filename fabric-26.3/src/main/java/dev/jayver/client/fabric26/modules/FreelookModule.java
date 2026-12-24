package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;
import dev.jayver.client.fabric26.freelook.FreelookState;
import net.minecraft.client.Minecraft;

public final class FreelookModule extends ClientModule {

    private boolean toggleLatched;

    public FreelookModule() {
        super("freelook", "Freelook",
                "Orbit the camera around your player freely in hold or toggle mode.",
                ModuleCategory.MOVEMENT);
        settings().defineDouble("sensitivity", 1.0, 0.20, 3.00);
        settings().defineChoice("mode", "Hold", "Hold", "Toggle");
        settings().defineBoolean("invertY", false);
    }

    public double sensitivity() {
        return settings().getDouble("sensitivity");
    }

    public boolean invertY() {
        return settings().getBoolean("invertY");
    }

    public boolean isToggleMode() {
        return "Toggle".equalsIgnoreCase(settings().getString("mode"));
    }

    public boolean isToggleLatched() {
        return toggleLatched;
    }

    public void flipToggleLatch() {
        toggleLatched = !toggleLatched;
    }

    @Override
    protected void onDisable() {
        toggleLatched = false;
        Minecraft client = Minecraft.getInstance();
        if (client != null) {
            FreelookState.end(client);
        }
    }
}
