package dev.jayver.client.core.config;

import dev.jayver.client.core.hud.HudWidgetState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Root model persisted to {@code <gameDir>/config/jayver-client.json}.
 *
 * <p>All fields are public so Gson can read and write them without adapters;
 * unknown JSON properties are ignored for forward compatibility and missing
 * properties fall back to the defaults declared here.</p>
 */
public final class JayverConfig {

    /** Schema version — bumped when the on-disk shape changes incompatibly. */
    public static final int CURRENT_VERSION = 1;

    /**
     * Schema version of the persisted document. Files declaring a version
     * higher than {@link #CURRENT_VERSION} were written by a newer Jayver
     * build and are never loaded or overwritten (schema downgrade guard).
     */
    public int version = CURRENT_VERSION;

    public ClientSettings client = new ClientSettings();

    /** moduleId → persisted module state. */
    public Map<String, ModuleState> modules = new LinkedHashMap<>();

    /** Persisted HUD layout, applied over the registered widget defaults. */
    public List<HudWidgetState> hud = new ArrayList<>();

    /** Client-wide (non-module) settings. */
    public static final class ClientSettings {
        /** Use the Jayver title screen instead of vanilla. */
        public boolean customTitleScreen = true;
        /** Apply Minecraft's native soft blur over the title screen background. */
        public boolean titleBackgroundBlur = true;
        /** Use the Jayver loading splash instead of vanilla. */
        public boolean customSplashScreen = true;
        /** Render the 1% low readout next to the FPS widget. */
        public boolean showFpsLow = true;
        /** 24-hour clock instead of 12-hour. */
        public boolean clock24h = false;
    }

    /** Per-module persisted state. */
    public static final class ModuleState {
        public boolean enabled = false;
        public Map<String, Object> settings = new LinkedHashMap<>();

        public ModuleState() {
        }

        public ModuleState(boolean enabled, Map<String, Object> settings) {
            this.enabled = enabled;
            if (settings != null) {
                this.settings = new LinkedHashMap<>(settings);
            }
        }
    }

    /** Factory for a config filled with code defaults. */
    public static JayverConfig defaults() {
        return new JayverConfig();
    }
}
