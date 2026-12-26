package dev.jayver.client.fabric.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;
import dev.jayver.client.fabric.freelook.FreelookState;
import net.minecraft.client.MinecraftClient;

public final class SnaplookModule extends ClientModule {

    public SnaplookModule() {
        super("snaplook", "Snaplook",
                "Hold your Snaplook keybind to look 180 degrees behind you without turning.",
                ModuleCategory.MOVEMENT);
    }

    @Override
    protected void onDisable() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null) {
            FreelookState.endSnaplook(client);
        }
    }
}
