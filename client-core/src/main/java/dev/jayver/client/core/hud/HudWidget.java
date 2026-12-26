package dev.jayver.client.core.hud;

/**
 * Position / size model for one HUD widget.
 *
 * <p>Positions are stored as <b>pixel insets from a screen anchor</b>: the
 * widget's anchored edge sits {@code inset} pixels inward from the matching
 * screen edge, so default stacks keep constant pixel gaps at every GUI scale
 * (270px through 540px+ — no squeezing at small heights, no drifting at large
 * ones). Dragging writes the inset back through {@link #setPixelPosition};
 * persistence converts to/from normalized left-edge coordinates at the
 * boundary so existing config files keep loading unchanged.</p>
 *
 * <p>Pixel-space helpers perform the actual placement, {@linkplain #GRID_PX
 * 8px} grid snapping while dragging and bounds clamping whenever the window
 * resizes. Construction values are remembered as defaults so
 * {@link #resetToDefaults()} can restore the layout.</p>
 */
public final class HudWidget {

    /** Alignment grid in pixels. All dragged positions snap to this grid. */
    public static final int GRID_PX = 8;

    public static final double MIN_SCALE = 0.5;
    public static final double MAX_SCALE = 2.0;
    private static final double SCALE_STEP = 0.05;

    private final String id;
    private final String label;
    private final HudAnchor anchor;

    /** Pixels the anchored edge sits inward from the screen edge. */
    private double insetX;
    private double insetY;
    private double scale;
    private boolean visible;
    private final int baseWidthPx;
    private final int baseHeightPx;

    // Defaults captured at construction time.
    private final double defaultInsetX;
    private final double defaultInsetY;
    private final double defaultScale;
    private final boolean defaultVisible;

    /**
     * @param insetX pixel inset from the anchor's horizontal edge (positive =
     *               inward: from the left edge for left anchors, from the
     *               right edge for right anchors, right of centre for center)
     * @param insetY pixel inset from the anchor's vertical edge (positive =
     *               inward: from the top for top anchors, from the bottom for
     *               bottom anchors, below centre for center)
     */
    public HudWidget(String id, String label, HudAnchor anchor, double insetX, double insetY,
                     int baseWidthPx, int baseHeightPx) {
        this(id, label, anchor, insetX, insetY, baseWidthPx, baseHeightPx, true);
    }

    /**
     * @param visible default visibility — fresh installs ship only FPS and
     *                Coordinates on; everything else starts hidden.
     */
    public HudWidget(String id, String label, HudAnchor anchor, double insetX, double insetY,
                     int baseWidthPx, int baseHeightPx, boolean visible) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("widget id must not be blank");
        }
        if (anchor == null) {
            throw new NullPointerException("anchor");
        }
        this.id = id;
        this.label = label == null ? id : label;
        this.anchor = anchor;
        this.insetX = insetX;
        this.insetY = insetY;
        this.scale = 1.0;
        this.visible = visible;
        this.baseWidthPx = Math.max(1, baseWidthPx);
        this.baseHeightPx = Math.max(1, baseHeightPx);

        this.defaultInsetX = insetX;
        this.defaultInsetY = insetY;
        this.defaultScale = this.scale;
        this.defaultVisible = visible;
    }

    public String id() {
        return id;
    }

    public String label() {
        return label;
    }

    public HudAnchor anchor() {
        return anchor;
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
        if (anchor.x() == 0.0) {
            return (int) Math.round(insetX);
        }
        if (anchor.x() == 1.0) {
            return (int) Math.round(screenWidth - insetX - scaledWidth());
        }
        return (int) Math.round(screenWidth * 0.5 + insetX);
    }

    /** Absolute pixel Y of the widget's top-left corner for the given screen height. */
    public int pixelY(int screenHeight) {
        if (anchor.y() == 0.0) {
            return (int) Math.round(insetY);
        }
        if (anchor.y() == 1.0) {
            return (int) Math.round(screenHeight - insetY - scaledHeight());
        }
        return (int) Math.round(screenHeight * 0.5 + insetY);
    }

    /** Writes a pixel-space position back as anchor insets (clamped to the screen). */
    public void setPixelPosition(int x, int y, int screenWidth, int screenHeight) {
        if (screenWidth <= 0 || screenHeight <= 0) {
            return;
        }
        x = Math.max(0, Math.min(screenWidth, x));
        y = Math.max(0, Math.min(screenHeight, y));
        if (anchor.x() == 0.0) {
            this.insetX = x;
        } else if (anchor.x() == 1.0) {
            this.insetX = screenWidth - x - scaledWidth();
        } else {
            this.insetX = x - screenWidth * 0.5;
        }
        if (anchor.y() == 0.0) {
            this.insetY = y;
        } else if (anchor.y() == 1.0) {
            this.insetY = screenHeight - y - scaledHeight();
        } else {
            this.insetY = y - screenHeight * 0.5;
        }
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
     * change), adjusting the anchor insets as needed — x and y are clamped
     * independently of the widget's current width/height.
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
        this.insetX = defaultInsetX;
        this.insetY = defaultInsetY;
        this.scale = defaultScale;
        this.visible = defaultVisible;
    }

    /**
     * Snapshot of the current state for persistence — normalized left-edge
     * coordinates (identical format to previous releases, so existing config
     * files load unchanged).
     */
    public HudWidgetState toState(int screenWidth, int screenHeight) {
        double x = screenWidth > 0 ? pixelX(screenWidth) / (double) screenWidth : 0.0;
        double y = screenHeight > 0 ? pixelY(screenHeight) / (double) screenHeight : 0.0;
        return new HudWidgetState(id, x, y, scale, visible);
    }

    /** Applies a persisted snapshot (id must match); needs the screen size to convert. */
    public void applyState(HudWidgetState state, int screenWidth, int screenHeight) {
        if (state == null || !id.equals(state.id)) {
            return;
        }
        setScale(state.scale);
        if (screenWidth > 0 && screenHeight > 0) {
            setPixelPosition((int) Math.round(state.x * screenWidth),
                    (int) Math.round(state.y * screenHeight), screenWidth, screenHeight);
        }
        this.visible = state.visible;
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    @Override
    public String toString() {
        return "HudWidget[" + id + " inset(" + insetX + "," + insetY + ") x" + scale + "]";
    }
}
