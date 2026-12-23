package dev.jayver.client.fabric;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.jayver.client.core.config.ConfigStore;
import dev.jayver.client.core.config.JayverConfig;
import dev.jayver.client.core.fairplay.FairPlayManager;
import dev.jayver.client.core.hud.HudDefaults;
import dev.jayver.client.core.hud.HudLayout;
import dev.jayver.client.core.hud.HudWidget;
import dev.jayver.client.core.ipc.IpcConfig;
import dev.jayver.client.core.ipc.JayverIpcClient;
import dev.jayver.client.core.ipc.JcipCodec;
import dev.jayver.client.core.ipc.JcipException;
import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleRegistry;
import dev.jayver.client.core.telemetry.FrameTelemetryEngine;
import dev.jayver.client.core.telemetry.TelemetrySnapshot;
import dev.jayver.client.fabric.hud.HudRenderer;
import dev.jayver.client.fabric.modules.FullbrightModule;
import dev.jayver.client.fabric.modules.FreelookModule;
import dev.jayver.client.fabric.modules.LowFireModule;
import dev.jayver.client.fabric.modules.NoHurtCamModule;
import dev.jayver.client.fabric.modules.SmoothZoomModule;
import dev.jayver.client.fabric.modules.TimeChangerModule;
import dev.jayver.client.fabric.modules.ToggleSneakModule;
import dev.jayver.client.fabric.modules.ToggleSprintModule;
import dev.jayver.client.fabric.screen.JayverHudEditorScreen;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ServerInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Central runtime hub owned by {@link JayverClientMod}: configuration,
 * module registry, fair-play rules, HUD layout, frame telemetry and the
 * optional Jayver IPC link.
 */
public final class JayverClientState {

    public static final String CLIENT_VERSION = "0.1.0";
    public static final String MC_VERSION = "1.21.11";
    private static final Logger LOGGER = LoggerFactory.getLogger("jayver");

    private final ConfigStore store;
    private final JayverConfig config;
    private final ModuleRegistry registry;
    private final FairPlayManager fairPlay;
    private final FrameTelemetryEngine telemetry = new FrameTelemetryEngine();
    private final HudLayout hud = new HudLayout();
    private final ClickTracker clicks = new ClickTracker();
    private final SmoothZoomModule zoomModule;
    private final FullbrightModule fullbrightModule;
    private final FreelookModule freelookModule;
    private final ToggleSprintModule toggleSprintModule;
    private final ToggleSneakModule toggleSneakModule;
    private final TimeChangerModule timeChangerModule;
    private final LowFireModule lowFireModule;
    private final NoHurtCamModule noHurtCamModule;
    private final HudRenderer hudRenderer = new HudRenderer();

    private JayverIpcClient ipc;

    private long lastFrameNanos;
    private long lastFrameSampleMs;
    private long noticeUntilMs;
    private String noticeText;
    private boolean hudNeedsReapply;

    private JayverClientState(ConfigStore store, JayverConfig config, ModuleRegistry registry,
                              SmoothZoomModule zoom, FullbrightModule fullbright, FreelookModule freelook,
                              ToggleSprintModule toggleSprint, ToggleSneakModule toggleSneak,
                              TimeChangerModule timeChanger, LowFireModule lowFire, NoHurtCamModule noHurtCam,
                              FairPlayManager fairPlay) {
        this.store = store;
        this.config = config;
        this.registry = registry;
        this.zoomModule = zoom;
        this.fullbrightModule = fullbright;
        this.freelookModule = freelook;
        this.toggleSprintModule = toggleSprint;
        this.toggleSneakModule = toggleSneak;
        this.timeChangerModule = timeChanger;
        this.lowFireModule = lowFire;
        this.noHurtCamModule = noHurtCam;
        this.fairPlay = fairPlay;
    }

    // ------------------------------------------------------------------
    // Boot
    // ------------------------------------------------------------------

    public static JayverClientState boot() {
        FabricLoader loader = FabricLoader.getInstance();
        ConfigStore store = new ConfigStore(loader.getGameDir());
        JayverConfig config = store.load();

        SmoothZoomModule zoom = new SmoothZoomModule();
        FullbrightModule fullbright = new FullbrightModule();
        FreelookModule freelook = new FreelookModule();
        ToggleSprintModule toggleSprint = new ToggleSprintModule();
        ToggleSneakModule toggleSneak = new ToggleSneakModule();
        TimeChangerModule timeChanger = new TimeChangerModule();
        LowFireModule lowFire = new LowFireModule();
        NoHurtCamModule noHurtCam = new NoHurtCamModule();

        ModuleRegistry registry = new ModuleRegistry();
        registry.register(zoom);
        registry.register(fullbright);
        registry.register(freelook);
        registry.register(toggleSprint);
        registry.register(toggleSneak);
        registry.register(timeChanger);
        registry.register(lowFire);
        registry.register(noHurtCam);

        for (Map.Entry<String, JayverConfig.ModuleState> entry : config.modules.entrySet()) {
            registry.get(entry.getKey()).ifPresent(module -> {
                JayverConfig.ModuleState persisted = entry.getValue();
                module.settings().loadFrom(persisted.settings);
                module.setEnabled(persisted.enabled);
            });
        }

        FairPlayManager fairPlay = FairPlayManager.withDefaults(registry);

        JayverClientState state = new JayverClientState(store, config, registry,
                zoom, fullbright, freelook, toggleSprint, toggleSneak, timeChanger, lowFire, noHurtCam, fairPlay);

        // HUD defaults, then persisted overrides (unknown ids are ignored).
        // HUD defaults (client-core pixel stack — gap-stable at every GUI
        // scale), then persisted overrides (unknown ids are ignored).
        for (HudWidget widget : HudDefaults.widgets()) {
            state.hud.register(widget);
        }
        state.hud.applyState(config.hud, guiWidth(), guiHeight());
        // During onInitializeClient() the window does not exist yet, so the
        // conversion above may have used the 854x480 fallback. Re-apply the
        // saved layout on the first tick with a real window so positions
        // match the actual GUI scale.
        state.hudNeedsReapply = !config.hud.isEmpty() && !windowReady();

        state.ipc = state.startIpc();
        return state;
    }

    private JayverIpcClient startIpc() {
        List<JcipCodec.ModuleState> modules = new ArrayList<>();
        for (ClientModule module : registry.all()) {
            modules.add(new JcipCodec.ModuleState(module.id(), module.isEnabled()));
        }
        String mcVersion = FabricLoader.getInstance()
                .getModContainer("minecraft")
                .map(container -> container.getMetadata().getVersion().getFriendlyString())
                .orElse(MC_VERSION);
        String instanceId = IpcConfig.fromSystemProperties()
                .map(IpcConfig::instanceId)
                .orElse("");

        return JayverIpcClient.start(
                this::onIpcMessage,
                () -> JcipCodec.hello(instanceId, mcVersion, CLIENT_VERSION, modules)
        ).orElse(null);
    }

    // ------------------------------------------------------------------
    // Lifecycle hooks
    // ------------------------------------------------------------------

    public void tick(MinecraftClient client) {
        if (hudNeedsReapply && windowReady()) {
            hudNeedsReapply = false;
            hud.applyState(config.hud, guiWidth(), guiHeight());
        }
        JayverKeybinds.tick(client, this);
        zoomModule.tickSensitivity(client);
        toggleSprintModule.tick(client);
        toggleSneakModule.tick(client);
        timeChangerModule.tick(client);
        sendFrameSample(client);
    }

    /** Called once per rendered frame from the in-game HUD mixin. */
    public void frameTick() {
        long now = System.nanoTime();
        if (lastFrameNanos != 0L) {
            telemetry.recordFrame(now - lastFrameNanos);
        }
        lastFrameNanos = now;
    }

    public void renderHud(DrawContext context, MinecraftClient client) {
        hudRenderer.render(context, client, this);
    }

    public void onJoinServer(String serverAddress) {
        fairPlay.onJoin(serverAddress);
    }

    public void onDisconnect() {
        fairPlay.onDisconnect();
    }

    public void shutdown() {
        save();
        if (ipc != null) {
            ipc.close();
        }
    }

    // ------------------------------------------------------------------
    // IPC
    // ------------------------------------------------------------------

    private void onIpcMessage(JsonObject message) {
        try {
            String type = JcipCodec.requireString(message, "type");
            switch (type) {
                case JcipCodec.TYPE_MODULE_SET -> {
                    String id = JcipCodec.requireString(message, "id");
                    boolean hasEnabled = message.has("enabled") && !message.get("enabled").isJsonNull();
                    boolean enabled = hasEnabled && message.get("enabled").getAsBoolean();
                    JsonObject settings = message.has("settings") && message.get("settings").isJsonObject()
                            ? message.get("settings").getAsJsonObject()
                            : null;
                    MinecraftClient.getInstance().execute(() ->
                            applyModuleSet(id, hasEnabled ? enabled : null, settings));
                }
                case JcipCodec.TYPE_HUD_OPEN_EDITOR -> MinecraftClient.getInstance().execute(() ->
                        MinecraftClient.getInstance().setScreen(new JayverHudEditorScreen(null)));
                default -> {
                    // Unknown or unsupported types are ignored silently.
                }
            }
        } catch (JcipException | UnsupportedOperationException | IllegalStateException ex) {
            LOGGER.debug("Ignoring malformed IPC frame: {}", ex.getMessage());
        }
    }

    /**
     * Applies a {@code module/set} request. Fair-play locks quietly reject
     * re-enabling a restricted module.
     *
     * @param enabled {@code null} to leave the toggle untouched
     */
    public void applyModuleSet(String id, Boolean enabled, JsonObject settings) {
        Optional<ClientModule> found = registry.get(id);
        if (found.isEmpty()) {
            return;
        }
        ClientModule module = found.get();
        if (settings != null) {
            for (Map.Entry<String, JsonElement> entry : settings.entrySet()) {
                JsonElement value = entry.getValue();
                if (!value.isJsonPrimitive()) {
                    continue;
                }
                Object raw;
                if (value.getAsJsonPrimitive().isBoolean()) {
                    raw = value.getAsBoolean();
                } else if (value.getAsJsonPrimitive().isNumber()) {
                    raw = value.getAsNumber();
                } else {
                    raw = value.getAsString();
                }
                module.settings().set(entry.getKey(), raw);
            }
        }
        if (enabled != null) {
            if (enabled && fairPlay.isLocked(id)) {
                return; // quietly refused on a restricted server
            }
            module.setEnabled(enabled);
        }
        save();
    }

    private void sendFrameSample(MinecraftClient client) {
        if (ipc == null || !ipc.isConnected()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastFrameSampleMs < 1000L) {
            return;
        }
        lastFrameSampleMs = now;

        TelemetrySnapshot snapshot = telemetry.snapshot();
        ServerInfo info = client.getCurrentServerEntry();
        String dimension = null;
        if (client.world != null) {
            dimension = client.world.getRegistryKey().getValue().toString();
        }
        ipc.send(JcipCodec.frame(new JcipCodec.FrameSample(
                snapshot.fps(),
                snapshot.fps1PctLow(),
                snapshot.frameTimeMs(),
                snapshot.heapUsedMb(),
                snapshot.heapMaxMb(),
                info == null ? null : info.address,
                dimension)));
    }

    // ------------------------------------------------------------------
    // Config persistence
    // ------------------------------------------------------------------

    /** Screen size used before the window exists (client init). */
    private static final int FALLBACK_WIDTH = 854;
    private static final int FALLBACK_HEIGHT = 480;

    /** True once Minecraft and its window are both available. */
    private static boolean windowReady() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc != null && mc.getWindow() != null;
    }

    private static int guiWidth() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null) {
            return FALLBACK_WIDTH;
        }
        return mc.getWindow().getScaledWidth();
    }

    private static int guiHeight() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null) {
            return FALLBACK_HEIGHT;
        }
        return mc.getWindow().getScaledHeight();
    }

    /** Writes modules + HUD layout back to {@code jayver-client.json}. */
    public void save() {
        config.hud.clear();
        config.hud.addAll(hud.toState(guiWidth(), guiHeight()));

        Map<String, JayverConfig.ModuleState> modules = new LinkedHashMap<>();
        for (ClientModule module : registry.all()) {
            modules.put(module.id(), new JayverConfig.ModuleState(module.isEnabled(), module.settings().toMap()));
        }
        config.modules.clear();
        config.modules.putAll(modules);

        try {
            store.save(config);
        } catch (IOException ex) {
            LOGGER.warn("Could not save jayver-client.json: {}", ex.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // Notices
    // ------------------------------------------------------------------

    /** Shows a quiet monochrome notice for three seconds. */
    public void showNotice(String text) {
        if (text == null || text.isBlank()) {
            return;
        }
        this.noticeText = text;
        this.noticeUntilMs = System.currentTimeMillis() + 3_000L;
    }

    /** @return the active notice text, or {@code null} when none is shown. */
    public String activeNotice() {
        if (noticeText == null || System.currentTimeMillis() > noticeUntilMs) {
            return null;
        }
        return noticeText;
    }

    // ------------------------------------------------------------------
    // Accessors
    // ------------------------------------------------------------------

    public ModuleRegistry registry() {
        return registry;
    }

    public FairPlayManager fairPlay() {
        return fairPlay;
    }

    public FrameTelemetryEngine telemetry() {
        return telemetry;
    }

    public HudLayout hud() {
        return hud;
    }

    public ClickTracker clicks() {
        return clicks;
    }

    public JayverConfig config() {
        return config;
    }

    public SmoothZoomModule zoomModule() {
        return zoomModule;
    }

    public FullbrightModule fullbrightModule() {
        return fullbrightModule;
    }

    public FreelookModule freelookModule() {
        return freelookModule;
    }

    public ToggleSprintModule toggleSprintModule() {
        return toggleSprintModule;
    }

    public ToggleSneakModule toggleSneakModule() {
        return toggleSneakModule;
    }

    public TimeChangerModule timeChangerModule() {
        return timeChangerModule;
    }

    public LowFireModule lowFireModule() {
        return lowFireModule;
    }

    public NoHurtCamModule noHurtCamModule() {
        return noHurtCamModule;
    }

    public JayverIpcClient ipc() {
        return ipc;
    }
}
