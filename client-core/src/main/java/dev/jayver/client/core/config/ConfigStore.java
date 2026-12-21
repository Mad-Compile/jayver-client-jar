package dev.jayver.client.core.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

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
            if (config.client == null) {
                config.client = new JayverConfig.ClientSettings();
            }
            if (config.modules == null) {
                config.modules = new java.util.LinkedHashMap<>();
            }
            if (config.hud == null) {
                config.hud = new java.util.ArrayList<>();
            }
            return config;
        } catch (JsonParseException | IllegalStateException ex) {
            return recoverCorrupt(String.valueOf(ex.getMessage()));
        }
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
