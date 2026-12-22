package dev.jayver.client.core.hud;

/**
 * Persisted form of a {@link HudWidget} — plain fields so Gson can round-trip it
 * through {@code jayver-client.json} without any custom adapters.
 */
public final class HudWidgetState {

    public String id = "";
    public double x = 0.0;
    public double y = 0.0;
    public double scale = 1.0;
    public boolean visible = true;

    public HudWidgetState() {
    }

    public HudWidgetState(String id, double x, double y, double scale, boolean visible) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.scale = scale;
        this.visible = visible;
    }
}
