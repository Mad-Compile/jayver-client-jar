package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;
import net.minecraft.client.Minecraft;

/**
 * Up to 4 customizable chat/command macro shortcuts with built-in spam rate limiting.
 */
public final class QuickChatMacrosModule extends ClientModule {

    private static final long MIN_INTERVAL_MS = 1_000L;
    private long lastDispatchMs;

    public QuickChatMacrosModule() {
        super("quick_chat_macros", "Chat Macros",
                "Four customizable chat or command shortcuts with built-in anti-spam rate limiting.",
                ModuleCategory.QOL);
        settings().defineString("macro1", "/hub");
        settings().defineString("macro2", "/play solo_insane");
        settings().defineString("macro3", "/l");
        settings().defineString("macro4", "glhf");
    }

    public String macro(int index) {
        return switch (index) {
            case 1 -> settings().getString("macro1");
            case 2 -> settings().getString("macro2");
            case 3 -> settings().getString("macro3");
            case 4 -> settings().getString("macro4");
            default -> "";
        };
    }

    public boolean dispatch(Minecraft client, int index) {
        if (!isEnabled() || client == null || client.getConnection() == null) {
            return false;
        }
        long now = System.currentTimeMillis();
        if (now - lastDispatchMs < MIN_INTERVAL_MS) {
            return false;
        }
        String text = macro(index).trim();
        if (text.isEmpty()) {
            return false;
        }
        lastDispatchMs = now;
        if (text.startsWith("/")) {
            client.getConnection().sendCommand(text.substring(1));
        } else {
            client.getConnection().sendChat(text);
        }
        return true;
    }
}
