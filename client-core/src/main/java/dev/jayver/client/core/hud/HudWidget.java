package dev.jayver.client.core.hud;

/**
 * Position / size model for one HUD widget.
 *
 * <p>Positions are normalized screen fractions ({@code 0.0–1.0}) so widgets keep
 * their relative placement across resolution changes. Pixel-space helpers perform
 * the actual placement, {@linkplain #GRID_PX 8px} grid snapping while dragging and
 * bounds clamping whenever the window resizes. Construction values are remembered
 * as defaults so {@link #resetToDefaults()} can restore the layout.</p>
 */
public final class HudWidget {

    /** Alignment grid in pixels. All dragged positions snap to this grid. */
    public static final int GRID_PX = 8;

    public static final double MIN_SCALE = 0.5;
    public static final double MAX_SCALE = 2.0;
    private static final double SCALE_STEP = 0.05;

    private final String id;
    private final String label;

    private double normalizedX;
    private double normalizedY;
    private double scale;
    private boolean visible;
    private final int baseWidthPx;
    private final int baseHeightPx;

    // Defaults captured at construction time.
    private final double defaultX;
    private final double defaultY;
    private final double defaultScale;
    private final boolean defaultVisible;

    public HudWidget(String id, String label, HudAnchor anchor, double offsetX, double offsetY,
                     int baseWidthPx, int baseHeightPx) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("widget id must not be blank");
        }
        this.id = id;
        this.label = label == null ? id : label;
        this.normalizedX = clamp01(anchor.x() + offsetX);
        this.normalizedY = clamp01(anchor.y() + offsetY);
        this.scale = 1.0;
        this.visible = true;
        this.baseWidthPx = Math.max(1, baseWidthPx);
        this.baseHeightPx = Math.max(1, baseHeightPx);

        this.defaultX = this.normalizedX;
        this.defaultY = this.normalizedY;
        this.defaultScale = this.scale;
        this.defaultVisible = this.visible;
    }

    public String id() {
        return id;
    }

    public String label() {
        return label;
    }

    public double normalizedX() {
        return normalizedX;
    }

    public double normalizedY() {
        return normalizedY;
    }

    public double scale() {
        return scale;
    }

    public boolean isVisible() {
        return visible;
    }

    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    public int baseWidthPx() {
        return baseWidthPx;
    }

    public int baseHeightPx() {
        return baseHeightPx;
    }

    public double scaledWidth() {
        return baseWidthPx * scale;
    }

    public double scaledHeight() {
        return baseHeightPx * scale;
    }

    /** Absolute pixel X of the widget's top-left corner for the given screen width. */
    public int pixelX(int screenWidth) {
        return (int) Math.round(normalizedX * screenWidth);
    }

    /** Absolute pixel Y of the widget's top-left corner for the given screen height. */
    public int pixelY(int screenHeight) {
        return (int) Math.round(normalizedY * screenHeight);
    }

    /** Writes a pixel-space position back as normalized coordinates. */
    public void setPixelPosition(int x, int y, int screenWidth, int screenHeight) {
        if (screenWidth <= 0 || screenHeight <= 0) {
            return;
        }
        this.normalizedX = clamp01((double) x / screenWidth);
        this.normalizedY = clamp01((double) y / screenHeight);
    }

    public void setNormalizedPosition(double x, double y) {
        this.normalizedX = clamp01(x);
        this.normalizedY = clamp01(y);
    }

    /**
     * Snaps a pixel coordinate onto the {@link #GRID_PX} grid.
     * Halves round away from zero relative to the grid (4px → 8px, 3px → 0px).
     */
    public static int snapToGrid(int value) {
        return Math.round(value / (float) GRID_PX) * GRID_PX;
    }

    /** Drags the widget by a pixel delta, snapping the result to the 8px grid. */
    public void dragBy(double deltaX, double deltaY, int screenWidth, int screenHeight) {
        int newX = snapToGrid(pixelX(screenWidth) + (int) Math.round(deltaX));
        int newY = snapToGrid(pixelY(screenHeight) + (int) Math.round(deltaY));
        setPixelPosition(newX, newY, screenWidth, screenHeight);
    }

    /**
     * Keeps the widget fully inside the screen after a resize (or any position
     * change), adjusting the normalized coordinates as needed.
     */
    public void clampToScreen(int screenWidth, int screenHeight) {
        if (screenWidth <= 0 || screenHeight <= 0) {
            return;
        }
        int maxX = Math.max(0, screenWidth - (int) Math.ceil(scaledWidth()));
        int maxY = Math.max(0, screenHeight - (int) Math.ceil(scaledHeight()));
        int x = Math.max(0, Math.min(pixelX(screenWidth), maxX));
        int y = Math.max(0, Math.min(pixelY(screenHeight), maxY));
        setPixelPosition(x, y, screenWidth, screenHeight);
    }

    /** Applies a scroll-wheel delta to the scale, clamped to {@code [0.5, 2.0]}. */
    public void adjustScale(double wheelDelta) {
        if (wheelDelta == 0.0) {
            return;
        }
        double next = this.scale + Math.signum(wheelDelta) * SCALE_STEP;
        this.scale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, round2(next)));
    }

    public void setScale(double scale) {
        this.scale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, round2(scale)));
    }

    /** Restores the position, scale and visibility captured at construction. */
    public void resetToDefaults() {
        this.normalizedX = defaultX;
        this.normalizedY = defaultY;
        this.scale = defaultScale;
        this.visible = defaultVisible;
    }

    /** Snapshot of the current state for persistence. */
    public HudWidgetState toState() {
        return new HudWidgetState(id, normalizedX, normalizedY, scale, visible);
    }

    /** Applies a persisted state (id must match). */
    public void applyState(HudWidgetState state) {
        if (state == null || !id.equals(state.id)) {
            return;
        }
        setNormalizedPosition(state.x, state.y);
        setScale(state.scale);
        this.visible = state.visible;
    }

    private static double clamp01(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    @Override
    public String toString() {
        return "HudWidget[" + id + " @ " + (normalizedX * 100) + "%," + (normalizedY * 100) + "% x" + scale + "]";
    }
}
