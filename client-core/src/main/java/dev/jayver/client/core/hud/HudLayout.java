package dev.jayver.client.core.hud;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The full set of HUD widgets plus layout operations: clamping after a window
 * resize, persistence round-trips and a one-shot layout reset.
 */
public final class HudLayout {

    private final Map<String, HudWidget> widgets = new LinkedHashMap<>();
    private final Collection<HudWidget> unmodifiableView = Collections.unmodifiableCollection(widgets.values());
    private int layoutVersion = 1;

    /** Registers a widget; ids must be unique. */
    public void register(HudWidget widget) {
        if (widget == null) {
            throw new NullPointerException("widget");
        }
        if (widgets.putIfAbsent(widget.id(), widget) != null) {
            throw new IllegalStateException("duplicate hud widget id '" + widget.id() + "'");
        }
        layoutVersion++;
    }

    public Optional<HudWidget> get(String id) {
        return Optional.ofNullable(widgets.get(id));
    }

    /** Zero-allocation cached unmodifiable view over all registered widgets. */
    public Collection<HudWidget> all() {
        return unmodifiableView;
    }

    public int size() {
        return widgets.size();
    }

    /** Monotonic version bumped whenever widgets are registered, reset, or reloaded. */
    public int layoutVersion() {
        return layoutVersion;
    }

    /** Marks layout bounds dirty so the renderer re-clamps on the next frame. */
    public void markDirty() {
        layoutVersion++;
    }

    /** Re-clamps every widget — call when the window size or layout changes. */
    public void clampAll(int screenWidth, int screenHeight) {
        for (HudWidget widget : widgets.values()) {
            widget.clampToScreen(screenWidth, screenHeight);
        }
    }

    /** Restores every widget to its construction-time defaults. */
    public void resetToDefaults() {
        for (HudWidget widget : widgets.values()) {
            widget.resetToDefaults();
        }
        layoutVersion++;
    }

    /** Ordered persisted snapshot of the layout (normalized coordinates; needs the screen size). */
    public List<HudWidgetState> toState(int screenWidth, int screenHeight) {
        return widgets.values().stream().map(w -> w.toState(screenWidth, screenHeight)).toList();
    }

    /** Applies a persisted snapshot; unknown ids are ignored, missing ones keep defaults. */
    public void applyState(List<HudWidgetState> state, int screenWidth, int screenHeight) {
        if (state == null) {
            return;
        }
        for (HudWidgetState widgetState : state) {
            if (widgetState == null) {
                continue;
            }
            HudWidget widget = widgets.get(widgetState.id);
            if (widget != null) {
                widget.applyState(widgetState, screenWidth, screenHeight);
            }
        }
        layoutVersion++;
    }
}
