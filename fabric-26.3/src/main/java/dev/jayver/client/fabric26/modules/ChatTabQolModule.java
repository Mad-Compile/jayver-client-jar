package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public final class ChatTabQolModule extends ClientModule {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private String lastPlainText = "";
    private int repeatCount = 1;

    public ChatTabQolModule() {
        super("chat_tab_qol", "Chat & Tab QoL",
                "Numeric ping in Tab list, optional chat timestamps and duplicate message stacking.",
                ModuleCategory.QOL);
        settings().defineBoolean("tabNumericPing", true);
        settings().defineBoolean("chatTimestamps", false);
        settings().defineBoolean("stackDuplicates", true);
    }

    public boolean tabNumericPing() {
        return isEnabled() && settings().getBoolean("tabNumericPing");
    }

    public boolean chatTimestamps() {
        return isEnabled() && settings().getBoolean("chatTimestamps");
    }

    public boolean stackDuplicates() {
        return isEnabled() && settings().getBoolean("stackDuplicates");
    }

    public String timestampPrefix() {
        return "[" + LocalTime.now().format(TIME_FMT) + "] ";
    }

    /** Tracks consecutive identical message text and returns the repeat count (1 if new). */
    public int recordMessage(String plainText) {
        if (plainText != null && !plainText.isEmpty() && plainText.equals(lastPlainText)) {
            repeatCount++;
        } else {
            lastPlainText = plainText == null ? "" : plainText;
            repeatCount = 1;
        }
        return repeatCount;
    }

    public void resetRepeats() {
        lastPlainText = "";
        repeatCount = 1;
    }
}
