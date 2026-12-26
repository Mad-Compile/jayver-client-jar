package dev.jayver.client.fabric26.hud;

import dev.jayver.client.core.config.JayverConfig;
import dev.jayver.client.core.hud.HudWidget;
import dev.jayver.client.core.telemetry.TelemetrySnapshot;
import dev.jayver.client.core.ui.Ease;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.Theme;
import dev.jayver.client.fabric26.ui.JayverFx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Objects;

/**
 * True zero-allocation, unified quiet-luxury PvP HUD renderer (MC 26.3).
 *
 * <ul>
 *   <li>All expensive lookups (biome, inventory counts, armor slots, active
 *       effects sorting/formatting, cooldowns, clock, CPS strings) live in
 *       {@link HudTickCache}, refreshed at 20 Hz on client tick.</li>
 *   <li>Every widget shares a unified visual language: crisp white shadow text
 *       in {@link JayverConfig.HudStyle#NATIVE} mode, or rounded smoked-glass
 *       {@link JayverFx#hudGlass} surfaces in {@link JayverConfig.HudStyle#PILL}
 *       mode with consistent radius, hairline border, and configurable opacity.</li>
 *   <li>Exponential frame-rate-independent animations for Keystrokes press
 *       fades and TargetHUD health/absorption/damage-trail bars.</li>
 *   <li>Live widget previews via {@link #renderPreview} for the HUD Editor.</li>
 * </ul>
 */
public final class HudRenderer {

    private static final String[] CARDINALS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};

    private static final int KEY_W = 20;
    private static final int KEY_H = 18;
    private static final int KEY_GAP = 2;
    private static final int KEY_PAD = 4;

    private static final double KEY_TAU_SEC = 0.042;
    private static final double TARGET_HP_TAU_SEC = 0.090;
    private static final double TARGET_LAG_TAU_SEC = 0.240;

    private static final String[] PREVIEW_EFFECTS = {"Speed II  0:45", "Fire Res  2:10"};
    private static final int[] PREVIEW_EFFECT_COLORS = {0xFFFFFFFF, 0xFFFBBF24};
    private static final String[] PREVIEW_COOLDOWNS = {"Pearl  62%", "Shield  35%"};
    private static final String[] PREVIEW_PVP_COUNTS = {"4", "16", "8", "64", "32"};
    private static ItemStack[] previewArmor;

    private final HudTickCache cache = new HudTickCache();
    private final StringBuilder sb = new StringBuilder(64);

    // Frame timing for smooth exponential HUD animations.
    private long lastRenderNs;
    private float frameDt = 1.0f / 60.0f;

    // Smooth Keystrokes fade states: W, A, S, D, LMB, RMB, SPACE.
    private final float[] keyAnim = new float[7];

    // Smooth TargetHUD states.
    private int lastTargetEntityId = -1;
    private float targetHpRatio = 1.0f;
    private float targetLagRatio = 1.0f;
    private float targetAbsRatio;
    private int cachedTargetHpTenths = -1;
    private boolean cachedTargetHasAbs;
    private String cachedTargetHpText = "20.0 HP";
    private int cachedTargetEntityIdForName = -1;
    private String cachedTargetName = "Opponent";

    // Zero-allocation single-line string + Component caches.
    private int cachedFps = Integer.MIN_VALUE;
    private int cachedFpsLow = Integer.MIN_VALUE;
    private boolean cachedShowFpsLow;
    private String cachedFpsText = "0 FPS";
    private Component cachedFpsComp = Theme.ui("0 FPS");
    private int cachedFpsPillW;

    private int cachedX = Integer.MIN_VALUE;
    private int cachedY = Integer.MIN_VALUE;
    private int cachedZ = Integer.MIN_VALUE;
    private boolean cachedShowBiome;
    private String cachedBiome;
    private String cachedCoordsText = "XYZ: 0, 0, 0";
    private Component cachedCoordsComp = Theme.ui("XYZ: 0, 0, 0");
    private int cachedCoordsPillW;

    private int cachedDirIndex = -1;
    private String cachedDirText = "Facing: N";
    private Component cachedDirComp = Theme.ui("Facing: N");
    private int cachedDirPillW;

    private int cachedPing = Integer.MIN_VALUE;
    private boolean cachedLocalPing;
    private String cachedPingText = "Local";
    private Component cachedPingComp = Theme.ui("Local");
    private int cachedPingPillW;

    private int cachedLmb = -1;
    private int cachedRmb = -1;
    private String cachedCpsText = "0 | 0";
    private Component cachedCpsComp = Theme.ui("0 | 0");
    private int cachedCpsPillW;

    private int cachedCombo = -1;
    private String cachedComboText = "0 Combo";
    private Component cachedComboComp = Theme.ui("0 Combo");
    private int cachedComboPillW;

    private int cachedReachCenti = -1;
    private String cachedReachText = "0.00 blocks";
    private Component cachedReachComp = Theme.ui("0.00 blocks");
    private int cachedReachPillW;

    private int cachedFrameTenths = -1;
    private String cachedFrameText = "0.0 ms";
    private Component cachedFrameComp = Theme.ui("0.0 ms");
    private int cachedFramePillW;

    private String lastCachedClockText;
    private Component cachedClockComp = Theme.ui("12:00");
    private int cachedClockPillW;

    private static final Component BADGE_SPRINT_COMP = Theme.ui("[Sprinting (Toggled)]");
    private static final Component BADGE_SNEAK_COMP = Theme.ui("[Sneaking (Toggled)]");
    private String lastNoticeText;
    private Component lastNoticeComp;
    private int lastNoticeWidth;

    public void tick(Minecraft client, JayverClientState state) {
        cache.update(client, state);
    }

    public int cachedArrowCount() {
        return cache.pvpCounts[3];
    }

    public String cachedArrowText() {
        return cache.pvpCountStrings[3] == null ? "0" : cache.pvpCountStrings[3];
    }

    public float cachedShieldCooldownPct() {
        return cache.cooldownPcts[1];
    }

    private int lastClampW = -1;
    private int lastClampH = -1;
    private int lastClampVersion = -1;

    public void render(GuiGraphicsExtractor context, Minecraft client, JayverClientState state) {
        if (client.player == null) {
            return;
        }
        updateFrameDt();
        int width = client.getWindow().getGuiScaledWidth();
        int height = client.getWindow().getGuiScaledHeight();
        int ver = state.hud().layoutVersion();
        if (width != lastClampW || height != lastClampH || ver != lastClampVersion) {
            lastClampW = width;
            lastClampH = height;
            lastClampVersion = ver;
            state.hud().clampAll(width, height);
        }

        var cfg = state.config().client;
        boolean nativeStyle = cfg.hudStyle != JayverConfig.HudStyle.PILL;
        float glassOpacity = cfg.hudGlassOpacity;
        TelemetrySnapshot snapshot = state.cachedSnapshot();
        ServerData server = client.getCurrentServer();
        long nowMs = System.currentTimeMillis();

        // Keep CPS strings responsive even between 20 Hz ticks when clicking rapidly.
        cache.updateCpsStrings(state.clicks().leftCps(), state.clicks().rightCps());

        for (HudWidget widget : state.hud().all()) {
            if (!widget.isVisible()) {
                continue;
            }
            switch (widget.id()) {
                case "fps" -> {
                    String text = formatFps(snapshot, cfg.showFpsLow);
                    drawSingleLine(context, widget, width, height, text, cachedFpsComp, cachedFpsPillW, nativeStyle, glassOpacity);
                }
                case "coords" -> {
                    String text = formatCoords(client, cfg.showCoordsBiome);
                    drawSingleLine(context, widget, width, height, text, cachedCoordsComp, cachedCoordsPillW, nativeStyle, glassOpacity);
                }
                case "direction" -> {
                    String text = formatDirection(client);
                    drawSingleLine(context, widget, width, height, text, cachedDirComp, cachedDirPillW, nativeStyle, glassOpacity);
                }
                case "frame_time" -> {
                    String text = formatFrameTime(snapshot);
                    drawSingleLine(context, widget, width, height, text, cachedFrameComp, cachedFramePillW, nativeStyle, glassOpacity);
                }
                case "ping" -> {
                    String text = formatPing(server);
                    drawSingleLine(context, widget, width, height, text, cachedPingComp, cachedPingPillW, nativeStyle, glassOpacity);
                }
                case "cps" -> {
                    String text = formatCps(state);
                    drawSingleLine(context, widget, width, height, text, cachedCpsComp, cachedCpsPillW, nativeStyle, glassOpacity);
                }
                case "clock" -> {
                    String text = syncClockComp();
                    drawSingleLine(context, widget, width, height, text, cachedClockComp, cachedClockPillW, nativeStyle, glassOpacity);
                }
                case "combo" -> {
                    int combo = state.combat().combo(nowMs);
                    if (combo > 0) {
                        String text = formatCombo(combo);
                        drawSingleLine(context, widget, width, height, text, cachedComboComp, cachedComboPillW, nativeStyle, glassOpacity);
                    }
                }
                case "reach" -> {
                    if (state.combat().hasRecentReach(nowMs)) {
                        String text = formatReach(state.combat().lastReachBlocks());
                        drawSingleLine(context, widget, width, height, text, cachedReachComp, cachedReachPillW, nativeStyle, glassOpacity);
                    }
                }
                case "keystrokes" -> drawKeystrokes(context, widget, width, height, client, cfg.keystrokesShowCps, nativeStyle, glassOpacity, false);
                case "armor" -> drawArmor(context, widget, width, height, cfg.armorNumericDurability, nativeStyle, glassOpacity, false);
                case "effects" -> drawEffects(context, widget, width, height, nativeStyle, glassOpacity, false);
                case "cooldowns" -> drawCooldowns(context, widget, width, height, nativeStyle, glassOpacity, false);
                case "pvp_items" -> drawPvpItems(context, widget, width, height, cfg, nativeStyle, glassOpacity, false);
                case "target_hud" -> drawTargetHud(context, widget, width, height, client, state, nowMs, nativeStyle, glassOpacity, false);
                default -> {
                }
            }
        }

        drawStatusBadges(context, client, state, width, nativeStyle, glassOpacity);

        String notice = state.activeNotice();
        if (notice != null) {
            drawNotice(context, notice, width, nativeStyle, glassOpacity);
        }
    }

    /**
     * Renders a live widget preview inside {@link dev.jayver.client.fabric26.screen.JayverHudEditorScreen},
     * using crisp sample values whenever a dynamic widget is currently inactive.
     */
    public void renderPreview(GuiGraphicsExtractor context, Minecraft client, JayverClientState state,
                              HudWidget widget, int screenW, int screenH) {
        updateFrameDt();
        var cfg = state.config().client;
        boolean nativeStyle = cfg.hudStyle != JayverConfig.HudStyle.PILL;
        float glassOpacity = cfg.hudGlassOpacity;
        TelemetrySnapshot snapshot = state.cachedSnapshot();
        ServerData server = client != null ? client.getCurrentServer() : null;
        long nowMs = System.currentTimeMillis();

        switch (widget.id()) {
            case "fps" -> {
                String text = formatFps(snapshot, cfg.showFpsLow);
                drawSingleLine(context, widget, screenW, screenH, text, cachedFpsComp, cachedFpsPillW, nativeStyle, glassOpacity);
            }
            case "coords" -> {
                String text = (client != null && client.player != null)
                        ? formatCoords(client, cfg.showCoordsBiome)
                        : "XYZ: 128, 64, -256";
                Component comp = (client != null && client.player != null) ? cachedCoordsComp : Theme.ui(text);
                int pw = (client != null && client.player != null) ? cachedCoordsPillW : Theme.uiWidth(text) + 12;
                drawSingleLine(context, widget, screenW, screenH, text, comp, pw, nativeStyle, glassOpacity);
            }
            case "direction" -> {
                String text = (client != null && client.player != null) ? formatDirection(client) : "Facing: N";
                drawSingleLine(context, widget, screenW, screenH, text, cachedDirComp,
                        Math.max(Theme.uiWidth(text) + 12, cachedDirPillW), nativeStyle, glassOpacity);
            }
            case "frame_time" -> {
                String text = formatFrameTime(snapshot);
                drawSingleLine(context, widget, screenW, screenH, text, cachedFrameComp, cachedFramePillW, nativeStyle, glassOpacity);
            }
            case "ping" -> {
                String text = server != null ? formatPing(server) : "28 ms";
                Component comp = server != null ? cachedPingComp : Theme.ui(text);
                int pw = server != null ? cachedPingPillW : Theme.uiWidth(text) + 12;
                drawSingleLine(context, widget, screenW, screenH, text, comp, pw, nativeStyle, glassOpacity);
            }
            case "cps" -> {
                String text = formatCps(state);
                drawSingleLine(context, widget, screenW, screenH, text, cachedCpsComp, cachedCpsPillW, nativeStyle, glassOpacity);
            }
            case "clock" -> {
                String text = syncClockComp();
                drawSingleLine(context, widget, screenW, screenH, text, cachedClockComp, cachedClockPillW, nativeStyle, glassOpacity);
            }
            case "combo" -> {
                int combo = state.combat().combo(nowMs);
                String text = formatCombo(combo > 0 ? combo : 4);
                drawSingleLine(context, widget, screenW, screenH, text, cachedComboComp, cachedComboPillW, nativeStyle, glassOpacity);
            }
            case "reach" -> {
                double r = state.combat().hasRecentReach(nowMs) ? state.combat().lastReachBlocks() : 2.84;
                String text = formatReach(r);
                drawSingleLine(context, widget, screenW, screenH, text, cachedReachComp, cachedReachPillW, nativeStyle, glassOpacity);
            }
            case "keystrokes" -> drawKeystrokes(context, widget, screenW, screenH, client, cfg.keystrokesShowCps, nativeStyle, glassOpacity, true);
            case "armor" -> drawArmor(context, widget, screenW, screenH, cfg.armorNumericDurability, nativeStyle, glassOpacity, true);
            case "effects" -> drawEffects(context, widget, screenW, screenH, nativeStyle, glassOpacity, true);
            case "cooldowns" -> drawCooldowns(context, widget, screenW, screenH, nativeStyle, glassOpacity, true);
            case "pvp_items" -> drawPvpItems(context, widget, screenW, screenH, cfg, nativeStyle, glassOpacity, true);
            case "target_hud" -> drawTargetHud(context, widget, screenW, screenH, client, state, nowMs, nativeStyle, glassOpacity, true);
            default -> {
            }
        }
    }

    private void updateFrameDt() {
        long nowNs = System.nanoTime();
        if (lastRenderNs != 0L) {
            frameDt = (float) Math.max(0.0, Math.min(0.25, (nowNs - lastRenderNs) / 1.0e9));
        }
        lastRenderNs = nowNs;
    }

    // ------------------------------------------------------------------
    // Zero-allocation cached string/Component formatters
    // ------------------------------------------------------------------

    private String formatFps(TelemetrySnapshot snapshot, boolean showLow) {
        int fps = (int) Math.round(snapshot.fps());
        int low = showLow ? (int) Math.round(snapshot.fps1PctLow()) : 0;
        if (fps != cachedFps || showLow != cachedShowFpsLow || (showLow && low != cachedFpsLow)) {
            cachedFps = fps;
            cachedShowFpsLow = showLow;
            cachedFpsLow = low;
            sb.setLength(0);
            sb.append(fps).append(" FPS");
            if (showLow) {
                sb.append("  \u00b7  1% ").append(low);
            }
            cachedFpsText = sb.toString();
            cachedFpsComp = Theme.ui(cachedFpsText);
            cachedFpsPillW = Theme.textRenderer().width(cachedFpsComp) + 12;
        }
        return cachedFpsText;
    }

    private String formatCoords(Minecraft client, boolean showBiome) {
        var player = client.player;
        int bx = (int) Math.floor(player.getX());
        int by = (int) Math.floor(player.getY());
        int bz = (int) Math.floor(player.getZ());
        String biome = showBiome ? cache.biomeName() : null;
        if (bx != cachedX || by != cachedY || bz != cachedZ
                || showBiome != cachedShowBiome
                || (showBiome && !Objects.equals(biome, cachedBiome))) {
            cachedX = bx;
            cachedY = by;
            cachedZ = bz;
            cachedShowBiome = showBiome;
            cachedBiome = biome;
            sb.setLength(0);
            sb.append("XYZ: ").append(bx).append(", ").append(by).append(", ").append(bz);
            if (biome != null) {
                sb.append("  \u00b7  ").append(biome);
            }
            cachedCoordsText = sb.toString();
            cachedCoordsComp = Theme.ui(cachedCoordsText);
            cachedCoordsPillW = Theme.textRenderer().width(cachedCoordsComp) + 12;
        }
        return cachedCoordsText;
    }

    private String formatDirection(Minecraft client) {
        float yaw = client.player.getYRot();
        int idx = Math.floorMod(Math.round(yaw / 45.0F), 8);
        if (idx != cachedDirIndex) {
            cachedDirIndex = idx;
            cachedDirText = "Facing: " + CARDINALS[idx];
            cachedDirComp = Theme.ui(cachedDirText);
            cachedDirPillW = Theme.textRenderer().width(cachedDirComp) + 12;
        }
        return cachedDirText;
    }

    private String formatFrameTime(TelemetrySnapshot snapshot) {
        int tenths = (int) Math.round(snapshot.frameTimeMs() * 10.0);
        if (tenths != cachedFrameTenths) {
            cachedFrameTenths = tenths;
            sb.setLength(0);
            sb.append(tenths / 10).append('.').append(Math.abs(tenths % 10)).append(" ms");
            cachedFrameText = sb.toString();
            cachedFrameComp = Theme.ui(cachedFrameText);
            cachedFramePillW = Theme.textRenderer().width(cachedFrameComp) + 12;
        }
        return cachedFrameText;
    }

    private String formatPing(ServerData server) {
        boolean local = server == null;
        int ping = local ? 0 : (int) server.ping;
        if (local != cachedLocalPing || ping != cachedPing) {
            cachedLocalPing = local;
            cachedPing = ping;
            cachedPingText = local ? "Local" : ping + " ms";
            cachedPingComp = Theme.ui(cachedPingText);
            cachedPingPillW = Theme.textRenderer().width(cachedPingComp) + 12;
        }
        return cachedPingText;
    }

    private String formatCps(JayverClientState state) {
        int l = state.clicks().leftCps();
        int r = state.clicks().rightCps();
        if (l != cachedLmb || r != cachedRmb) {
            cachedLmb = l;
            cachedRmb = r;
            sb.setLength(0);
            sb.append(l).append(" | ").append(r);
            cachedCpsText = sb.toString();
            cachedCpsComp = Theme.ui(cachedCpsText);
            cachedCpsPillW = Theme.textRenderer().width(cachedCpsComp) + 12;
        }
        return cachedCpsText;
    }

    private String formatCombo(int combo) {
        if (combo != cachedCombo) {
            cachedCombo = combo;
            cachedComboText = combo + " Combo";
            cachedComboComp = Theme.ui(cachedComboText);
            cachedComboPillW = Theme.textRenderer().width(cachedComboComp) + 12;
        }
        return cachedComboText;
    }

    private String formatReach(double blocks) {
        int centi = (int) Math.round(blocks * 100.0);
        if (centi != cachedReachCenti) {
            cachedReachCenti = centi;
            int whole = centi / 100;
            int frac = Math.abs(centi % 100);
            sb.setLength(0);
            sb.append(whole).append('.');
            if (frac < 10) sb.append('0');
            sb.append(frac).append(" blocks");
            cachedReachText = sb.toString();
            cachedReachComp = Theme.ui(cachedReachText);
            cachedReachPillW = Theme.textRenderer().width(cachedReachComp) + 12;
        }
        return cachedReachText;
    }

    private String syncClockComp() {
        String text = cache.clockText;
        if (!text.equals(lastCachedClockText)) {
            lastCachedClockText = text;
            cachedClockComp = Theme.ui(text);
            cachedClockPillW = Theme.textRenderer().width(cachedClockComp) + 12;
        }
        return text;
    }

    // ------------------------------------------------------------------
    // Unified widget rendering
    // ------------------------------------------------------------------

    private void drawSingleLine(GuiGraphicsExtractor context, HudWidget widget, int screenW, int screenH,
                                String text, Component uiComp, int pillWidth,
                                boolean nativeStyle, float glassOpacity) {
        float scale = (float) widget.scale();
        var matrices = context.pose();
        matrices.pushMatrix();
        matrices.translate(widget.pixelX(screenW), widget.pixelY(screenH));
        matrices.scale(scale, scale);

        if (nativeStyle) {
            context.text(Theme.textRenderer(), text, 0, 0, 0xFFFFFFFF, true);
        } else {
            JayverFx.hudGlass(context, 0, 0, pillWidth, 14, glassOpacity);
            Theme.ui(context, uiComp, 6, 3, Theme.TEXT_PRIMARY);
        }
        matrices.popMatrix();
    }

    private void drawKeystrokes(GuiGraphicsExtractor context, HudWidget widget, int screenW, int screenH,
                                Minecraft client, boolean showCps, boolean nativeStyle,
                                float glassOpacity, boolean preview) {
        boolean hasOpts = client != null && client.options != null;
        boolean w = preview ? false : (hasOpts && client.options.keyUp.isDown());
        boolean a = preview ? false : (hasOpts && client.options.keyLeft.isDown());
        boolean s = preview ? false : (hasOpts && client.options.keyDown.isDown());
        boolean d = preview ? false : (hasOpts && client.options.keyRight.isDown());
        boolean lmb = preview ? false : (hasOpts && client.options.keyAttack.isDown());
        boolean rmb = preview ? false : (hasOpts && client.options.keyUse.isDown());
        boolean space = preview ? false : (hasOpts && client.options.keyJump.isDown());

        // Smooth exponential fade instead of binary snap.
        float factor = (float) (1.0 - Math.exp(-frameDt / KEY_TAU_SEC));
        keyAnim[0] += ((w ? 1.0f : 0.0f) - keyAnim[0]) * factor;
        keyAnim[1] += ((a ? 1.0f : 0.0f) - keyAnim[1]) * factor;
        keyAnim[2] += ((s ? 1.0f : 0.0f) - keyAnim[2]) * factor;
        keyAnim[3] += ((d ? 1.0f : 0.0f) - keyAnim[3]) * factor;
        keyAnim[4] += ((lmb ? 1.0f : 0.0f) - keyAnim[4]) * factor;
        keyAnim[5] += ((rmb ? 1.0f : 0.0f) - keyAnim[5]) * factor;
        keyAnim[6] += ((space ? 1.0f : 0.0f) - keyAnim[6]) * factor;

        float scale = (float) widget.scale();
        var matrices = context.pose();
        matrices.pushMatrix();
        matrices.translate(widget.pixelX(screenW), widget.pixelY(screenH));
        matrices.scale(scale, scale);

        int col2 = KEY_PAD + KEY_W + KEY_GAP;
        int col3 = KEY_PAD + 2 * (KEY_W + KEY_GAP);
        float baseAlpha = nativeStyle ? 0.56f : glassOpacity;

        wideKey(context, col2, KEY_PAD, KEY_W, KEY_H, "W", null, keyAnim[0], baseAlpha);
        wideKey(context, KEY_PAD, KEY_PAD + KEY_H + KEY_GAP, KEY_W, KEY_H, "A", null, keyAnim[1], baseAlpha);
        wideKey(context, col2, KEY_PAD + KEY_H + KEY_GAP, KEY_W, KEY_H, "S", null, keyAnim[2], baseAlpha);
        wideKey(context, col3, KEY_PAD + KEY_H + KEY_GAP, KEY_W, KEY_H, "D", null, keyAnim[3], baseAlpha);

        int row3 = KEY_PAD + 2 * (KEY_H + KEY_GAP);
        int mbH = showCps ? 18 : 14;
        String lSub = showCps ? (preview ? "8 CPS" : cache.leftCpsText) : null;
        String rSub = showCps ? (preview ? "6 CPS" : cache.rightCpsText) : null;
        wideKey(context, KEY_PAD, row3, 31, mbH, "LMB", lSub, keyAnim[4], baseAlpha);
        wideKey(context, KEY_PAD + 33, row3, 31, mbH, "RMB", rSub, keyAnim[5], baseAlpha);

        int row4 = row3 + mbH + KEY_GAP;
        wideKey(context, KEY_PAD, row4, 64, 10, "", null, keyAnim[6], baseAlpha);
        int barColor = Ease.lerpColor(0xB8FFFFFF, 0xFF0C0F15, keyAnim[6]);
        context.fill(KEY_PAD + 18, row4 + 4, KEY_PAD + 46, row4 + 5, barColor);

        matrices.popMatrix();
    }

    private void wideKey(GuiGraphicsExtractor context, int x, int y, int w, int h,
                         String label, String sub, float pressT, float baseOpacity) {
        int baseFillA = Math.round(Math.max(0.18f, Math.min(0.92f, baseOpacity)) * 255.0f);
        int idleFill = (baseFillA << 24) | 0x0C0F15;
        int fill = Ease.lerpColor(idleFill, 0xE6F4F5F7, pressT);
        int topBorder = Ease.lerpColor(0x2BFFFFFF, 0x90FFFFFF, pressT);
        int botBorder = Ease.lerpColor(0x10FFFFFF, 0x55FFFFFF, pressT);
        JayverFx.hudGlassCustom(context, x, y, w, h, 3.0f, fill, topBorder, botBorder);

        if (label.isEmpty()) {
            return;
        }
        int fg = Ease.lerpColor(0xFFFFFFFF, 0xFF0C0F15, pressT);
        boolean shadow = pressT < 0.35f;
        Font font = Theme.textRenderer();
        if (sub != null) {
            context.text(font, label, x + (w - font.width(label)) / 2, y + 2, fg, shadow);
            int subColor = Ease.lerpColor(0xFFA8B0BF, 0xFF282E3A, pressT);
            int sw = font.width(sub);
            var m = context.pose();
            m.pushMatrix();
            m.translate(x + w * 0.5f, y + 11);
            m.scale(0.62f, 0.62f);
            context.text(font, sub, -sw / 2, 0, subColor, false);
            m.popMatrix();
        } else {
            context.text(font, label, x + (w - font.width(label)) / 2, y + (h - 7) / 2, fg, shadow);
        }
    }

    private void drawArmor(GuiGraphicsExtractor context, HudWidget widget, int screenW, int screenH,
                           boolean numericDur, boolean nativeStyle, float glassOpacity, boolean preview) {
        ItemStack[] slots = cache.armorSlots;
        boolean useSample = preview && cache.armorPresentCount == 0;
        if (useSample) {
            slots = ensurePreviewArmor();
            if (slots == null) {
                drawPreviewPlaceholder(context, widget, screenW, screenH, "Armor & Tools", nativeStyle, glassOpacity);
                return;
            }
        } else if (cache.armorPresentCount == 0) {
            return;
        }

        float scale = (float) widget.scale();
        var matrices = context.pose();
        matrices.pushMatrix();
        matrices.translate(widget.pixelX(screenW), widget.pixelY(screenH));
        matrices.scale(scale, scale);

        Font fonts = Theme.textRenderer();
        if (!nativeStyle) {
            int count = useSample ? slots.length : cache.armorPresentCount;
            JayverFx.hudGlass(context, -3, -2, count * 22 + 2, numericDur ? 27 : 22, glassOpacity);
        }

        int col = 0;
        for (int i = 0; i < slots.length; i++) {
            ItemStack stack = slots[i];
            if (stack == null || stack.isEmpty()) continue;
            int x = col * 22;
            context.item(stack, x, 0);
            float ratio = useSample ? (i == 1 ? 0.72f : (i == 2 ? 0.45f : 0.88f)) : cache.armorRatio[i];
            int remain = useSample ? Math.round(ratio * 400) : cache.armorRemain[i];
            if (useSample || remain >= 0) {
                int barColor = ratio > 0.5f ? 0xFF4ADE80 : (ratio > 0.2f ? 0xFFFBBF24 : 0xFFF87171);
                if (numericDur) {
                    String num = useSample ? "312" : cache.armorDurStrings[i];
                    if (num != null) {
                        context.text(fonts, num, x + 8 - fonts.width(num) / 2, 16, barColor, true);
                    }
                } else {
                    int fillW = Math.max(1, Math.round(16 * ratio));
                    context.fill(x, 16, x + 16, 18, 0xCC0B0C10);
                    context.fill(x, 16, x + fillW, 18, barColor);
                }
            }
            col++;
        }
        matrices.popMatrix();
    }

    private void drawEffects(GuiGraphicsExtractor context, HudWidget widget, int screenW, int screenH,
                             boolean nativeStyle, float glassOpacity, boolean preview) {
        int count = cache.effectCount;
        String[] lines = cache.effectLines;
        int[] colors = cache.effectColors;
        if (count == 0) {
            if (!preview) return;
            count = PREVIEW_EFFECTS.length;
            lines = PREVIEW_EFFECTS;
            colors = PREVIEW_EFFECT_COLORS;
        }

        float scale = (float) widget.scale();
        var m = context.pose();
        Font font = Theme.textRenderer();
        m.pushMatrix();
        m.translate(widget.pixelX(screenW), widget.pixelY(screenH));
        m.scale(scale, scale);

        int y = 0;
        for (int i = 0; i < count; i++) {
            String line = lines[i];
            int color = colors[i];
            if (nativeStyle) {
                context.text(font, line, 0, y, color, true);
                y += 10;
            } else {
                JayverFx.hudGlass(context, 0, y, font.width(line) + 10, 12, glassOpacity);
                context.text(font, line, 5, y + 2, color, true);
                y += 14;
            }
        }
        m.popMatrix();
    }

    private void drawCooldowns(GuiGraphicsExtractor context, HudWidget widget, int screenW, int screenH,
                               boolean nativeStyle, float glassOpacity, boolean preview) {
        Font font = Theme.textRenderer();
        float scale = (float) widget.scale();
        var m = context.pose();

        if (cache.activeCooldownCount == 0 && !preview) {
            return;
        }
        m.pushMatrix();
        m.translate(widget.pixelX(screenW), widget.pixelY(screenH));
        m.scale(scale, scale);

        int y = 0;
        if (cache.activeCooldownCount == 0) {
            for (String sample : PREVIEW_COOLDOWNS) {
                if (!nativeStyle) {
                    JayverFx.hudGlass(context, 0, y, 88, 12, glassOpacity);
                    context.text(font, sample, 5, y + 2, 0xFFFBBF24, true);
                    y += 14;
                } else {
                    context.text(font, sample, 0, y, 0xFFFBBF24, true);
                    y += 11;
                }
            }
        } else {
            for (int i = 0; i < HudTickCache.COOLDOWN_COUNT; i++) {
                if (cache.cooldownPcts[i] <= 0.0f) continue;
                String text = cache.cooldownTexts[i];
                if (!nativeStyle) {
                    JayverFx.hudGlass(context, 0, y, 88, 12, glassOpacity);
                    context.text(font, text, 5, y + 2, 0xFFFBBF24, true);
                    y += 14;
                } else {
                    context.text(font, text, 0, y, 0xFFFBBF24, true);
                    y += 11;
                }
            }
        }
        m.popMatrix();
    }

    private void drawPvpItems(GuiGraphicsExtractor context, HudWidget widget, int screenW, int screenH,
                              JayverConfig.ClientSettings cfg, boolean nativeStyle,
                              float glassOpacity, boolean preview) {
        ItemStack[] probes = HudTickCache.pvpProbes();
        if (probes == null) {
            if (preview) {
                drawPreviewPlaceholder(context, widget, screenW, screenH, "PvP Items", nativeStyle, glassOpacity);
            }
            return;
        }
        float scale = (float) widget.scale();
        var m = context.pose();
        m.pushMatrix();
        m.translate(widget.pixelX(screenW), widget.pixelY(screenH));
        m.scale(scale, scale);

        int shown = 0;
        if (cfg.pvpItemsTotems) shown++;
        if (cfg.pvpItemsGapples) shown++;
        if (cfg.pvpItemsPearls) shown++;
        if (cfg.pvpItemsArrows) shown++;
        if (cfg.pvpItemsCrystals) shown++;
        if (!nativeStyle && shown > 0) {
            JayverFx.hudGlass(context, -3, -2, shown * 20 + 2, 20, glassOpacity);
        }

        int x = 0;
        x = drawItemCount(context, cfg.pvpItemsTotems, probes[0], preview ? 4 : cache.pvpCounts[0],
                preview ? PREVIEW_PVP_COUNTS[0] : cache.pvpCountStrings[0], x);
        x = drawItemCount(context, cfg.pvpItemsGapples, probes[1], preview ? 16 : cache.pvpCounts[1],
                preview ? PREVIEW_PVP_COUNTS[1] : cache.pvpCountStrings[1], x);
        x = drawItemCount(context, cfg.pvpItemsPearls, probes[2], preview ? 8 : cache.pvpCounts[2],
                preview ? PREVIEW_PVP_COUNTS[2] : cache.pvpCountStrings[2], x);
        x = drawItemCount(context, cfg.pvpItemsArrows, probes[3], preview ? 64 : cache.pvpCounts[3],
                preview ? PREVIEW_PVP_COUNTS[3] : cache.pvpCountStrings[3], x);
        drawItemCount(context, cfg.pvpItemsCrystals, probes[4], preview ? 32 : cache.pvpCounts[4],
                preview ? PREVIEW_PVP_COUNTS[4] : cache.pvpCountStrings[4], x);

        m.popMatrix();
    }

    private int drawItemCount(GuiGraphicsExtractor context, boolean enabled, ItemStack probe,
                              int count, String txt, int x) {
        if (!enabled) return x;
        context.item(probe, x, 0);
        Font font = Theme.textRenderer();
        context.text(font, txt, x + 17 - font.width(txt), 9, count == 0 ? 0xFFF87171 : 0xFFFFFFFF, true);
        return x + 20;
    }

    private void drawTargetHud(GuiGraphicsExtractor context, HudWidget widget, int screenW, int screenH,
                               Minecraft client, JayverClientState state, long nowMs,
                               boolean nativeStyle, float glassOpacity, boolean preview) {
        AbstractClientPlayer player = null;
        if (client != null && client.level != null) {
            int id = state.combat().activeTargetId(nowMs);
            if (id >= 0) {
                Entity target = client.level.getEntity(id);
                if (target instanceof AbstractClientPlayer p && !p.isInvisible()) {
                    player = p;
                }
            }
        }
        if (player == null && !preview) {
            lastTargetEntityId = -1;
            return;
        }

        int targetId = player != null ? player.getId() : -999;
        float maxHp = player != null ? Math.max(1.0f, player.getMaxHealth()) : 20.0f;
        float hp = player != null ? player.getHealth() : 14.5f;
        float abs = player != null ? player.getAbsorptionAmount() : 4.0f;
        float rawHpRatio = Math.max(0.0f, Math.min(1.0f, hp / maxHp));
        float rawAbsRatio = Math.max(0.0f, Math.min(1.0f, abs / maxHp));

        if (targetId != lastTargetEntityId) {
            lastTargetEntityId = targetId;
            targetHpRatio = rawHpRatio;
            targetLagRatio = rawHpRatio;
            targetAbsRatio = rawAbsRatio;
        } else {
            float hpFactor = (float) (1.0 - Math.exp(-frameDt / TARGET_HP_TAU_SEC));
            float lagFactor = (float) (1.0 - Math.exp(-frameDt / TARGET_LAG_TAU_SEC));
            targetHpRatio += (rawHpRatio - targetHpRatio) * hpFactor;
            targetAbsRatio += (rawAbsRatio - targetAbsRatio) * hpFactor;
            if (rawHpRatio < targetLagRatio) {
                targetLagRatio += (rawHpRatio - targetLagRatio) * lagFactor;
            } else {
                targetLagRatio = targetHpRatio;
            }
        }

        int hpTenths = Math.round((hp + abs) * 10.0f);
        boolean hasAbs = abs > 0.0f;
        if (hpTenths != cachedTargetHpTenths || hasAbs != cachedTargetHasAbs) {
            cachedTargetHpTenths = hpTenths;
            cachedTargetHasAbs = hasAbs;
            sb.setLength(0);
            sb.append(hpTenths / 10).append('.').append(Math.abs(hpTenths % 10)).append(" HP");
            cachedTargetHpText = sb.toString();
        }

        Font font = Theme.textRenderer();
        if (targetId != cachedTargetEntityIdForName) {
            cachedTargetEntityIdForName = targetId;
            cachedTargetName = player != null
                    ? font.plainSubstrByWidth(player.getName().getString(), 88)
                    : "Opponent";
        }

        int w = 128;
        int h = 36;
        float scale = (float) widget.scale();
        var m = context.pose();
        m.pushMatrix();
        m.translate(widget.pixelX(screenW), widget.pixelY(screenH));
        m.scale(scale, scale);

        // Unified rounded smoked-glass surface (replaces blocky Theme.bevelPanel).
        JayverFx.hudGlass(context, 0, 0, w, h, nativeStyle ? Math.max(0.62f, glassOpacity) : glassOpacity);

        var skin = player != null ? player.getSkin() : DefaultPlayerSkin.getDefaultSkin();
        PlayerFaceExtractor.extractRenderState(context, skin, 6, 6, 24);

        context.text(font, cachedTargetName, 35, 6, 0xFFFFFFFF, true);
        context.text(font, cachedTargetHpText, 35, 16, hasAbs ? 0xFFFBBF24 : 0xFFA8B0BF, true);

        int barX = 35;
        int barY = 26;
        int barW = 86;
        JayverFx.roundedFill(context, barX, barY, barW, 5, 2.0f, 0xAA06080C);
        int lagW = Math.round(barW * targetLagRatio);
        if (lagW > 1) {
            JayverFx.roundedFill(context, barX, barY, lagW, 5, 2.0f, 0x99F87171);
        }
        int fillW = Math.round(barW * targetHpRatio);
        if (fillW > 1) {
            int fillColor = targetHpRatio > 0.5f ? 0xFF34D399 : (targetHpRatio > 0.25f ? 0xFFFBBF24 : 0xFFF87171);
            JayverFx.roundedFill(context, barX, barY, fillW, 5, 2.0f, fillColor);
        }
        if (targetAbsRatio > 0.01f) {
            int absW = Math.max(2, Math.round(barW * targetAbsRatio));
            JayverFx.roundedFill(context, barX, barY, Math.min(barW, absW), 2, 1.0f, 0xCCFBBF24);
        }

        m.popMatrix();
    }

    private void drawStatusBadges(GuiGraphicsExtractor context, Minecraft client, JayverClientState state,
                                  int width, boolean nativeStyle, float glassOpacity) {
        Font fonts = Theme.textRenderer();
        int y = 26;
        if (state.toggleSprintModule().isEnabled() && client.player.isSprinting()) {
            y = drawBadge(context, fonts, "[Sprinting (Toggled)]", BADGE_SPRINT_COMP, width, y, nativeStyle, glassOpacity);
        }
        if (state.toggleSneakModule().isLatched()) {
            drawBadge(context, fonts, "[Sneaking (Toggled)]", BADGE_SNEAK_COMP, width, y, nativeStyle, glassOpacity);
        }
    }

    private int drawBadge(GuiGraphicsExtractor context, Font fonts, String badge, Component comp,
                          int width, int y, boolean nativeStyle, float glassOpacity) {
        if (nativeStyle) {
            int x = (width - fonts.width(badge)) / 2;
            context.text(fonts, badge, x, y, 0xFFFFFFFF, true);
            return y + 11;
        }
        int pillWidth = fonts.width(comp) + 12;
        int x = (width - pillWidth) / 2;
        JayverFx.hudGlass(context, x, y, pillWidth, 14, glassOpacity);
        Theme.ui(context, comp, x + 6, y + 3, Theme.TEXT_PRIMARY);
        return y + 17;
    }

    private void drawNotice(GuiGraphicsExtractor context, String notice, int width,
                            boolean nativeStyle, float glassOpacity) {
        Font fonts = Theme.textRenderer();
        if (nativeStyle) {
            context.text(fonts, notice, (width - fonts.width(notice)) / 2, 8, 0xFFFBBF24, true);
            return;
        }
        if (!notice.equals(lastNoticeText)) {
            lastNoticeText = notice;
            lastNoticeComp = Theme.ui(notice);
            lastNoticeWidth = fonts.width(lastNoticeComp) + 16;
        }
        int x = (width - lastNoticeWidth) / 2;
        JayverFx.hudGlass(context, x, 6, lastNoticeWidth, 16, glassOpacity);
        Theme.ui(context, lastNoticeComp, x + 8, 10, Theme.TEXT_PRIMARY);
    }

    private void drawPreviewPlaceholder(GuiGraphicsExtractor context, HudWidget widget, int screenW, int screenH,
                                        String label, boolean nativeStyle, float glassOpacity) {
        Font font = Theme.textRenderer();
        float scale = (float) widget.scale();
        var m = context.pose();
        m.pushMatrix();
        m.translate(widget.pixelX(screenW), widget.pixelY(screenH));
        m.scale(scale, scale);
        if (nativeStyle) {
            context.text(font, label, 0, 2, Theme.TEXT_MUTED, true);
        } else {
            JayverFx.hudGlass(context, 0, 0, font.width(label) + 12, 14, glassOpacity);
            context.text(font, label, 6, 3, Theme.TEXT_MUTED, true);
        }
        m.popMatrix();
    }

    private static ItemStack[] ensurePreviewArmor() {
        if (previewArmor != null) {
            return previewArmor;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null
                || !HudTickCache.areItemComponentsBound(Items.NETHERITE_SWORD)
                || !HudTickCache.areItemComponentsBound(Items.DIAMOND_HELMET)
                || !HudTickCache.areItemComponentsBound(Items.DIAMOND_CHESTPLATE)
                || !HudTickCache.areItemComponentsBound(Items.DIAMOND_LEGGINGS)
                || !HudTickCache.areItemComponentsBound(Items.DIAMOND_BOOTS)) {
            return null;
        }
        try {
            previewArmor = new ItemStack[]{
                    new ItemStack(Items.NETHERITE_SWORD),
                    new ItemStack(Items.DIAMOND_HELMET),
                    new ItemStack(Items.DIAMOND_CHESTPLATE),
                    new ItemStack(Items.DIAMOND_LEGGINGS),
                    new ItemStack(Items.DIAMOND_BOOTS)
            };
            return previewArmor;
        } catch (NullPointerException | IllegalStateException ignored) {
            return null;
        }
    }
}
