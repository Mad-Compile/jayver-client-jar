package dev.jayver.client.core.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/**
 * Atomic JSON persistence for {@link JayverConfig}.
 *
 * <p>Writes go to {@code jayver-client.json.tmp}, are flushed to disk and then
 * atomically moved over the real file. A corrupted file is never fatal: it is
 * renamed to {@code jayver-client.json.corrupt} and clean defaults are
 * regenerated in its place.</p>
 */
public final class ConfigStore {

    static final String FILE_NAME = "jayver-client.json";
    static final String TMP_SUFFIX = ".tmp";
    static final String CORRUPT_SUFFIX = ".corrupt";

    private static final System.Logger LOG = System.getLogger("jayver.config");

    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final Path file;

    /** @param gameDir the Minecraft instance directory ({@code <gameDir>/config/...}) */
    public ConfigStore(Path gameDir) {
        if (gameDir == null) {
            throw new NullPointerException("gameDir");
        }
        this.file = gameDir.resolve("config").resolve(FILE_NAME);
    }

    public Path file() {
        return file;
    }

    /**
     * Loads the config, falling back to defaults.
     *
     * <p>Missing file → defaults (nothing written). Corrupt file → backed up to
     * {@code .corrupt}, clean defaults written in its place, defaults returned.</p>
     */
    public JayverConfig load() {
        if (!Files.exists(file)) {
            return JayverConfig.defaults();
        }
        String json;
        try {
            json = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            LOG.log(System.Logger.Level.WARNING, "Could not read " + file + " — using defaults", ex);
            return JayverConfig.defaults();
        }
        if (json == null || json.isBlank()) {
            return recoverCorrupt("empty file");
        }
        try {
            JayverConfig config = gson.fromJson(json, JayverConfig.class);
            if (config == null) {
                return recoverCorrupt("null document");
            }
            // Schema downgrade guard: a file from a newer build is left
            // completely untouched (no .corrupt rename, no rewrite) and this
            // build runs on in-memory defaults instead.
            if (config.version > JayverConfig.CURRENT_VERSION) {
                LOG.log(System.Logger.Level.WARNING,
                        "jayver-client.json has schema v" + config.version + " but this build understands v"
                                + JayverConfig.CURRENT_VERSION + " — keeping the file untouched and using defaults");
                return JayverConfig.defaults();
            }
            if (config.client == null) {
                config.client = new JayverConfig.ClientSettings();
            }
            if (config.client.hudStyle == null) {
                config.client.hudStyle = JayverConfig.HudStyle.NATIVE;
            }
            if (config.modules == null) {
                config.modules = new java.util.LinkedHashMap<>();
            }
            if (config.keybinds == null) {
                config.keybinds = new java.util.LinkedHashMap<>();
            }
            if (config.hud == null) {
                config.hud = new java.util.ArrayList<>();
            }
            if (config.waypoints == null) {
                config.waypoints = new java.util.ArrayList<>();
            }
            if (config.version < JayverConfig.CURRENT_VERSION) {
                if (config.version < 2) {
                    // Migrate legacy v1 layouts to the minimal v2+ NATIVE HUD defaults.
                    config.hud = new java.util.ArrayList<>();
                    config.client.hudStyle = JayverConfig.HudStyle.NATIVE;
                    config.client.showFpsLow = false;
                    config.client.showCoordsBiome = false;
                }
                if (config.version < 3) {
                    // Seed default global keybinds while keeping any user-provided entries.
                    for (var entry : dev.jayver.client.core.keybinds.KeybindManager.defaultGlobalConfigMap().entrySet()) {
                        config.keybinds.putIfAbsent(entry.getKey(), entry.getValue());
                    }
                    // Older JSON documents lacked bindFeedback — default it on.
                    try {
                        JsonElement root = JsonParser.parseString(json);
                        if (root != null && root.isJsonObject()
                                && root.getAsJsonObject().has("client")
                                && root.getAsJsonObject().get("client").isJsonObject()
                                && !root.getAsJsonObject().getAsJsonObject("client").has("bindFeedback")) {
                            config.client.bindFeedback = true;
                        }
                    } catch (JsonParseException | IllegalStateException ignored) {
                        config.client.bindFeedback = true;
                    }
                }
                config.version = JayverConfig.CURRENT_VERSION;
                try {
                    save(config);
                } catch (IOException ex) {
                    LOG.log(System.Logger.Level.WARNING, "Could not persist migrated config", ex);
                }
            }
            return config;
        } catch (JsonParseException | IllegalStateException ex) {
            return recoverCorrupt(String.valueOf(ex.getMessage()));
        }
    }

    /**
     * @return {@code true} when the on-disk config declares a schema newer
     * than {@link JayverConfig#CURRENT_VERSION} (an unreadable or corrupt
     * file returns {@code false} so the normal save path can take over).
     */
    private boolean newerSchemaOnDisk() {
        if (!Files.exists(file)) {
            return false;
        }
        try {
            String json = Files.readString(file, StandardCharsets.UTF_8);
            JsonElement root = JsonParser.parseString(json);
            if (root != null && root.isJsonObject()) {
                JsonElement version = root.getAsJsonObject().get("version");
                return version != null && version.isJsonPrimitive()
                        && version.getAsInt() > JayverConfig.CURRENT_VERSION;
            }
        } catch (IOException | JsonParseException | IllegalStateException | UnsupportedOperationException ex) {
            // Unparseable → not a newer schema; the regular flow handles it.
        }
        return false;
    }

    private JayverConfig recoverCorrupt(String reason) {
        Path corrupt = file.resolveSibling(FILE_NAME + CORRUPT_SUFFIX);
        LOG.log(System.Logger.Level.WARNING,
                "jayver-client.json was corrupt (" + reason + ") — backing up to "
                        + corrupt.getFileName() + " and regenerating defaults");
        try {
            Files.move(file, corrupt, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            LOG.log(System.Logger.Level.WARNING, "Could not move corrupt config aside", ex);
        }
        JayverConfig defaults = JayverConfig.defaults();
        try {
            save(defaults);
        } catch (IOException ex) {
            LOG.log(System.Logger.Level.WARNING, "Could not regenerate config defaults", ex);
        }
        return defaults;
    }

    /**
     * Persists the config atomically: write {@code .tmp} → flush → move.
     *
     * @throws IOException when the config directory cannot be written at all
     */
    public void save(JayverConfig config) throws IOException {
        if (config == null) {
            throw new NullPointerException("config");
        }
        // Schema downgrade guard: never clobber a config written by a newer
        // build with this build's older schema.
        if (newerSchemaOnDisk()) {
            LOG.log(System.Logger.Level.WARNING,
                    "Not overwriting " + file + " — it was written by a newer Jayver build");
            return;
        }
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path tmp = file.resolveSibling(FILE_NAME + TMP_SUFFIX);
        String json = gson.toJson(config);
        try (OutputStream out = Files.newOutputStream(tmp,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
            out.write(json.getBytes(StandardCharsets.UTF_8));
            out.flush();
        }
        try {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** Convenience: load, mutate through {@code editor}, save. */
    public JayverConfig update(java.util.function.Consumer<JayverConfig> editor) throws IOException {
        JayverConfig config = load();
        editor.accept(config);
        save(config);
        return config;
    }
}
