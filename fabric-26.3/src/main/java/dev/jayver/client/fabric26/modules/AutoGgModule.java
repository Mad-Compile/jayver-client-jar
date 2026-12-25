package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;
import net.minecraft.client.Minecraft;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Detects end-of-match chat messages on popular PvP servers and sends a delayed,
 * cooldown-guarded message (default {@code "gg"}).
 */
public final class AutoGgModule extends ClientModule {

    private static final long COOLDOWN_MS = 8_000L;

    private static final Pattern[] TRIGGERS = {
            Pattern.compile("(?i)\\b(1st|2nd|3rd)\\s+(killer|place)\\b"),
            Pattern.compile("(?i)\\bwinner\\s*[:-]\\s*\\S+"),
            Pattern.compile("(?i)\\byou\\s+(won|lost)\\s+the\\s+(game|match|duel|round)\\b"),
            Pattern.compile("(?i)\\b(victory|defeat|game over|match finished|duel ended)\\b"),
            Pattern.compile("(?i)\\btop\\s+kills\\b"),
            Pattern.compile("(?i)\\b(bedwars|skywars|uhc|bridge|boxpvp).*\\bended\\b"),
            Pattern.compile("(?i)\\bgg\\s*!\\s*play again\\b")
    };

    private long pendingSendAtMs;
    private long lastSentAtMs;

    public AutoGgModule() {
        super("auto_gg", "Auto GG",
                "Detects match-end chat triggers on PvP servers and sends a delayed message with anti-spam cooldown.",
                ModuleCategory.QOL);
        settings().defineString("message", "gg");
        settings().defineDouble("delaySec", 1.0, 0.5, 3.0);
    }

    public void onChatMessage(String plainText) {
        if (!isEnabled() || plainText == null || plainText.isBlank()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (pendingSendAtMs > 0L || (now - lastSentAtMs) < COOLDOWN_MS) {
            return;
        }
        String trimmed = plainText.trim();
        if (trimmed.length() > 160) {
            return;
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("<") && lower.contains(">")) {
            // Avoid triggering on player chat messages.
            return;
        }
        for (Pattern pattern : TRIGGERS) {
            if (pattern.matcher(trimmed).find()) {
                long delayMs = Math.round(settings().getDouble("delaySec") * 1000.0);
                pendingSendAtMs = now + Math.max(500L, Math.min(3000L, delayMs));
                return;
            }
        }
    }

    public void tick(Minecraft client) {
        if (pendingSendAtMs <= 0L) {
            return;
        }
        if (!isEnabled() || client == null || client.player == null || client.getConnection() == null) {
            pendingSendAtMs = 0L;
            return;
        }
        long now = System.currentTimeMillis();
        if (now < pendingSendAtMs) {
            return;
        }
        pendingSendAtMs = 0L;
        lastSentAtMs = now;
        String msg = settings().getString("message").trim();
        if (msg.isEmpty()) {
            return;
        }
        if (msg.startsWith("/")) {
            client.getConnection().sendCommand(msg.substring(1));
        } else {
            client.getConnection().sendChat(msg);
        }
    }

    public void reset() {
        pendingSendAtMs = 0L;
    }
}
