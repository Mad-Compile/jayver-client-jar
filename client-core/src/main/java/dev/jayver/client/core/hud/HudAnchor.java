package dev.jayver.client.core.hud;

/**
 * Screen anchor for a HUD widget's pixel insets.
 *
 * <p>Positions are stored as pixel insets inward from the anchored screen
 * edge (see {@link HudWidget}) — the anchor decides which edge the inset is
 * measured from. Normalized coordinates only appear at the persistence
 * boundary so config files stay resolution-independent.</p>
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
