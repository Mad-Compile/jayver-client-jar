package dev.jayver.client.core.hud;

/**
 * Screen anchor used to derive default normalized widget positions.
 *
 * <p>Positions themselves are always stored as normalized coordinates in
 * {@code [0, 1]} — the anchor only decides where a widget starts before the
 * user drags it somewhere else.</p>
 */
public enum HudAnchor {
    TOP_LEFT(0.0, 0.0),
    TOP_RIGHT(1.0, 0.0),
    BOTTOM_LEFT(0.0, 1.0),
    BOTTOM_RIGHT(1.0, 1.0),
    CENTER(0.5, 0.5);

    private final double x;
    private final double y;

    HudAnchor(double x, double y) {
        this.x = x;
        this.y = y;
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }
}
