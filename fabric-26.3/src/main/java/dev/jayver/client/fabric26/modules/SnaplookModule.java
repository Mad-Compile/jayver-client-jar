package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;
import dev.jayver.client.fabric26.freelook.FreelookState;
import net.minecraft.client.Minecraft;

public final class SnaplookModule extends ClientModule {

    public SnaplookModule() {
        super("snaplook", "Snaplook",
                "Hold your Snaplook keybind to look 180 degrees behind you without turning.",
                ModuleCategory.MOVEMENT);
    }

    @Override
    protected void onDisable() {
        Minecraft client = Minecraft.getInstance();
        if (client != null) {
            FreelookState.endSnaplook(client);
        }
    }
}
