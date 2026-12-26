package dev.jayver.client.fabric26;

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
import dev.jayver.client.core.keybinds.KeybindManager;
import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleRegistry;
import dev.jayver.client.core.pvp.CombatTracker;
import dev.jayver.client.core.telemetry.FrameTelemetryEngine;
import dev.jayver.client.core.telemetry.TelemetrySnapshot;
import dev.jayver.client.fabric26.hud.HudRenderer;
import dev.jayver.client.fabric26.modules.AutoGgModule;
import dev.jayver.client.fabric26.modules.BlockOverlayModule;
import dev.jayver.client.fabric26.modules.BowIndicatorModule;
import dev.jayver.client.fabric26.modules.ChatTabQolModule;
import dev.jayver.client.fabric26.modules.ChunkOverlayModule;
import dev.jayver.client.fabric26.modules.CleanScreenModule;
import dev.jayver.client.fabric26.modules.CustomCrosshairModule;
import dev.jayver.client.fabric26.modules.CustomHitboxesModule;
import dev.jayver.client.fabric26.modules.DamageVignetteModule;
import dev.jayver.client.fabric26.modules.DynamicFovModule;
import dev.jayver.client.fabric26.modules.EntityCullingModule;
import dev.jayver.client.fabric26.modules.FpsBoostModule;
import dev.jayver.client.fabric26.modules.FpsStabilizerModule;
import dev.jayver.client.fabric26.modules.FreelookModule;
import dev.jayver.client.fabric26.modules.FullbrightModule;
import dev.jayver.client.fabric26.modules.HitColorModule;
import dev.jayver.client.fabric26.modules.JayverNametagsModule;
import dev.jayver.client.fabric26.modules.LowFireModule;
import dev.jayver.client.fabric26.modules.MotionBlurModule;
import dev.jayver.client.fabric26.modules.NoHurtCamModule;
import dev.jayver.client.fabric26.modules.ParticleMultiplierModule;
import dev.jayver.client.fabric26.modules.QuickChatMacrosModule;
import dev.jayver.client.fabric26.modules.RenderOptimizerModule;
import dev.jayver.client.fabric26.modules.ScreenshotPlusModule;
import dev.jayver.client.fabric26.modules.SmoothZoomModule;
import dev.jayver.client.fabric26.modules.SnaplookModule;
import dev.jayver.client.fabric26.modules.TimeChangerModule;
import dev.jayver.client.fabric26.modules.ToggleSneakModule;
import dev.jayver.client.fabric26.modules.ToggleSprintModule;
import dev.jayver.client.fabric26.modules.ViewmodelTweakModule;
import dev.jayver.client.fabric26.modules.VisualClarityModule;
import dev.jayver.client.fabric26.modules.WaypointsModule;
import dev.jayver.client.fabric26.modules.WeatherChangerModule;
import dev.jayver.client.fabric26.perf.JayverPulse;
import dev.jayver.client.fabric26.perf.RenderPerfState;
import dev.jayver.client.fabric26.screen.JayverHudEditorScreen;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ServerData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Central runtime hub owned by {@link JayverClient26Mod}.
 */
public final class JayverClientState {

    public static final String CLIENT_VERSION = "0.1.0";
    public static final String MC_VERSION = "26.3";
    private static final Logger LOGGER = LoggerFactory.getLogger("jayver");

    private final ConfigStore store;
    private final JayverConfig config;
    private final ModuleRegistry registry;
    private final KeybindManager keybinds;
    private final FairPlayManager fairPlay;
    private final FrameTelemetryEngine telemetry = new FrameTelemetryEngine();
    private final HudLayout hud = new HudLayout();
    private final ClickTracker clicks = new ClickTracker();
    private final CombatTracker combat = new CombatTracker();

    private final HitColorModule hitColorModule;
    private final ParticleMultiplierModule particleMultiplierModule;
    private final CustomHitboxesModule customHitboxesModule;
    private final CustomCrosshairModule customCrosshairModule;
    private final ViewmodelTweakModule viewmodelTweakModule;
    private final NoHurtCamModule noHurtCamModule;
    private final LowFireModule lowFireModule;
    private final DynamicFovModule dynamicFovModule;
    private final SnaplookModule snaplookModule;
    private final SmoothZoomModule zoomModule;
    private final FreelookModule freelookModule;
    private final ToggleSprintModule toggleSprintModule;
    private final ToggleSneakModule toggleSneakModule;
    private final FullbrightModule fullbrightModule;
    private final TimeChangerModule timeChangerModule;
    private final WeatherChangerModule weatherChangerModule;
    private final VisualClarityModule visualClarityModule;
    private final ChatTabQolModule chatTabQolModule;
    private final FpsBoostModule fpsBoostModule;
    private final EntityCullingModule entityCullingModule;
    private final RenderOptimizerModule renderOptimizerModule;
    private final FpsStabilizerModule fpsStabilizerModule;
    private final BlockOverlayModule blockOverlayModule;
    private final DamageVignetteModule damageVignetteModule;
    private final BowIndicatorModule bowIndicatorModule;
    private final MotionBlurModule motionBlurModule;
    private final ChunkOverlayModule chunkOverlayModule;
    private final CleanScreenModule cleanScreenModule;
    private final AutoGgModule autoGgModule;
    private final QuickChatMacrosModule quickChatMacrosModule;
    private final WaypointsModule waypointsModule;
    private final ScreenshotPlusModule screenshotPlusModule;
    private final JayverNametagsModule nametagsModule;

    private static final long SNAPSHOT_INTERVAL_NANOS = 250_000_000L; // 4 Hz real telemetry refresh

    private final RenderPerfState perf = new RenderPerfState();
    private final HudRenderer hudRenderer = new HudRenderer();
    private JayverIpcClient ipc;

    private volatile TelemetrySnapshot cachedSnapshot = TelemetrySnapshot.EMPTY;
    private long lastSnapshotNanos;
    private long lastFrameNanos;
    private long lastFrameSampleMs;
    private long noticeUntilMs;
    private String noticeText;
    private boolean hudNeedsReapply;
    private float lastPlayerHealth = -1.0f;
    private Object lastLevel;

    private JayverClientState(ConfigStore store, JayverConfig config, ModuleRegistry registry,
                              KeybindManager keybinds, FairPlayManager fairPlay,
                              HitColorModule hitColor, ParticleMultiplierModule particleMultiplier,
                              CustomHitboxesModule customHitboxes, CustomCrosshairModule customCrosshair,
                              ViewmodelTweakModule viewmodelTweak, NoHurtCamModule noHurtCam, LowFireModule lowFire,
                              DynamicFovModule dynamicFov, SnaplookModule snaplook, SmoothZoomModule zoom,
                              FreelookModule freelook, ToggleSprintModule toggleSprint, ToggleSneakModule toggleSneak,
                              FullbrightModule fullbright, TimeChangerModule timeChanger,
                              WeatherChangerModule weatherChanger, VisualClarityModule visualClarity,
                              ChatTabQolModule chatTabQol,
                              FpsBoostModule fpsBoost, EntityCullingModule entityCulling,
                              RenderOptimizerModule renderOptimizer, FpsStabilizerModule fpsStabilizer,
                              BlockOverlayModule blockOverlay, DamageVignetteModule damageVignette,
                              BowIndicatorModule bowIndicator, MotionBlurModule motionBlur,
                              ChunkOverlayModule chunkOverlay, CleanScreenModule cleanScreen,
                              AutoGgModule autoGg, QuickChatMacrosModule quickChatMacros,
                              WaypointsModule waypoints, ScreenshotPlusModule screenshotPlus,
                              JayverNametagsModule nametags) {
        this.store = store;
        this.config = config;
        this.registry = registry;
        this.keybinds = keybinds;
        this.fairPlay = fairPlay;
        this.hitColorModule = hitColor;
        this.particleMultiplierModule = particleMultiplier;
        this.customHitboxesModule = customHitboxes;
        this.customCrosshairModule = customCrosshair;
        this.viewmodelTweakModule = viewmodelTweak;
        this.noHurtCamModule = noHurtCam;
        this.lowFireModule = lowFire;
        this.dynamicFovModule = dynamicFov;
        this.snaplookModule = snaplook;
        this.zoomModule = zoom;
        this.freelookModule = freelook;
        this.toggleSprintModule = toggleSprint;
        this.toggleSneakModule = toggleSneak;
        this.fullbrightModule = fullbright;
        this.timeChangerModule = timeChanger;
        this.weatherChangerModule = weatherChanger;
        this.visualClarityModule = visualClarity;
        this.chatTabQolModule = chatTabQol;
        this.fpsBoostModule = fpsBoost;
        this.entityCullingModule = entityCulling;
        this.renderOptimizerModule = renderOptimizer;
        this.fpsStabilizerModule = fpsStabilizer;
        this.blockOverlayModule = blockOverlay;
        this.damageVignetteModule = damageVignette;
        this.bowIndicatorModule = bowIndicator;
        this.motionBlurModule = motionBlur;
        this.chunkOverlayModule = chunkOverlay;
        this.cleanScreenModule = cleanScreen;
        this.autoGgModule = autoGg;
        this.quickChatMacrosModule = quickChatMacros;
        this.waypointsModule = waypoints;
        this.screenshotPlusModule = screenshotPlus;
        this.nametagsModule = nametags;
    }

    public static JayverClientState boot() {
        FabricLoader loader = FabricLoader.getInstance();
        ConfigStore store = new ConfigStore(loader.getGameDir());
        JayverConfig config = store.load();

        HitColorModule hitColor = new HitColorModule();
        ParticleMultiplierModule particleMultiplier = new ParticleMultiplierModule();
        CustomHitboxesModule customHitboxes = new CustomHitboxesModule();
        CustomCrosshairModule customCrosshair = new CustomCrosshairModule();
        ViewmodelTweakModule viewmodelTweak = new ViewmodelTweakModule();
        NoHurtCamModule noHurtCam = new NoHurtCamModule();
        LowFireModule lowFire = new LowFireModule();
        DynamicFovModule dynamicFov = new DynamicFovModule();
        SnaplookModule snaplook = new SnaplookModule();
        SmoothZoomModule zoom = new SmoothZoomModule();
        FreelookModule freelook = new FreelookModule();
        ToggleSprintModule toggleSprint = new ToggleSprintModule();
        ToggleSneakModule toggleSneak = new ToggleSneakModule();
        FullbrightModule fullbright = new FullbrightModule();
        TimeChangerModule timeChanger = new TimeChangerModule();
        WeatherChangerModule weatherChanger = new WeatherChangerModule();
        VisualClarityModule visualClarity = new VisualClarityModule();
        ChatTabQolModule chatTabQol = new ChatTabQolModule();
        FpsBoostModule fpsBoost = new FpsBoostModule();
        EntityCullingModule entityCulling = new EntityCullingModule();
        RenderOptimizerModule renderOptimizer = new RenderOptimizerModule();
        FpsStabilizerModule fpsStabilizer = new FpsStabilizerModule();
        BlockOverlayModule blockOverlay = new BlockOverlayModule();
        DamageVignetteModule damageVignette = new DamageVignetteModule();
        BowIndicatorModule bowIndicator = new BowIndicatorModule();
        MotionBlurModule motionBlur = new MotionBlurModule();
        ChunkOverlayModule chunkOverlay = new ChunkOverlayModule();
        CleanScreenModule cleanScreen = new CleanScreenModule();
        AutoGgModule autoGg = new AutoGgModule();
        QuickChatMacrosModule quickChatMacros = new QuickChatMacrosModule();
        WaypointsModule waypoints = new WaypointsModule();
        ScreenshotPlusModule screenshotPlus = new ScreenshotPlusModule();
        JayverNametagsModule nametags = new JayverNametagsModule();

        ModuleRegistry registry = new ModuleRegistry();
        registry.register(fpsBoost);
        registry.register(entityCulling);
        registry.register(renderOptimizer);
        registry.register(fpsStabilizer);
        registry.register(hitColor);
        registry.register(particleMultiplier);
        registry.register(customHitboxes);
        registry.register(customCrosshair);
        registry.register(viewmodelTweak);
        registry.register(noHurtCam);
        registry.register(lowFire);
        registry.register(blockOverlay);
        registry.register(damageVignette);
        registry.register(bowIndicator);
        registry.register(dynamicFov);
        registry.register(snaplook);
        registry.register(zoom);
        registry.register(freelook);
        registry.register(toggleSprint);
        registry.register(toggleSneak);
        registry.register(fullbright);
        registry.register(timeChanger);
        registry.register(weatherChanger);
        registry.register(visualClarity);
        registry.register(motionBlur);
        registry.register(chunkOverlay);
        registry.register(cleanScreen);
        registry.register(chatTabQol);
        registry.register(autoGg);
        registry.register(quickChatMacros);
        registry.register(waypoints);
        registry.register(screenshotPlus);
        registry.register(nametags);

        for (Map.Entry<String, JayverConfig.ModuleState> entry : config.modules.entrySet()) {
            registry.get(entry.getKey()).ifPresent(module -> {
                JayverConfig.ModuleState persisted = entry.getValue();
                module.settings().loadFrom(persisted.settings);
                module.setEnabled(persisted.enabled);
            });
        }

        KeybindManager keybinds = new KeybindManager();
        keybinds.registerModules(registry);
        keybinds.loadFrom(config.keybinds);

        FairPlayManager fairPlay = FairPlayManager.withDefaults(registry);

        JayverClientState state = new JayverClientState(store, config, registry, keybinds, fairPlay,
                hitColor, particleMultiplier, customHitboxes, customCrosshair, viewmodelTweak,
                noHurtCam, lowFire, dynamicFov, snaplook, zoom, freelook, toggleSprint, toggleSneak,
                fullbright, timeChanger, weatherChanger, visualClarity, chatTabQol,
                fpsBoost, entityCulling, renderOptimizer, fpsStabilizer,
                blockOverlay, damageVignette, bowIndicator, motionBlur,
                chunkOverlay, cleanScreen, autoGg, quickChatMacros, waypoints, screenshotPlus, nametags);

        for (HudWidget widget : HudDefaults.widgets()) {
            state.hud.register(widget);
        }
        state.hud.applyState(config.hud, guiWidth(), guiHeight());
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

    public void tick(Minecraft client) {
        if (hudNeedsReapply && windowReady()) {
            hudNeedsReapply = false;
            hud.applyState(config.hud, guiWidth(), guiHeight());
        }
        JayverKeybinds.tick(client, this);
        zoomModule.tickSensitivity(client);
        toggleSprintModule.tick(client);
        toggleSneakModule.tick(client);
        if (client.player != null) {
            float hp = client.player.getHealth();
            if (lastPlayerHealth >= 0.0f && hp < lastPlayerHealth) {
                combat.onLocalDamage(System.currentTimeMillis());
            }
            lastPlayerHealth = hp;
        } else {
            lastPlayerHealth = -1.0f;
            combat.clear();
        }
        if (client.level == null || client.level != lastLevel) {
            perf.clearCamera();
            lastLevel = client.level;
        }
        perf.update(client, this);
        autoGgModule.tick(client);
        if (waypointsModule.tickDeathCheck(client, config)) {
            save();
        }
        hudRenderer.tick(client, this);
        sendFrameSample(client);
    }

    public void frameTick() {
        long now = System.nanoTime();
        if (lastFrameNanos != 0L) {
            telemetry.recordFrame(now - lastFrameNanos);
        }
        lastFrameNanos = now;
        if (lastSnapshotNanos == 0L || (now - lastSnapshotNanos) >= SNAPSHOT_INTERVAL_NANOS) {
            lastSnapshotNanos = now;
            cachedSnapshot = telemetry.snapshot();
        }
        perf.beginFrame();
    }

    /** Returns the latest real telemetry snapshot, refreshed at 4 Hz (every 250 ms). */
    public TelemetrySnapshot cachedSnapshot() {
        return cachedSnapshot;
    }

    public void renderHud(GuiGraphicsExtractor context, Minecraft client) {
        if (client.gui.screen() instanceof dev.jayver.client.fabric26.screen.JayverPauseScreen
                || client.gui.screen() instanceof dev.jayver.client.fabric26.screen.JayverOverlayScreen) {
            return;
        }
        hudRenderer.render(context, client, this);
    }

    public HudRenderer hudRenderer() {
        return hudRenderer;
    }

    public void onJoinServer(String serverAddress) {
        dev.jayver.client.fabric26.screen.JvfBackgroundPlayer.closeActive();
        perf.clearCamera();
        JayverPulse.clearNametags();
        fairPlay.onJoin(serverAddress);
        combat.clear();
        chatTabQolModule.resetRepeats();
        autoGgModule.reset();
        motionBlurModule.reset();
    }

    public void onDisconnect() {
        lastLevel = null;
        JayverPulse.clearNametags();
        fairPlay.onDisconnect();
        combat.clear();
        chatTabQolModule.resetRepeats();
        autoGgModule.reset();
        waypointsModule.reset();
        motionBlurModule.reset();
        perf.reset();
    }

    public void shutdown() {
        lastLevel = null;
        perf.reset();
        dev.jayver.client.fabric26.ui.JayverText.shutdown();
        dev.jayver.client.fabric26.ui.JayverLogoCache.clear();
        save();
        if (ipc != null) {
            ipc.close();
        }
    }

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
                    Minecraft.getInstance().schedule(() ->
                            applyModuleSet(id, hasEnabled ? enabled : null, settings));
                }
                case JcipCodec.TYPE_HUD_OPEN_EDITOR -> Minecraft.getInstance().schedule(() ->
                        Minecraft.getInstance().gui.setScreen(new JayverHudEditorScreen(null)));
                default -> {
                }
            }
        } catch (JcipException | UnsupportedOperationException | IllegalStateException ex) {
            LOGGER.debug("Ignoring malformed IPC frame: {}", ex.getMessage());
        }
    }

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
                return;
            }
            module.setEnabled(enabled);
        }
        save();
    }

    private void sendFrameSample(Minecraft client) {
        if (ipc == null || !ipc.isConnected()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastFrameSampleMs < 1000L) {
            return;
        }
        lastFrameSampleMs = now;

        TelemetrySnapshot snapshot = cachedSnapshot;
        ServerData info = client.getCurrentServer();
        String dimension = null;
        if (client.level != null) {
            dimension = client.level.dimension().identifier().toString();
        }
        ipc.send(JcipCodec.frame(new JcipCodec.FrameSample(
                snapshot.fps(),
                snapshot.fps1PctLow(),
                snapshot.frameTimeMs(),
                snapshot.heapUsedMb(),
                snapshot.heapMaxMb(),
                info == null ? null : info.ip,
                dimension)));
    }

    private static final int FALLBACK_WIDTH = 854;
    private static final int FALLBACK_HEIGHT = 480;

    private static boolean windowReady() {
        Minecraft mc = Minecraft.getInstance();
        return mc != null && mc.getWindow() != null;
    }

    private static int guiWidth() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null) {
            return FALLBACK_WIDTH;
        }
        return mc.getWindow().getGuiScaledWidth();
    }

    private static int guiHeight() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null) {
            return FALLBACK_HEIGHT;
        }
        return mc.getWindow().getGuiScaledHeight();
    }

    public void save() {
        config.hud.clear();
        config.hud.addAll(hud.toState(guiWidth(), guiHeight()));

        Map<String, JayverConfig.ModuleState> modules = new LinkedHashMap<>();
        for (ClientModule module : registry.all()) {
            modules.put(module.id(), new JayverConfig.ModuleState(module.isEnabled(), module.settings().toMap()));
        }
        config.modules.clear();
        config.modules.putAll(modules);

        config.keybinds.clear();
        config.keybinds.putAll(keybinds.toConfigMap());

        try {
            store.save(config);
        } catch (IOException ex) {
            LOGGER.warn("Could not save jayver-client.json: {}", ex.getMessage());
        }
    }

    public void showNotice(String text) {
        if (text == null || text.isBlank()) {
            return;
        }
        this.noticeText = text;
        this.noticeUntilMs = System.currentTimeMillis() + 3_000L;
    }

    public String activeNotice() {
        if (noticeText == null || System.currentTimeMillis() > noticeUntilMs) {
            return null;
        }
        return noticeText;
    }

    public ModuleRegistry registry() { return registry; }
    public KeybindManager keybinds() { return keybinds; }
    public FairPlayManager fairPlay() { return fairPlay; }
    public FrameTelemetryEngine telemetry() { return telemetry; }
    public HudLayout hud() { return hud; }
    public ClickTracker clicks() { return clicks; }
    public CombatTracker combat() { return combat; }
    public JayverConfig config() { return config; }
    public HitColorModule hitColorModule() { return hitColorModule; }
    public ParticleMultiplierModule particleMultiplierModule() { return particleMultiplierModule; }
    public CustomHitboxesModule customHitboxesModule() { return customHitboxesModule; }
    public CustomCrosshairModule customCrosshairModule() { return customCrosshairModule; }
    public ViewmodelTweakModule viewmodelTweakModule() { return viewmodelTweakModule; }
    public NoHurtCamModule noHurtCamModule() { return noHurtCamModule; }
    public LowFireModule lowFireModule() { return lowFireModule; }
    public DynamicFovModule dynamicFovModule() { return dynamicFovModule; }
    public SnaplookModule snaplookModule() { return snaplookModule; }
    public SmoothZoomModule zoomModule() { return zoomModule; }
    public FreelookModule freelookModule() { return freelookModule; }
    public ToggleSprintModule toggleSprintModule() { return toggleSprintModule; }
    public ToggleSneakModule toggleSneakModule() { return toggleSneakModule; }
    public FullbrightModule fullbrightModule() { return fullbrightModule; }
    public TimeChangerModule timeChangerModule() { return timeChangerModule; }
    public WeatherChangerModule weatherChangerModule() { return weatherChangerModule; }
    public VisualClarityModule visualClarityModule() { return visualClarityModule; }
    public ChatTabQolModule chatTabQolModule() { return chatTabQolModule; }
    public FpsBoostModule fpsBoostModule() { return fpsBoostModule; }
    public EntityCullingModule entityCullingModule() { return entityCullingModule; }
    public RenderOptimizerModule renderOptimizerModule() { return renderOptimizerModule; }
    public FpsStabilizerModule fpsStabilizerModule() { return fpsStabilizerModule; }
    public BlockOverlayModule blockOverlayModule() { return blockOverlayModule; }
    public DamageVignetteModule damageVignetteModule() { return damageVignetteModule; }
    public BowIndicatorModule bowIndicatorModule() { return bowIndicatorModule; }
    public MotionBlurModule motionBlurModule() { return motionBlurModule; }
    public ChunkOverlayModule chunkOverlayModule() { return chunkOverlayModule; }
    public CleanScreenModule cleanScreenModule() { return cleanScreenModule; }
    public AutoGgModule autoGgModule() { return autoGgModule; }
    public QuickChatMacrosModule quickChatMacrosModule() { return quickChatMacrosModule; }
    public WaypointsModule waypointsModule() { return waypointsModule; }
    public ScreenshotPlusModule screenshotPlusModule() { return screenshotPlusModule; }
    public JayverNametagsModule nametagsModule() { return nametagsModule; }
    public RenderPerfState perf() { return perf; }
    public JayverIpcClient ipc() { return ipc; }
}
