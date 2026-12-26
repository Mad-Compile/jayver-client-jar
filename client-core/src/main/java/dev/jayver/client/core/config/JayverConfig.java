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
    public static final int CURRENT_VERSION = 3;

    /** In-game HUD rendering style. */
    public enum HudStyle {
        /** Crisp vanilla default font + drop shadow, no background box. */
        NATIVE,
        /** Architectural smoked-glass 9-slice pills with Inter font. */
        PILL
    }

    /**
     * Schema version of the persisted document. Files declaring a version
     * higher than {@link #CURRENT_VERSION} were written by a newer Jayver
     * build and are never loaded or overwritten (schema downgrade guard).
     */
    public int version = CURRENT_VERSION;

    public ClientSettings client = new ClientSettings();

    /** moduleId → persisted module state. */
    public Map<String, ModuleState> modules = new LinkedHashMap<>();

    /** bindId → persisted keybind ({@code key:<glfw>}, {@code mouse:<btn>}, or {@code none}) + mode. */
    public Map<String, KeybindState> keybinds = new LinkedHashMap<>();

    /** Persisted HUD layout, applied over the registered widget defaults. */
    public List<HudWidgetState> hud = new ArrayList<>();

    /** Persisted per-server / per-dimension world waypoints. */
    public List<WaypointEntry> waypoints = new ArrayList<>();

    /** Client-wide (non-module) settings. */
    public static final class ClientSettings {
        /** Use the Jayver title screen instead of vanilla. */
        public boolean customTitleScreen = true;
        /** Apply Minecraft's native soft blur over the title screen background. */
        public boolean titleBackgroundBlur = true;
        /** Background mode: "Random", "Animated", or a specific static background key. */
        public String backgroundMode = "Random";
        /** Last randomly selected background key so consecutive launches avoid repeats. */
        public String lastRandomBackground = "";
        /** Use the Jayver loading splash instead of vanilla. */
        public boolean customSplashScreen = true;
        /** In-game HUD style: NATIVE (vanilla text, no box) or PILL (glass). */
        public HudStyle hudStyle = HudStyle.NATIVE;
        /** Opacity (0.15..0.95) for unified rounded smoked-glass HUD surfaces in PILL mode. */
        public float hudGlassOpacity = 0.68f;
        /** Render the 1% low readout next to the FPS widget. */
        public boolean showFpsLow = false;
        /** Render the biome name next to the Coordinates widget. */
        public boolean showCoordsBiome = false;
        /** 24-hour clock instead of 12-hour. */
        public boolean clock24h = false;
        /** Show subtle action-bar feedback when toggling a module via keybind. */
        public boolean bindFeedback = true;
        /** Show embedded CPS counts inside Keystrokes LMB/RMB keys. */
        public boolean keystrokesShowCps = true;
        /** Show numeric durability values under Armor HUD icons. */
        public boolean armorNumericDurability = true;
        /** PvP item counter toggles. */
        public boolean pvpItemsTotems = true;
        public boolean pvpItemsGapples = true;
        public boolean pvpItemsPearls = true;
        public boolean pvpItemsArrows = true;
        public boolean pvpItemsCrystals = true;

        // Safe, Sodium-compatible performance toggles.
        /** Cap FPS when unfocused (15), minimized (1), or in menus (60). Auto-yields to Dynamic FPS. */
        public boolean dynamicFpsLimiter = true;
        /** Remove distance / Nether haze while preserving Blindness and Darkness effects. */
        public boolean disableTerrainFog = false;
        /** Skip heavy rain splash particles during storms. */
        public boolean reduceRainParticles = false;
        /** Skip ground shadow decals under entities in crowded areas. */
        public boolean disableEntityShadows = false;
    }

    /** Persisted keybind entry. */
    public static final class KeybindState {
        public String bind = "none";
        public String mode = "TOGGLE";

        public KeybindState() {
        }

        public KeybindState(String bind, String mode) {
            this.bind = bind == null ? "none" : bind;
            this.mode = mode == null ? "TOGGLE" : mode;
        }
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

    /** Persisted per-server / per-dimension waypoint entry. */
    public static final class WaypointEntry {
        public String name = "Waypoint";
        public String server = "local";
        public String dimension = "minecraft:overworld";
        public int x;
        public int y;
        public int z;
        public int color = 0xFF34D399;
        public boolean visible = true;
        public boolean death;

        public WaypointEntry() {
        }

        public WaypointEntry(String name, String server, String dimension,
                             int x, int y, int z, int color, boolean visible, boolean death) {
            this.name = name == null || name.isBlank() ? "Waypoint" : name;
            this.server = server == null || server.isBlank() ? "local" : server;
            this.dimension = dimension == null || dimension.isBlank() ? "minecraft:overworld" : dimension;
            this.x = x;
            this.y = y;
            this.z = z;
            this.color = color;
            this.visible = visible;
            this.death = death;
        }
    }

    /** Factory for a config filled with code defaults. */
    public static JayverConfig defaults() {
        return new JayverConfig();
    }
}
