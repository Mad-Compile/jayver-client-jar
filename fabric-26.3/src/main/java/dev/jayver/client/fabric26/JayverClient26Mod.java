package dev.jayver.client.fabric26;

import dev.jayver.client.core.config.ConfigStore;
import dev.jayver.client.core.config.JayverConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * MC 26.3 scaffold entry point.
 *
 * <p>Proves the toolchain end to end (unobfuscated loom, Java 25, nested
 * {@code client-core}) without touching any 26.3 GUI/HUD APIs — those arrive
 * with the real port. Boots the shared config store so the core is exercised
 * at runtime.</p>
 */
public final class JayverClient26Mod implements ClientModInitializer {

    public static final String MOD_ID = "jayver";
    private static final Logger LOGGER = LoggerFactory.getLogger("jayver");

    private ConfigStore store;
    private JayverConfig config;

    @Override
    public void onInitializeClient() {
        FabricLoader loader = FabricLoader.getInstance();
        store = new ConfigStore(loader.getGameDir());
        config = store.load();
        LOGGER.info("Jayver client {} scaffold on MC 26.3 — config at {}",
                "0.1.0", store.file());
    }

    public ConfigStore store() {
        return store;
    }

    public JayverConfig config() {
        return config;
    }
}
