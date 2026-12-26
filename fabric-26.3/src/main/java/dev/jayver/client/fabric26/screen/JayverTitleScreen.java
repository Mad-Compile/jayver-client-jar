package dev.jayver.client.fabric26.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.realmsclient.RealmsMainScreen;
import dev.jayver.client.core.ui.Ease;
import dev.jayver.client.core.ui.MotionState;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.Theme;
import dev.jayver.client.fabric26.ui.JayverDisplaySpace;
import dev.jayver.client.fabric26.ui.JayverFx;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * FastClient-inspired quiet-luxury title screen (MC 26.3):
 * <ul>
 *   <li>Zero-hitch async {@link JvfBackgroundPlayer}: static backdrop appears
 *       immediately on frame 0 and crossfades seamlessly once frame 0 of
 *       {@code title_bg.jvf} is ready.</li>
 *   <li>Skips expensive full-screen {@code extractBlurredBackground} on top of
 *       the live animated video (applies low-cost darkened scrim + vignette
 *       instead), keeping native GPU blur solely for static backdrops.</li>
 *   <li>Zero per-frame {@code Hit}, lambda, or {@code Component} allocations:
 *       layout bounds, cached text widths, and button slots rebuild only when
 *       viewport dimensions or session state change.</li>
 *   <li>Strict Blaze3D / {@link GuiGraphicsExtractor} / Vulkan-safe path.</li>
 * </ul>
 */
public final class JayverTitleScreen extends Screen {

    private static final Identifier LOGO = Identifier.fromNamespaceAndPath("jayver", "textures/gui/logo_mark.png");
    private static final int MARK_SRC = 256;

    // Pre-allocated static Strings (zero per-frame Component/Style allocations via JayverText).
    private static final String BRAND_WORD_STR = "JAYVER CLIENT";
    private static final String CAPTION_STR =
            "Jayver Client " + JayverClientState.CLIENT_VERSION + " \u00b7 Fabric " + JayverClientState.MC_VERSION;
    private static final String LBL_SINGLEPLAYER = "Singleplayer";
    private static final String LBL_MULTIPLAYER = "Multiplayer";
    private static final String LBL_OPTIONS = "Options";
    private static final String LBL_REALMS = "Realms";
    private static final String LBL_MODULES = "Modules";
    private static final String LBL_QUIT = "Quit Game";
    private static final String LBL_PLAY = "PLAY";
    private static final String LBL_CLIENT_VERSION =
            "JAYVER CLIENT  " + JayverClientState.CLIENT_VERSION + "  /  FABRIC " + JayverClientState.MC_VERSION;
    private static final String LBL_ACCOUNT_SIGNED_IN = "Current profile";
    private static final String LBL_ACCOUNT_NOTE = "Manage accounts in Launcher.";

    private static final float UI_TEXT_SIZE = 14.0f;
    private static final float UI_ICON_SIZE = 17.5f;
    private static final float BRAND_SIZE = 20.0f;
    private static final float CAPTION_SIZE = 10.5f;
    private static final float SMALL_SIZE = 11.5f;

    private static final int ACCOUNT_TEXT = 0xFFF4F5F7;
    private static final int CAPTION_COLOR = 0x7AFFFFFF;
    private static final int BTN_TEXT = 0xFFE8EBF0;
    private static final int BTN_TEXT_HOVER = 0xFFFFFFFF;
    private static final int ICON_IDLE = 0xB8FFFFFF;
    private static final int ICON_HOVER = 0xFFFFFFFF;
    private static final int QUIT_IDLE = 0xFFC5CBD4;

    private static final double OPEN_FADE_TAU_SEC = 0.14;
    private static final double VIDEO_FADE_TAU_SEC = 0.22;

    private enum Action {
        NONE, MODS, HUD, ACCOUNT, LANG, SETTINGS,
        SINGLEPLAYER, MULTIPLAYER, OPTIONS, REALMS, QUIT
    }

    private static final class ButtonSlot {
        final String key;
        Action action;
        String icon;
        float iconW;
        String label;
        float labelW;
        boolean semi;
        int x, y, w, h;
        boolean active;
        float hoverT;
        float pressT;

        ButtonSlot(String key) {
            this.key = key;
        }

        boolean contains(double mx, double my) {
            return active && mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    // Fixed button slots — zero allocation per frame.
    private final ButtonSlot slotMods = new ButtonSlot("top:mods");
    private final ButtonSlot slotHud = new ButtonSlot("top:hud");
    private final ButtonSlot slotAccount = new ButtonSlot("top:account");
    private final ButtonSlot slotLang = new ButtonSlot("top:lang");
    private final ButtonSlot slotSettings = new ButtonSlot("top:settings");
    private final ButtonSlot slotSp = new ButtonSlot("btn:sp");
    private final ButtonSlot slotMp = new ButtonSlot("btn:mp");
    private final ButtonSlot slotOpt = new ButtonSlot("btn:opt");
    private final ButtonSlot slotFourth = new ButtonSlot("btn:fourth");
    private final ButtonSlot slotQuit = new ButtonSlot("btn:quit");
    private final ButtonSlot[] allSlots = {
            slotMods, slotHud, slotAccount, slotLang, slotSettings,
            slotSp, slotMp, slotOpt, slotFourth, slotQuit
    };
    private final ButtonSlot[] centerSlots = {slotSp, slotMp, slotOpt, slotFourth};
    private static final long CLICK_BEAT_NANOS = 45_000_000L;

    // Cached layout metrics.
    private float cachedMetricsScale = -1.0f;
    private float wBrand, wCaption, wSp, wMp, wOpt, wRealms, wMods, wQuit;
    private float wiPerson, wiGroup, wiSettings, wiCrown, wiGrid, wiTune, wiPublic, wiPower;

    private int lastLayoutW = -1;
    private int lastLayoutH = -1;
    private boolean lastOffline;
    private String lastUser;
    private String shownUserStr = "";
    private int headSize = 12;
    private int accountPadL = 5;
    private int accountHeadGap = 5;

    private int heroLogoX, heroLogoY, heroLogoSize;
    private int heroWordX;
    private float heroWordY, heroWordScale;
    private int capX, capY;
    private float capScale;
    private boolean compactLayout;
    private boolean railLayout;
    private int panelX, panelY, panelW, panelH;
    private int accountPopupX, accountPopupY, accountPopupW, accountPopupH = 58;
    private boolean accountOpen;

    // Motion & async video state.
    private JvfBackgroundPlayer jvfPlayer;
    private boolean jvfAttempted;
    private ButtonSlot pressedSlot;
    private long pressStartNs;
    private Action pendingAction = Action.NONE;
    private long pendingAtNs;
    private boolean dispatchScheduled;
    private int focusedCenterIdx = -1;
    private long lastFrameNs;
    private float openFade;
    private float videoFade;

    public JayverTitleScreen() {
        super(Component.literal("Jayver Client"));
    }

    private void clearPending() {
        pressedSlot = null;
        pendingAction = Action.NONE;
        dispatchScheduled = false;
    }

    @Override
    protected void init() {
        super.init();
        openFade = 0.0f;
        lastFrameNs = System.nanoTime();
        lastLayoutW = -1;
        accountOpen = false;
        clearPending();
        focusedCenterIdx = -1;
        if (minecraft == null) {
            return;
        }
        JayverBackgrounds.ensureDiscovered(minecraft.getResourceManager());
        ensureVideoPlayer();
    }

    private void ensureVideoPlayer() {
        if (minecraft == null || jvfPlayer != null || jvfAttempted) {
            return;
        }
        jvfAttempted = true;
        jvfPlayer = JvfBackgroundPlayer.open(
                minecraft.getResourceManager(),
                minecraft.getTextureManager(),
                JayverBackgrounds.ANIMATED_JVF,
                JayverBackgrounds.ANIMATED_TEX);
    }

    @Override
    public void removed() {
        clearPending();
        if (jvfPlayer != null) {
            jvfPlayer.close();
            jvfPlayer = null;
        }
        jvfAttempted = false;
        super.removed();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        ensureVideoPlayer();
        long nowNs = System.nanoTime();
        double dt = lastFrameNs == 0L ? 0.0 : Math.max(0.0, Math.min(0.25, (nowNs - lastFrameNs) / 1.0e9));
        lastFrameNs = nowNs;

        // Smooth exponential fade-in on screen open.
        openFade = approach(openFade, 1.0f, dt, OPEN_FADE_TAU_SEC);

        Identifier videoTex = null;
        if (jvfPlayer != null && !jvfPlayer.isFailed()) {
            boolean focused = minecraft == null || minecraft.isWindowActive();
            jvfPlayer.setPaused(!focused);
            videoTex = jvfPlayer.updateAndGetTexture();
        }

        if (videoTex != null) {
            videoFade = approach(videoFade, 1.0f, dt, VIDEO_FADE_TAU_SEC);
        } else {
            videoFade = 0.0f;
        }

        // Draw static backdrop immediately while video loads or fades in.
        boolean staticVisible = (videoTex == null || videoFade < 0.995f);
        if (staticVisible) {
            if (minecraft != null) {
                Identifier staticTex = JayverBackgrounds.activeStaticTexture(minecraft);
                int[] sz = JayverBackgrounds.textureSize(minecraft, staticTex);
                JayverBackgrounds.drawCover(context, staticTex, sz[0], sz[1], width, height);
            } else {
                extractPanorama(context, delta);
            }
            // Live GPU blur ONLY for static backdrop — never per-frame over animated JVF1 video.
            JayverClientState state = JayverClient26Mod.state();
            if (videoTex == null && (state == null || state.config().client.titleBackgroundBlur)) {
                context.nextStratum();
                extractBlurredBackground(context);
            }
        }

        if (videoTex != null && videoFade > 0.005f) {
            int alpha = Math.max(0, Math.min(255, Math.round(videoFade * 255.0f)));
            JayverBackgrounds.drawCover(context, videoTex, jvfPlayer.width(), jvfPlayer.height(),
                    width, height, (alpha << 24) | 0x00FFFFFF);
            // Low-cost darkened scrim so foreground buttons/text pop without per-frame full-screen blur.
            context.fill(0, 0, width, height, 0x6206080C);
        }

        JayverBackgrounds.drawVignetteAndScrim(context, width, height);
    }

    private static final float UI_TEXT_SCALE = 1.55f;
    private static final float UI_ICON_SCALE = 1.65f;
    private static final float UI_BTN_RADIUS = 10.0f;

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.extractRenderState(context, mouseX, mouseY, delta);
        ensureLayout();

        double dt = 1.0 / 60.0;
        long nowNs = System.nanoTime();
        if (slotUpdateNanos != 0L) {
            dt = Math.max(0.0, Math.min(0.25, (nowNs - slotUpdateNanos) / 1.0e9));
        }
        slotUpdateNanos = nowNs;

        int mx = JayverDisplaySpace.mouseX(mouseX);
        int my = JayverDisplaySpace.mouseY(mouseY);

        float fade = openFade;
        int fadeTextOffsetY = Math.round((1.0f - fade) * 8.0f);

        JayverDisplaySpace.begin(context);
        dev.jayver.client.fabric26.ui.JayverText.beginScale(JayverDisplaySpace.designScale());
        try {
            ensureLayout();
            drawButton(context, slotMods, mx, my, dt, fade, fadeTextOffsetY, false, false);
            drawButton(context, slotHud, mx, my, dt, fade, fadeTextOffsetY, false, false);
            drawAccountPill(context, mx, my, dt, fade, fadeTextOffsetY);
            drawButton(context, slotLang, mx, my, dt, fade, fadeTextOffsetY, false, false);
            drawButton(context, slotSettings, mx, my, dt, fade, fadeTextOffsetY, false, false);

            drawBrandHero(context, fade, fadeTextOffsetY);

            drawButton(context, slotSp, mx, my, dt, fade, fadeTextOffsetY, false, focusedCenterIdx == 0);
            drawButton(context, slotMp, mx, my, dt, fade, fadeTextOffsetY, false, focusedCenterIdx == 1);
            drawButton(context, slotOpt, mx, my, dt, fade, fadeTextOffsetY, false, focusedCenterIdx == 2);
            drawButton(context, slotFourth, mx, my, dt, fade, fadeTextOffsetY, false, focusedCenterIdx == 3);

            drawButton(context, slotQuit, mx, my, dt, fade, fadeTextOffsetY, true, false);
            int capColor = scaleAlpha(CAPTION_COLOR, fade);
            if ((capColor >>> 24) > 2) {
                dev.jayver.client.fabric26.ui.JayverText.drawVCentered(context,
                        dev.jayver.client.fabric26.ui.JayverText.MEDIUM,
                        CAPTION_STR, CAPTION_SIZE, capX, capY + fadeTextOffsetY - 4, 14, capColor);
            }
            if (accountOpen) {
                drawAccountDropdown(context, fade);
            }
        } finally {
            dev.jayver.client.fabric26.ui.JayverText.endScale();
            JayverDisplaySpace.end(context);
        }

        // Dispatch strictly after finishing render extraction via schedule() (next event-loop turn).
        if (pendingAction != Action.NONE && !dispatchScheduled && nowNs >= pendingAtNs) {
            schedulePendingDispatch();
        }
    }

    private void schedulePendingDispatch() {
        if (minecraft == null) {
            clearPending();
            return;
        }
        dispatchScheduled = true;
        minecraft.schedule(() -> {
            if (minecraft != null && minecraft.gui.screen() == this && pendingAction != Action.NONE) {
                Action target = pendingAction;
                clearPending();
                runAction(target);
            } else {
                clearPending();
            }
        });
    }

    private long slotUpdateNanos;

    private void drawAccountPill(GuiGraphicsExtractor context, int mouseX, int mouseY,
                                 double dt, float fade, int yOff) {
        boolean hover = slotAccount.contains(mouseX, mouseY) || accountOpen;
        slotAccount.hoverT = approach(slotAccount.hoverT, hover ? 1.0f : 0.0f, dt, MotionState.HOVER_TAU_SEC);
        slotAccount.pressT = approach(slotAccount.pressT, pressedSlot == slotAccount ? 1.0f : 0.0f,
                dt, MotionState.PRESS_TAU_SEC);
        int y = slotAccount.y + yOff;
        JayverFx.tactileButton(context, slotAccount.x, y, slotAccount.w, slotAccount.h,
                UI_BTN_RADIUS, slotAccount.hoverT, slotAccount.pressT, fade);
        JayverFx.pushPressTransform(context, slotAccount.x, y, slotAccount.w, slotAccount.h, slotAccount.pressT);
        if (fade > 0.15f) {
            PlayerAvatarCache.draw(context, minecraft,
                    slotAccount.x + accountPadL, y + (slotAccount.h - headSize) / 2, headSize);
        }
        int nameColor = scaleAlpha(Ease.lerpColor(
                Ease.lerpColor(ACCOUNT_TEXT, BTN_TEXT_HOVER, slotAccount.hoverT), 0xFFC5CCD8, slotAccount.pressT), fade);
        if ((nameColor >>> 24) > 2) {
            dev.jayver.client.fabric26.ui.JayverText.drawVCentered(context,
                    dev.jayver.client.fabric26.ui.JayverText.SEMIBOLD, shownUserStr, UI_TEXT_SIZE,
                    slotAccount.x + accountPadL + headSize + accountHeadGap, y, slotAccount.h, nameColor);
        }
        JayverFx.popPressTransform(context);
    }

    private void drawAccountDropdown(GuiGraphicsExtractor context, float fade) {
        JayverFx.shadow(context, accountPopupX, accountPopupY, accountPopupW, accountPopupH,
                12.0F, 14.0F, scaleAlpha(0x88000000, fade));
        JayverFx.card(context, accountPopupX, accountPopupY, accountPopupW, accountPopupH,
                12.0F, scaleAlpha(0xEE0B0D12, fade), scaleAlpha(0x2EFFFFFF, fade));
        JayverFx.topSpecular(context, accountPopupX, accountPopupY, accountPopupW, 12.0F,
                scaleAlpha(0x20FFFFFF, fade));
        dev.jayver.client.fabric26.ui.JayverText.drawVCentered(context,
                dev.jayver.client.fabric26.ui.JayverText.SEMIBOLD, shownUserStr, UI_TEXT_SIZE,
                accountPopupX + 18, accountPopupY + 12, 20, scaleAlpha(Theme.TEXT_PRIMARY, fade));
        dev.jayver.client.fabric26.ui.JayverText.drawVCentered(context,
                dev.jayver.client.fabric26.ui.JayverText.MEDIUM, LBL_ACCOUNT_SIGNED_IN, SMALL_SIZE,
                accountPopupX + 18, accountPopupY + 33, 18, scaleAlpha(Theme.TEXT_MUTED, fade));
        context.fill(accountPopupX + 18, accountPopupY + 58,
                accountPopupX + accountPopupW - 18, accountPopupY + 59, scaleAlpha(0x20FFFFFF, fade));
        dev.jayver.client.fabric26.ui.JayverText.drawVCentered(context,
                dev.jayver.client.fabric26.ui.JayverText.MEDIUM, LBL_ACCOUNT_NOTE, SMALL_SIZE,
                accountPopupX + 18, accountPopupY + 67, 20, scaleAlpha(Theme.TEXT_SECONDARY, fade));
    }

    private boolean accountPopupContains(double mouseX, double mouseY) {
        return mouseX >= accountPopupX && mouseX < accountPopupX + accountPopupW
                && mouseY >= accountPopupY && mouseY < accountPopupY + accountPopupH;
    }

    private void drawMenuPanel(GuiGraphicsExtractor context, float fade) {
        int panelFill = scaleAlpha(0xE9090B10, fade);
        int panelBorder = scaleAlpha(0x30FFFFFF, fade);
        JayverFx.shadow(context, panelX, panelY, panelW, panelH, 12.0F, 12.0F, scaleAlpha(0x88000000, fade));
        JayverFx.card(context, panelX, panelY, panelW, panelH, 10.0F, panelFill, panelBorder);
        dev.jayver.client.fabric26.ui.JayverText.drawVCentered(context,
                dev.jayver.client.fabric26.ui.JayverText.SEMIBOLD, LBL_PLAY, SMALL_SIZE,
                panelX + 22, panelY + 74, 14, scaleAlpha(0xFF8F98A5, fade));
        context.fill(panelX + 22, panelY + 94, panelX + panelW - 22, panelY + 95,
                scaleAlpha(0x24FFFFFF, fade));
        context.fill(panelX + 22, panelY + panelH - 66, panelX + panelW - 22,
                panelY + panelH - 65, scaleAlpha(0x20FFFFFF, fade));
        dev.jayver.client.fabric26.ui.JayverText.drawVCentered(context,
                dev.jayver.client.fabric26.ui.JayverText.MEDIUM, LBL_CLIENT_VERSION, SMALL_SIZE,
                panelX + 22, panelY + panelH - 30, 14, scaleAlpha(0xFF737B87, fade));
    }

    private void drawBrandHero(GuiGraphicsExtractor context, float fade, int yOff) {
        int logoTint = scaleAlpha(0xFFFFFFFF, fade);
        int wordTint = scaleAlpha(0xFFF8FAFC, fade);
        if ((logoTint >>> 24) <= 2) {
            return;
        }
        if (!dev.jayver.client.fabric26.ui.JayverLogoCache.draw(
                context, dev.jayver.client.fabric26.ui.JayverLogoCache.LOGO_MARK,
                heroLogoX, heroLogoY + yOff, heroLogoSize, logoTint)) {
            context.blit(RenderPipelines.GUI_TEXTURED, LOGO,
                    heroLogoX, heroLogoY + yOff, 0F, 0F, heroLogoSize, heroLogoSize,
                    MARK_SRC, MARK_SRC, MARK_SRC, MARK_SRC, logoTint);
        }
        dev.jayver.client.fabric26.ui.JayverText.drawVCentered(context,
                dev.jayver.client.fabric26.ui.JayverText.BOLD, BRAND_WORD_STR, BRAND_SIZE,
                heroWordX, heroWordY + yOff, BRAND_SIZE, wordTint);
    }

    private void drawButton(GuiGraphicsExtractor context, ButtonSlot slot, int mouseX, int mouseY,
                            double dt, float fade, int yOff, boolean mutedQuit, boolean kbFocused) {
        if (!slot.active) {
            return;
        }
        boolean hover = slot.contains(mouseX, mouseY) || kbFocused;
        slot.hoverT = approach(slot.hoverT, hover ? 1.0f : 0.0f, dt, MotionState.HOVER_TAU_SEC);
        slot.pressT = approach(slot.pressT, pressedSlot == slot ? 1.0f : 0.0f,
                dt, MotionState.PRESS_TAU_SEC);

        int y = slot.y + yOff;
        JayverFx.tactileButton(context, slot.x, y, slot.w, slot.h,
                UI_BTN_RADIUS, slot.hoverT, slot.pressT, fade);
        if (kbFocused && fade > 0.2f) {
            JayverFx.roundedGradientBorder(context, slot.x - 1, y - 1, slot.w + 2, slot.h + 2,
                    UI_BTN_RADIUS + 1.0f, 1, scaleAlpha(0x8834D399, fade), scaleAlpha(0x4434D399, fade));
        }

        int iconColor = scaleAlpha(Ease.lerpColor(
                Ease.lerpColor(ICON_IDLE, ICON_HOVER, slot.hoverT), 0xFFB0B8C8, slot.pressT), fade);
        if ((iconColor >>> 24) <= 2) {
            return;
        }
        JayverFx.pushPressTransform(context, slot.x, y, slot.w, slot.h, slot.pressT);
        if (slot.label == null) {
            dev.jayver.client.fabric26.ui.JayverText.iconCentered(context, slot.icon, UI_ICON_SIZE,
                    slot.x, y, slot.w, slot.h, iconColor);
            JayverFx.popPressTransform(context);
            return;
        }
        float gap = 10.0f;
        float contentW = slot.iconW + gap + slot.labelW;
        float startX = slot.x + Math.max(12.0f, (slot.w - contentW) * 0.5f);
        float iconBaseY = dev.jayver.client.fabric26.ui.JayverText.iconCenterBaselineY(UI_ICON_SIZE, y, slot.h);
        dev.jayver.client.fabric26.ui.JayverText.icon(context, slot.icon, startX, iconBaseY, UI_ICON_SIZE, iconColor);
        int textColor = scaleAlpha(Ease.lerpColor(
                Ease.lerpColor(mutedQuit ? QUIT_IDLE : BTN_TEXT, BTN_TEXT_HOVER, slot.hoverT),
                0xFFC5CCD8, slot.pressT), fade);
        int face = slot.semi
                ? dev.jayver.client.fabric26.ui.JayverText.SEMIBOLD
                : dev.jayver.client.fabric26.ui.JayverText.MEDIUM;
        dev.jayver.client.fabric26.ui.JayverText.drawVCentered(context, face, slot.label, UI_TEXT_SIZE,
                startX + slot.iconW + gap, y, slot.h, textColor);
        JayverFx.popPressTransform(context);
    }

    // ------------------------------------------------------------------
    // Cached layout calculation (rebuilt only on resize / scale / session change)
    // ------------------------------------------------------------------

    private void ensureWidthsCached(float scale) {
        if (Math.abs(scale - cachedMetricsScale) < 0.001f) {
            return;
        }
        cachedMetricsScale = scale;
        lastLayoutW = -1;
        wBrand = dev.jayver.client.fabric26.ui.JayverText.width(dev.jayver.client.fabric26.ui.JayverText.BOLD, BRAND_WORD_STR, BRAND_SIZE, scale);
        wCaption = dev.jayver.client.fabric26.ui.JayverText.width(dev.jayver.client.fabric26.ui.JayverText.MEDIUM, CAPTION_STR, CAPTION_SIZE, scale);
        wSp = dev.jayver.client.fabric26.ui.JayverText.width(dev.jayver.client.fabric26.ui.JayverText.SEMIBOLD, LBL_SINGLEPLAYER, UI_TEXT_SIZE, scale);
        wMp = dev.jayver.client.fabric26.ui.JayverText.width(dev.jayver.client.fabric26.ui.JayverText.SEMIBOLD, LBL_MULTIPLAYER, UI_TEXT_SIZE, scale);
        wOpt = dev.jayver.client.fabric26.ui.JayverText.width(dev.jayver.client.fabric26.ui.JayverText.SEMIBOLD, LBL_OPTIONS, UI_TEXT_SIZE, scale);
        wRealms = dev.jayver.client.fabric26.ui.JayverText.width(dev.jayver.client.fabric26.ui.JayverText.SEMIBOLD, LBL_REALMS, UI_TEXT_SIZE, scale);
        wMods = dev.jayver.client.fabric26.ui.JayverText.width(dev.jayver.client.fabric26.ui.JayverText.SEMIBOLD, LBL_MODULES, UI_TEXT_SIZE, scale);
        wQuit = dev.jayver.client.fabric26.ui.JayverText.width(dev.jayver.client.fabric26.ui.JayverText.MEDIUM, LBL_QUIT, UI_TEXT_SIZE, scale);

        wiPerson = dev.jayver.client.fabric26.ui.JayverText.width(dev.jayver.client.fabric26.ui.JayverText.ICONS, JayverFx.ICON_PERSON, UI_ICON_SIZE, scale);
        wiGroup = dev.jayver.client.fabric26.ui.JayverText.width(dev.jayver.client.fabric26.ui.JayverText.ICONS, JayverFx.ICON_GROUP, UI_ICON_SIZE, scale);
        wiSettings = dev.jayver.client.fabric26.ui.JayverText.width(dev.jayver.client.fabric26.ui.JayverText.ICONS, JayverFx.ICON_SETTINGS, UI_ICON_SIZE, scale);
        wiCrown = dev.jayver.client.fabric26.ui.JayverText.width(dev.jayver.client.fabric26.ui.JayverText.ICONS, JayverFx.ICON_CROWN, UI_ICON_SIZE, scale);
        wiGrid = dev.jayver.client.fabric26.ui.JayverText.width(dev.jayver.client.fabric26.ui.JayverText.ICONS, JayverFx.ICON_GRID, UI_ICON_SIZE, scale);
        wiTune = dev.jayver.client.fabric26.ui.JayverText.width(dev.jayver.client.fabric26.ui.JayverText.ICONS, JayverFx.ICON_TUNE, UI_ICON_SIZE, scale);
        wiPublic = dev.jayver.client.fabric26.ui.JayverText.width(dev.jayver.client.fabric26.ui.JayverText.ICONS, JayverFx.ICON_PUBLIC, UI_ICON_SIZE, scale);
        wiPower = dev.jayver.client.fabric26.ui.JayverText.width(dev.jayver.client.fabric26.ui.JayverText.ICONS, JayverFx.ICON_POWER, UI_ICON_SIZE, scale);
    }

    private void ensureLayout() {
        float scale = JayverDisplaySpace.designScale();
        ensureWidthsCached(scale);
        String rawUser = (minecraft != null && minecraft.getUser() != null) ? minecraft.getUser().getName() : "Player";
        String user = rawUser == null || rawUser.isBlank() ? "Player" : rawUser;
        boolean offline = isOfflineSession();

        int dw = JayverDisplaySpace.width();
        int dh = JayverDisplaySpace.height();
        if (dw == lastLayoutW && dh == lastLayoutH
                && offline == lastOffline && user.equals(lastUser)) {
            return;
        }
        lastLayoutW = dw;
        lastLayoutH = dh;
        lastOffline = offline;
        lastUser = user;
        railLayout = false;

        int margin = 26;
        int corner = 42;
        int topGap = 10;

        configure(slotMods, Action.MODS, JayverFx.ICON_GRID, wiGrid, null, 0, false,
                margin, margin, corner, corner);
        configure(slotHud, Action.HUD, JayverFx.ICON_TUNE, wiTune, null, 0, false,
                margin + corner + topGap, margin, corner, corner);

        int settingsX = dw - margin - corner;
        int langX = settingsX - topGap - corner;
        configure(slotSettings, Action.SETTINGS, JayverFx.ICON_SETTINGS, wiSettings, null, 0, false,
                settingsX, margin, corner, corner);
        configure(slotLang, Action.LANG, JayverFx.ICON_PUBLIC, wiPublic, null, 0, false,
                langX, margin, corner, corner);

        int leftEnd = slotHud.x + slotHud.w + 24;
        int maxPillW = Math.max(120, langX - topGap - leftEnd);
        headSize = 22;
        accountPadL = 11;
        accountHeadGap = 10;
        int padR = 16;
        float maxNameW = Math.max(36.0f, maxPillW - accountPadL - headSize - accountHeadGap - padR);
        shownUserStr = dev.jayver.client.fabric26.ui.JayverText.trim(
                dev.jayver.client.fabric26.ui.JayverText.SEMIBOLD, user, UI_TEXT_SIZE, maxNameW);
        int accW = accountPadL + headSize + accountHeadGap
                + Math.round(dev.jayver.client.fabric26.ui.JayverText.width(
                        dev.jayver.client.fabric26.ui.JayverText.SEMIBOLD, shownUserStr, UI_TEXT_SIZE, scale)) + padR;
        configure(slotAccount, Action.ACCOUNT, null, 0, shownUserStr, 0, false,
                langX - topGap - accW, margin, accW, corner);

        accountPopupW = 290;
        accountPopupH = 98;
        accountPopupX = Math.max(16, Math.min(dw - accountPopupW - 16,
                slotAccount.x + slotAccount.w - accountPopupW));
        accountPopupY = slotAccount.y + slotAccount.h + 10;

        heroLogoSize = 58;
        int brandGap = 12;
        int brandHeight = Math.round(BRAND_SIZE);
        int heroH = heroLogoSize + brandGap + brandHeight;

        int stackW = 316;
        int buttonH = 46;
        int buttonGap = 10;
        int halfW = (stackW - buttonGap) / 2;
        int rightHalfW = stackW - halfW - buttonGap;
        int stackH = buttonH * 3 + buttonGap * 2;
        int groupGap = 24;
        int groupH = heroH + groupGap + stackH;
        int groupTop = Math.max(margin + corner + 28, (dh - groupH) / 2 - 22);

        heroLogoX = (dw - heroLogoSize) / 2;
        heroLogoY = groupTop;
        heroWordX = (dw - Math.round(wBrand)) / 2;
        heroWordY = groupTop + heroLogoSize + brandGap;

        int stackX = (dw - stackW) / 2;
        int stackY = groupTop + heroH + groupGap;
        configure(slotSp, Action.SINGLEPLAYER, JayverFx.ICON_PERSON, wiPerson, LBL_SINGLEPLAYER, wSp, true,
                stackX, stackY, stackW, buttonH);
        configure(slotMp, Action.MULTIPLAYER, JayverFx.ICON_GROUP, wiGroup, LBL_MULTIPLAYER, wMp, true,
                stackX, stackY + buttonH + buttonGap, stackW, buttonH);
        int row3Y = stackY + (buttonH + buttonGap) * 2;
        configure(slotOpt, Action.OPTIONS, JayverFx.ICON_SETTINGS, wiSettings, LBL_OPTIONS, wOpt, true,
                stackX, row3Y, halfW, buttonH);
        if (offline) {
            configure(slotFourth, Action.MODS, JayverFx.ICON_GRID, wiGrid, LBL_MODULES, wMods, true,
                    stackX + halfW + buttonGap, row3Y, rightHalfW, buttonH);
        } else {
            configure(slotFourth, Action.REALMS, JayverFx.ICON_CROWN, wiCrown, LBL_REALMS, wRealms, true,
                    stackX + halfW + buttonGap, row3Y, rightHalfW, buttonH);
        }

        int quitW = 208;
        int quitH = 42;
        capX = (dw - Math.round(wCaption)) / 2;
        capY = dh - margin - 10;
        int quitY = capY - quitH - 16;
        configure(slotQuit, Action.QUIT, JayverFx.ICON_POWER, wiPower, LBL_QUIT, wQuit, false,
                (dw - quitW) / 2, quitY, quitW, quitH);
    }

    private static void configure(ButtonSlot slot, Action action, String icon, float iconW,
                                  String label, float labelW, boolean semi,
                                  int x, int y, int w, int h) {
        slot.action = action;
        slot.icon = icon;
        slot.iconW = iconW;
        slot.label = label;
        slot.labelW = labelW;
        slot.semi = semi;
        slot.x = x;
        slot.y = y;
        slot.w = w;
        slot.h = h;
        slot.active = true;
    }

    private void runAction(Action action) {
        if (minecraft == null) {
            return;
        }
        switch (action) {
            case MODS -> minecraft.gui.setScreen(new JayverOverlayScreen(JayverOverlayScreen.Section.MODS, this));
            case HUD -> minecraft.gui.setScreen(new JayverHudEditorScreen(this));
            case ACCOUNT -> accountOpen = !accountOpen;
            case LANG -> minecraft.gui.setScreen(
                    new LanguageSelectScreen(this, minecraft.options, minecraft.getLanguageManager()));
            case SETTINGS -> minecraft.gui.setScreen(new JayverOverlayScreen(JayverOverlayScreen.Section.SETTINGS, this));
            case SINGLEPLAYER -> minecraft.gui.setScreen(new SelectWorldScreen(this));
            case MULTIPLAYER -> minecraft.gui.setScreen(new JoinMultiplayerScreen(this));
            case OPTIONS -> minecraft.gui.setScreen(new OptionsScreen(this, minecraft.options));
            case REALMS -> minecraft.gui.setScreen(new RealmsMainScreen(this));
            case QUIT -> minecraft.stop();
            default -> {
            }
        }
    }

    private void triggerWithBeat(ButtonSlot slot, long elapsedNs) {
        if (pendingAction != Action.NONE || slot == null || !slot.active || slot.action == Action.NONE) {
            return;
        }
        JayverFx.playClick();
        if (slot.action == Action.ACCOUNT) {
            pressedSlot = null;
            runAction(Action.ACCOUNT);
            return;
        }
        long remainingNs = CLICK_BEAT_NANOS - Math.max(0L, elapsedNs);
        if (remainingNs <= 0L) {
            Action target = slot.action;
            clearPending();
            runAction(target);
        } else {
            pressedSlot = slot;
            pendingAction = slot.action;
            pendingAtNs = System.nanoTime() + remainingNs;
            dispatchScheduled = false;
        }
    }

    private boolean isOfflineSession() {
        if (minecraft == null || minecraft.getUser() == null) {
            return true;
        }
        String token = minecraft.getUser().getAccessToken();
        return token == null || token.isBlank() || token.length() < 16
                || "0".equals(token) || "null".equalsIgnoreCase(token) || "offline".equalsIgnoreCase(token);
    }

    private static float approach(float current, float target, double dt, double tauSec) {
        if (dt <= 0.0 || tauSec <= 0.0) {
            return current;
        }
        float factor = (float) (1.0 - Math.exp(-dt / tauSec));
        float next = current + (target - current) * factor;
        return Math.abs(target - next) < 0.001f ? target : next;
    }

    private static int scaleAlpha(int argb, float mul) {
        int a = Math.round(((argb >>> 24) & 0xFF) * Math.max(0.0f, Math.min(1.0f, mul)));
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        if (pendingAction != Action.NONE) {
            return true;
        }
        focusedCenterIdx = -1;
        double mx = JayverDisplaySpace.mouseX(event.x());
        double my = JayverDisplaySpace.mouseY(event.y());
        if (accountOpen) {
            if (accountPopupContains(mx, my)) {
                return true;
            }
            if (!slotAccount.contains(mx, my)) {
                accountOpen = false;
                return true;
            }
        }
        for (int i = allSlots.length - 1; i >= 0; i--) {
            ButtonSlot slot = allSlots[i];
            if (slot.contains(mx, my)) {
                pressedSlot = slot;
                pressStartNs = System.nanoTime();
                slot.pressT = Math.max(slot.pressT, 0.85f);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (pendingAction != Action.NONE) {
            return true;
        }
        if (accountOpen && event.isEscape()) {
            accountOpen = false;
            return true;
        }
        if (!accountOpen && event.key() == InputConstants.KEY_TAB) {
            int n = centerSlots.length;
            for (int step = 1; step <= n; step++) {
                int candidate = (focusedCenterIdx + step) % n;
                if (centerSlots[candidate].active) {
                    focusedCenterIdx = candidate;
                    return true;
                }
            }
            focusedCenterIdx = -1;
            return false;
        }
        if (!accountOpen && focusedCenterIdx >= 0 && focusedCenterIdx < centerSlots.length
                && (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_SPACE)) {
            ButtonSlot target = centerSlots[focusedCenterIdx];
            if (!target.active) {
                return false;
            }
            pressStartNs = System.nanoTime();
            target.pressT = Math.max(target.pressT, 0.85f);
            triggerWithBeat(target, 0L);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            if (pendingAction != Action.NONE) {
                return true;
            }
            ButtonSlot slot = pressedSlot;
            if (slot != null) {
                double mx = JayverDisplaySpace.mouseX(event.x());
                double my = JayverDisplaySpace.mouseY(event.y());
                if (slot.contains(mx, my)) {
                    triggerWithBeat(slot, System.nanoTime() - pressStartNs);
                } else {
                    pressedSlot = null;
                }
                return true;
            }
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
