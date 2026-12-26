package dev.jayver.client.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;

/**
 * Fabric entry point for the Jayver client.
 *
 * <p>Boots the platform-neutral {@link JayverClientState}, registers keybinds
 * and lifecycle hooks, and wires server join/disconnect into the fair-play
 * manager. All gameplay-facing behaviour lives in mixins under
 * {@code dev.jayver.client.fabric.mixin}.</p>
 */
public final class JayverClientMod implements ClientModInitializer {

    public static final String MOD_ID = "jayver";

    private static JayverClientState state;

    /** @return the booted client state; {@code null} before initialization. */
    public static JayverClientState state() {
        return state;
    }

    @Override
    public void onInitializeClient() {
        state = JayverClientState.boot();
        JayverKeybinds.register();
        JayverKeybinds.syncFromManager(state.keybinds());

        ClientTickEvents.END_CLIENT_TICK.register(client -> state.tick(client));

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            ServerInfo info = client.getCurrentServerEntry();
            state.onJoinServer(info == null ? null : info.address);
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> state.onDisconnect());

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> state.shutdown());
    }

    /** Convenience for mixins that need the client singleton. */
    public static MinecraftClient client() {
        return MinecraftClient.getInstance();
    }
}
