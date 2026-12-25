package dev.jayver.client.core.config;

import dev.jayver.client.core.hud.HudWidgetState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigPersistenceTest {

    @TempDir
    Path gameDir;

    private Path configFile() {
        return gameDir.resolve("config").resolve("jayver-client.json");
    }

    private static JayverConfig sampleConfig() {
        JayverConfig config = JayverConfig.defaults();
        config.client.customTitleScreen = false;
        config.client.clock24h = true;
        config.modules.put("fullbright", new JayverConfig.ModuleState(true, Map.of("gamma", 10.0)));
        config.modules.put("zoom", new JayverConfig.ModuleState(false, Map.of("factor", 0.35)));
        config.hud.add(new HudWidgetState("fps", 0.98, 0.02, 1.25, true));
        config.hud.add(new HudWidgetState("clock", 0.02, 0.02, 1.0, false));
        return config;
    }

    @Test
    void roundTripsModulesHudAndClientSettings() throws IOException {
        ConfigStore store = new ConfigStore(gameDir);
        store.save(sampleConfig());

        JayverConfig loaded = store.load();

        assertFalse(loaded.client.customTitleScreen);
        assertTrue(loaded.client.clock24h);
        assertTrue(loaded.client.customSplashScreen); // untouched default survives

        assertEquals(2, loaded.modules.size());
        assertTrue(loaded.modules.get("fullbright").enabled);
        assertEquals(10.0, (Double) loaded.modules.get("fullbright").settings.get("gamma"), 1e-9);
        assertFalse(loaded.modules.get("zoom").enabled);

        assertEquals(2, loaded.hud.size());
        assertEquals("fps", loaded.hud.get(0).id);
        assertEquals(0.98, loaded.hud.get(0).x, 1e-9);
        assertEquals(1.25, loaded.hud.get(0).scale, 1e-9);
        assertFalse(loaded.hud.get(1).visible);
    }

    @Test
    void writesThroughTempFileAndLeavesNoTempBehind() throws IOException {
        ConfigStore store = new ConfigStore(gameDir);
        store.save(sampleConfig());

        assertTrue(Files.exists(configFile()), "config file must exist");
        assertFalse(Files.exists(configFile().resolveSibling("jayver-client.json.tmp")),
                "temp file must be moved away");
        assertTrue(Files.size(configFile()) > 0);
    }

    @Test
    void corruptFileIsBackedUpAndDefaultsRegenerated() throws IOException {
        ConfigStore store = new ConfigStore(gameDir);
        Files.createDirectories(configFile().getParent());
        String garbage = "{ this is not valid json {{{";
        Files.writeString(configFile(), garbage, StandardCharsets.UTF_8);

        JayverConfig loaded = store.load();

        assertNotNull(loaded);
        assertEquals(JayverConfig.CURRENT_VERSION, loaded.version);
        assertTrue(loaded.client.customTitleScreen, "defaults must be regenerated");

        Path corrupt = configFile().resolveSibling("jayver-client.json.corrupt");
        assertTrue(Files.exists(corrupt), "corrupt backup must exist");
        assertEquals(garbage, Files.readString(corrupt, StandardCharsets.UTF_8));

        // The regenerated file is clean: a second load succeeds without a new backup.
        Files.delete(corrupt);
        JayverConfig second = store.load();
        assertEquals(JayverConfig.CURRENT_VERSION, second.version);
        assertFalse(Files.exists(corrupt), "clean file must not be re-flagged");
    }

    @Test
    void missingFileYieldsDefaultsWithoutWriting() {
        ConfigStore store = new ConfigStore(gameDir);

        JayverConfig loaded = store.load();

        assertEquals(JayverConfig.CURRENT_VERSION, loaded.version);
        assertTrue(loaded.client.customTitleScreen);
        assertEquals(JayverConfig.HudStyle.NATIVE, loaded.client.hudStyle);
        assertFalse(loaded.client.showFpsLow);
        assertFalse(loaded.client.showCoordsBiome);
        assertTrue(loaded.client.dynamicFpsLimiter);
        assertFalse(loaded.client.disableTerrainFog);
        assertFalse(loaded.client.reduceRainParticles);
        assertFalse(loaded.client.disableEntityShadows);
        assertTrue(loaded.modules.isEmpty());
        assertFalse(Files.exists(configFile()), "load of a missing file must not create it");
    }

    @Test
    void updateConveniencePersistsMutations() throws IOException {
        ConfigStore store = new ConfigStore(gameDir);

        store.update(config -> config.client.customTitleScreen = false);
        store.update(config -> config.modules.put("freelook",
                new JayverConfig.ModuleState(true, Map.of())));

        JayverConfig loaded = store.load();
        assertFalse(loaded.client.customTitleScreen);
        assertTrue(loaded.modules.get("freelook").enabled);
    }

    @Test
    void successiveSavesOverwriteCompletely() throws IOException {
        ConfigStore store = new ConfigStore(gameDir);

        JayverConfig first = sampleConfig();
        store.save(first);

        JayverConfig second = JayverConfig.defaults();
        second.hud.add(new HudWidgetState("ping", 0.5, 0.05, 1.0, true));
        store.save(second);

        JayverConfig loaded = store.load();
        assertEquals(1, loaded.hud.size());
        assertEquals("ping", loaded.hud.get(0).id);
        assertTrue(loaded.modules.isEmpty());
    }

    @Test
    void wrongJsonShapeIsTreatedAsCorrupt() throws IOException {
        ConfigStore store = new ConfigStore(gameDir);
        Files.createDirectories(configFile().getParent());
        Files.writeString(configFile(), "\"just a string\"", StandardCharsets.UTF_8);

        JayverConfig loaded = store.load();

        assertEquals(JayverConfig.CURRENT_VERSION, loaded.version);
        assertTrue(Files.exists(configFile().resolveSibling("jayver-client.json.corrupt")));
    }

    @Test
    void listRoundTripKeepsHudOrder() throws IOException {
        ConfigStore store = new ConfigStore(gameDir);
        JayverConfig config = JayverConfig.defaults();
        config.hud = List.of(
                new HudWidgetState("fps", 0.1, 0.1, 1.0, true),
                new HudWidgetState("coords", 0.2, 0.2, 1.0, true),
                new HudWidgetState("cps", 0.3, 0.3, 1.0, true));
        store.save(config);

        List<HudWidgetState> loaded = store.load().hud;
        assertEquals(List.of("fps", "coords", "cps"), loaded.stream().map(s -> s.id).toList());
    }

    @Test
    void migratesLegacyV1ConfigToMinimalNativeV2Defaults() throws IOException {
        ConfigStore store = new ConfigStore(gameDir);
        Files.createDirectories(configFile().getParent());
        String legacy = "{\"version\": 1, \"client\": {\"customTitleScreen\": false, \"showFpsLow\": true},"
                + " \"modules\": {}, \"hud\": [{\"id\": \"keystrokes\", \"x\": 0.5, \"y\": 0.5, \"scale\": 1.0, \"visible\": true}]}";
        Files.writeString(configFile(), legacy, StandardCharsets.UTF_8);

        JayverConfig migrated = store.load();

        assertEquals(JayverConfig.CURRENT_VERSION, migrated.version);
        assertEquals(JayverConfig.HudStyle.NATIVE, migrated.client.hudStyle);
        assertFalse(migrated.client.showFpsLow);
        assertFalse(migrated.client.showCoordsBiome);
        assertTrue(migrated.hud.isEmpty(), "legacy v1 HUD slots reset so minimal v2 defaults apply");
        assertFalse(migrated.client.customTitleScreen, "unrelated user preference preserved");
    }

    @Test
    void roundTripsPerformanceAndHudStyleSettings() throws IOException {
        ConfigStore store = new ConfigStore(gameDir);
        JayverConfig config = JayverConfig.defaults();
        config.client.hudStyle = JayverConfig.HudStyle.PILL;
        config.client.showCoordsBiome = true;
        config.client.dynamicFpsLimiter = false;
        config.client.disableTerrainFog = true;
        config.client.reduceRainParticles = true;
        config.client.disableEntityShadows = true;
        store.save(config);

        JayverConfig loaded = store.load();
        assertEquals(JayverConfig.HudStyle.PILL, loaded.client.hudStyle);
        assertTrue(loaded.client.showCoordsBiome);
        assertFalse(loaded.client.dynamicFpsLimiter);
        assertTrue(loaded.client.disableTerrainFog);
        assertTrue(loaded.client.reduceRainParticles);
        assertTrue(loaded.client.disableEntityShadows);
    }

    @Test
    void migratesV2ConfigToV3PreservingHudAndSeedingKeybinds() throws IOException {
        ConfigStore store = new ConfigStore(gameDir);
        Files.createDirectories(configFile().getParent());
        String v2 = "{\"version\": 2, \"client\": {\"customTitleScreen\": true, \"hudStyle\": \"PILL\"},"
                + " \"modules\": {}, \"hud\": [{\"id\": \"fps\", \"x\": 0.01, \"y\": 0.02, \"scale\": 1.0, \"visible\": true}]}";
        Files.writeString(configFile(), v2, StandardCharsets.UTF_8);

        JayverConfig migrated = store.load();

        assertEquals(JayverConfig.CURRENT_VERSION, migrated.version);
        assertEquals(JayverConfig.HudStyle.PILL, migrated.client.hudStyle, "v2 HUD style preserved");
        assertEquals(1, migrated.hud.size(), "v2 HUD layout preserved");
        assertTrue(migrated.client.bindFeedback, "bindFeedback defaults to true");
        assertTrue(migrated.keybinds.containsKey("global.menu"), "default menu keybind seeded");
        assertTrue(migrated.keybinds.containsKey("global.snaplook"), "default snaplook keybind seeded");
    }

    @Test
    void roundTripsKeybindEntries() throws IOException {
        ConfigStore store = new ConfigStore(gameDir);
        JayverConfig config = JayverConfig.defaults();
        config.keybinds.put("global.freelook", new JayverConfig.KeybindState("mouse:3", "TOGGLE"));
        store.save(config);

        JayverConfig loaded = store.load();
        assertEquals("mouse:3", loaded.keybinds.get("global.freelook").bind);
        assertEquals("TOGGLE", loaded.keybinds.get("global.freelook").mode);
    }

    @Test
    void newerSchemaFileLoadsAsDefaultsWithoutBeingTouched() throws IOException {
        ConfigStore store = new ConfigStore(gameDir);
        Files.createDirectories(configFile().getParent());
        String newer = "{\"version\": 99, \"client\": {\"customTitleScreen\": false},"
                + " \"modules\": {}, \"hud\": []}";
        Files.writeString(configFile(), newer, StandardCharsets.UTF_8);

        JayverConfig loaded = store.load();

        assertEquals(JayverConfig.CURRENT_VERSION, loaded.version, "this build reports its own schema");
        assertTrue(loaded.client.customTitleScreen, "unknown newer schema → in-memory defaults");
        assertEquals(newer, Files.readString(configFile(), StandardCharsets.UTF_8),
                "the newer file must not be renamed or rewritten");
        assertFalse(Files.exists(configFile().resolveSibling("jayver-client.json.corrupt")),
                "a newer schema is not corruption");
    }

    @Test
    void saveNeverOverwritesANewerSchemaFile() throws IOException {
        ConfigStore store = new ConfigStore(gameDir);
        Files.createDirectories(configFile().getParent());
        String newer = "{\"version\": 99, \"client\": {}, \"modules\": {}, \"hud\": []}";
        Files.writeString(configFile(), newer, StandardCharsets.UTF_8);

        store.save(sampleConfig());

        assertEquals(newer, Files.readString(configFile(), StandardCharsets.UTF_8),
                "an older build must not clobber a newer schema");
        assertFalse(Files.exists(configFile().resolveSibling("jayver-client.json.tmp")),
                "no temp file may be left behind by a skipped save");
    }

    @Test
    void roundTripsWaypointsAndMigratesLegacyConfigWithoutWaypoints() throws IOException {
        ConfigStore store = new ConfigStore(gameDir);
        Files.createDirectories(configFile().getParent());
        String legacy = "{\"version\": 3, \"client\": {}, \"modules\": {}, \"hud\": []}";
        Files.writeString(configFile(), legacy, StandardCharsets.UTF_8);

        JayverConfig migrated = store.load();
        assertNotNull(migrated.waypoints, "legacy config without waypoints must initialize list");
        assertTrue(migrated.waypoints.isEmpty());

        migrated.waypoints.add(new JayverConfig.WaypointEntry(
                "Base", "hypixel.net", "minecraft:overworld", 12, 64, -30, 0xFF34D399, true, false));
        store.save(migrated);

        JayverConfig reloaded = store.load();
        assertEquals(1, reloaded.waypoints.size());
        assertEquals("Base", reloaded.waypoints.get(0).name);
        assertEquals("hypixel.net", reloaded.waypoints.get(0).server);
        assertEquals(12, reloaded.waypoints.get(0).x);
        assertEquals(64, reloaded.waypoints.get(0).y);
        assertEquals(-30, reloaded.waypoints.get(0).z);
        assertEquals(0xFF34D399, reloaded.waypoints.get(0).color);
        assertTrue(reloaded.waypoints.get(0).visible);
        assertFalse(reloaded.waypoints.get(0).death);
    }

    @Test
    void performanceCategoryExistsWithExpectedLabel() {
        assertEquals("Performance", dev.jayver.client.core.modules.ModuleCategory.PERFORMANCE.label());
    }
}
