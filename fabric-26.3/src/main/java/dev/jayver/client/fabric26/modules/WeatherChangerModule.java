package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

public final class WeatherChangerModule extends ClientModule {

    public WeatherChangerModule() {
        super("weather_changer", "Weather Changer",
                "Client-side visual weather override: Vanilla, Clear, Rain or Thunder.",
                ModuleCategory.VISUAL);
        settings().defineChoice("mode", "Vanilla", "Vanilla", "Clear", "Rain", "Thunder");
    }

    public float rainOverride() {
        if (!isEnabled()) {
            return -1.0f;
        }
        return switch (settings().getString("mode")) {
            case "Clear" -> 0.0f;
            case "Rain", "Thunder" -> 1.0f;
            default -> -1.0f;
        };
    }

    public float thunderOverride() {
        if (!isEnabled()) {
            return -1.0f;
        }
        return switch (settings().getString("mode")) {
            case "Clear", "Rain" -> 0.0f;
            case "Thunder" -> 1.0f;
            default -> -1.0f;
        };
    }
}
