package dev.jayver.client.fabric26;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

/**
 * Fabric entry point for the Jayver client on Minecraft 26.3.
 *
 * <p>Boots the platform-neutral {@link JayverClientState}, registers keybinds
 * and lifecycle hooks, and wires server join/disconnect into the fair-play
 * manager. All gameplay-facing behaviour lives in mixins under
 * {@code dev.jayver.client.fabric26.mixin}.</p>
 */
public final class JayverClient26Mod implements ClientModInitializer {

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
            ServerData info = client.getCurrentServer();
            state.onJoinServer(info == null ? null : info.ip);
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> state.onDisconnect());

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> state.shutdown());
    }

    /** Convenience for mixins that need the client singleton. */
    public static Minecraft client() {
        return Minecraft.getInstance();
    }
}
