package dev.jayver.client.fabric26.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.realmsclient.RealmsMainScreen;
import dev.jayver.client.core.ui.Ease;
import dev.jayver.client.core.ui.MotionState;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.Theme;
import dev.jayver.client.fabric26.ui.JayverFx;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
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

    // Pre-allocated static Components (zero per-frame allocations).
    private static final Component BRAND_WORD = Theme.uiSemi("JAYVER CLIENT");
    private static final Component CAPTION_COMP = Theme.ui(
            "Jayver Client " + JayverClientState.CLIENT_VERSION + " \u00b7 Fabric " + JayverClientState.MC_VERSION);
    private static final Component LBL_SINGLEPLAYER = Theme.uiSemi("Singleplayer");
    private static final Component LBL_MULTIPLAYER = Theme.uiSemi("Multiplayer");
    private static final Component LBL_OPTIONS = Theme.uiSemi("Options");
    private static final Component LBL_REALMS = Theme.uiSemi("Realms");
    private static final Component LBL_MODULES = Theme.uiSemi("Modules");
    private static final Component LBL_MODULES_TOP = Theme.ui("Modules");
    private static final Component LBL_HUD_TOP = Theme.ui("HUD Editor");
    private static final Component LBL_QUIT = Theme.ui("Quit Game");

    private static final Component IC_PERSON = JayverFx.iconComponent(JayverFx.ICON_PERSON);
    private static final Component IC_GROUP = JayverFx.iconComponent(JayverFx.ICON_GROUP);
    private static final Component IC_SETTINGS = JayverFx.iconComponent(JayverFx.ICON_SETTINGS);
    private static final Component IC_CROWN = JayverFx.iconComponent(JayverFx.ICON_CROWN);
    private static final Component IC_GRID = JayverFx.iconComponent(JayverFx.ICON_GRID);
    private static final Component IC_TUNE = JayverFx.iconComponent(JayverFx.ICON_TUNE);
    private static final Component IC_PUBLIC = JayverFx.iconComponent(JayverFx.ICON_PUBLIC);
    private static final Component IC_POWER = JayverFx.iconComponent(JayverFx.ICON_POWER);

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
        Component icon;
        int iconW;
        Component label;
        int labelW;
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
            slotMods, slotHud, slotLang, slotSettings,
            slotSp, slotMp, slotOpt, slotFourth, slotQuit
    };

    // Cached layout metrics.
    private boolean widthsCached;
    private int wBrand, wCaption, wSp, wMp, wOpt, wRealms, wMods, wModsTop, wHudTop, wQuit;
    private int wiPerson, wiGroup, wiSettings, wiCrown, wiGrid, wiTune, wiPublic, wiPower;

    private int lastLayoutW = -1;
    private int lastLayoutH = -1;
    private boolean lastOffline;
    private String lastUser;
    private Component shownUserComp = Component.empty();
    private int headSize = 12;
    private int accountPadL = 5;
    private int accountHeadGap = 5;

    private int heroLogoX, heroLogoY, heroLogoSize;
    private int heroWordX;
    private float heroWordY, heroWordScale;
    private int capX, capY;
    private float capScale;
    private int railWidth;
    private boolean railLayout;

    // Motion & async video state.
    private JvfBackgroundPlayer jvfPlayer;
    private boolean jvfAttempted;
    private Action pressedAction = Action.NONE;
    private long lastFrameNs;
    private float openFade;
    private float videoFade;

    public JayverTitleScreen() {
        super(Component.literal("Jayver Client"));
    }

    @Override
    protected void init() {
        super.init();
        openFade = 0.0f;
        lastFrameNs = System.nanoTime();
        lastLayoutW = -1;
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

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.extractRenderState(context, mouseX, mouseY, delta);
        ensureLayout();

        // Advance per-button exponential hover/press smoothing using the same frame dt.
        double dt = 1.0 / 60.0;
        long nowNs = System.nanoTime();
        if (slotUpdateNanos != 0L) {
            dt = Math.max(0.0, Math.min(0.25, (nowNs - slotUpdateNanos) / 1.0e9));
        }
        slotUpdateNanos = nowNs;

        float fade = openFade;
        int fadeTextOffsetY = Math.round((1.0f - fade) * 4.0f);

        // A restrained left rail gives the title screen a deliberate hierarchy
        // while keeping the world artwork open on the right.
        if (railLayout) {
            context.fill(0, 0, railWidth, height, scaleAlpha(0xE0090B0F, fade));
            context.fill(railWidth - 1, 0, railWidth, height, scaleAlpha(0x30FFFFFF, fade));
        }

        // Top bar (Modules, HUD Editor | Account, Language, Settings).
        drawButton(context, slotMods, mouseX, mouseY, dt, fade, fadeTextOffsetY, false);
        drawButton(context, slotHud, mouseX, mouseY, dt, fade, fadeTextOffsetY, false);
        drawAccountPill(context, mouseX, mouseY, dt, fade, fadeTextOffsetY);
        drawButton(context, slotLang, mouseX, mouseY, dt, fade, fadeTextOffsetY, false);
        drawButton(context, slotSettings, mouseX, mouseY, dt, fade, fadeTextOffsetY, false);

        // Centered brand hero.
        drawBrandHero(context, fade, fadeTextOffsetY);

        // Primary action stack.
        drawButton(context, slotSp, mouseX, mouseY, dt, fade, fadeTextOffsetY, false);
        drawButton(context, slotMp, mouseX, mouseY, dt, fade, fadeTextOffsetY, false);
        drawButton(context, slotOpt, mouseX, mouseY, dt, fade, fadeTextOffsetY, false);
        drawButton(context, slotFourth, mouseX, mouseY, dt, fade, fadeTextOffsetY, false);

        // Minimal bottom footer.
        drawButton(context, slotQuit, mouseX, mouseY, dt, fade, fadeTextOffsetY, true);
        int capColor = scaleAlpha(CAPTION_COLOR, fade);
        if ((capColor >>> 24) > 2) {
            var matrices = context.pose();
            matrices.pushMatrix();
            matrices.translate((float) capX, (float) (capY + fadeTextOffsetY));
            matrices.scale(capScale, capScale);
            Theme.ui(context, CAPTION_COMP, 0, 0, capColor);
            matrices.popMatrix();
        }
    }

    private long slotUpdateNanos;

    private void drawAccountPill(GuiGraphicsExtractor context, int mouseX, int mouseY,
                                 double dt, float fade, int yOff) {
        boolean hover = slotAccount.contains(mouseX, mouseY);
        slotAccount.hoverT = approach(slotAccount.hoverT, hover ? 1.0f : 0.0f, dt, MotionState.HOVER_TAU_SEC);
        slotAccount.pressT = approach(slotAccount.pressT, pressedAction == Action.ACCOUNT ? 1.0f : 0.0f,
                dt, MotionState.PRESS_TAU_SEC);
        int y = slotAccount.y + yOff;
        JayverFx.tactileButton(context, slotAccount.x, y, slotAccount.w, slotAccount.h,
                5.5f, slotAccount.hoverT, slotAccount.pressT, fade);
        if (fade > 0.15f) {
            PlayerAvatarCache.draw(context, minecraft,
                    slotAccount.x + accountPadL, y + (slotAccount.h - headSize) / 2, headSize);
        }
        int nameColor = scaleAlpha(Ease.lerpColor(ACCOUNT_TEXT, BTN_TEXT_HOVER, slotAccount.hoverT), fade);
        if ((nameColor >>> 24) > 2) {
            Theme.ui(context, shownUserComp,
                    slotAccount.x + accountPadL + headSize + accountHeadGap,
                    y + (slotAccount.h - 8) / 2, nameColor);
        }
    }

    private void drawBrandHero(GuiGraphicsExtractor context, float fade, int yOff) {
        int logoTint = scaleAlpha(0xFFFFFFFF, fade);
        int wordTint = scaleAlpha(0xFFF8FAFC, fade);
        if ((logoTint >>> 24) <= 2) {
            return;
        }
        context.blit(RenderPipelines.GUI_TEXTURED, LOGO,
                heroLogoX, heroLogoY + yOff, 0F, 0F, heroLogoSize, heroLogoSize,
                MARK_SRC, MARK_SRC, MARK_SRC, MARK_SRC, logoTint);
        var matrices = context.pose();
        matrices.pushMatrix();
        matrices.translate((float) heroWordX, heroWordY + yOff);
        matrices.scale(heroWordScale, heroWordScale);
        Theme.uiSemi(context, BRAND_WORD, 0, 0, wordTint);
        matrices.popMatrix();
    }

    private void drawButton(GuiGraphicsExtractor context, ButtonSlot slot, int mouseX, int mouseY,
                            double dt, float fade, int yOff, boolean mutedQuit) {
        if (!slot.active) {
            return;
        }
        boolean hover = slot.contains(mouseX, mouseY);
        slot.hoverT = approach(slot.hoverT, hover ? 1.0f : 0.0f, dt, MotionState.HOVER_TAU_SEC);
        slot.pressT = approach(slot.pressT, pressedAction == slot.action ? 1.0f : 0.0f,
                dt, MotionState.PRESS_TAU_SEC);

        int y = slot.y + yOff;
        JayverFx.tactileButton(context, slot.x, y, slot.w, slot.h,
                5.5f, slot.hoverT, slot.pressT, fade);

        int iconColor = scaleAlpha(Ease.lerpColor(ICON_IDLE, ICON_HOVER, slot.hoverT), fade);
        if ((iconColor >>> 24) <= 2) {
            return;
        }
        int ty = y + (slot.h - 8) / 2;
        if (slot.label == null) {
            JayverFx.iconCentered(context, slot.icon, slot.iconW, slot.x, y, slot.w, slot.h, iconColor);
            return;
        }
        int gap = slot.h >= 22 ? 6 : 5;
        int contentW = slot.iconW + gap + slot.labelW;
        int startX = slot.x + (slot.w - contentW) / 2;
        JayverFx.icon(context, slot.icon, startX, ty, iconColor);
        int textColor = scaleAlpha(Ease.lerpColor(mutedQuit ? QUIT_IDLE : BTN_TEXT, BTN_TEXT_HOVER, slot.hoverT), fade);
        if (slot.semi) {
            Theme.uiSemi(context, slot.label, startX + slot.iconW + gap, ty, textColor);
        } else {
            Theme.ui(context, slot.label, startX + slot.iconW + gap, ty, textColor);
        }
    }

    // ------------------------------------------------------------------
    // Cached layout calculation (rebuilt only on resize / session change)
    // ------------------------------------------------------------------

    private void ensureWidthsCached() {
        if (widthsCached) {
            return;
        }
        widthsCached = true;
        Font font = Theme.textRenderer();
        wBrand = font.width(BRAND_WORD);
        wCaption = font.width(CAPTION_COMP);
        wSp = font.width(LBL_SINGLEPLAYER);
        wMp = font.width(LBL_MULTIPLAYER);
        wOpt = font.width(LBL_OPTIONS);
        wRealms = font.width(LBL_REALMS);
        wMods = font.width(LBL_MODULES);
        wModsTop = font.width(LBL_MODULES_TOP);
        wHudTop = font.width(LBL_HUD_TOP);
        wQuit = font.width(LBL_QUIT);

        wiPerson = font.width(IC_PERSON);
        wiGroup = font.width(IC_GROUP);
        wiSettings = font.width(IC_SETTINGS);
        wiCrown = font.width(IC_CROWN);
        wiGrid = font.width(IC_GRID);
        wiTune = font.width(IC_TUNE);
        wiPublic = font.width(IC_PUBLIC);
        wiPower = font.width(IC_POWER);
    }

    private void ensureLayout() {
        ensureWidthsCached();
        String rawUser = (minecraft != null && minecraft.getUser() != null) ? minecraft.getUser().getName() : "Player";
        String user = rawUser == null || rawUser.isBlank() ? "Player" : rawUser;
        boolean offline = isOfflineSession();

        if (width == lastLayoutW && height == lastLayoutH
                && offline == lastOffline && user.equals(lastUser)) {
            return;
        }
        lastLayoutW = width;
        lastLayoutH = height;
        lastOffline = offline;
        lastUser = user;

        boolean ultraTight = height < 210;
        boolean tight = height < 280;
        int margin = ultraTight ? 8 : Math.max(10, Math.min(18, width / 46));
        int corner = ultraTight ? 19 : 21;
        int topGap = 5;
        boolean showTopLabels = width >= 380;

        // Top-left quick-launch pills (Modules, HUD Editor).
        int modsW = showTopLabels ? (8 + wiGrid + 5 + wModsTop + 9) : corner;
        configure(slotMods, Action.MODS, IC_GRID, wiGrid,
                showTopLabels ? LBL_MODULES_TOP : null, showTopLabels ? wModsTop : 0, false,
                margin, margin, modsW, corner);

        int hudW = showTopLabels ? (8 + wiTune + 5 + wHudTop + 9) : corner;
        configure(slotHud, Action.HUD, IC_TUNE, wiTune,
                showTopLabels ? LBL_HUD_TOP : null, showTopLabels ? wHudTop : 0, false,
                margin + modsW + topGap, margin, hudW, corner);

        // Top-right controls (Language, Settings) + Account pill.
        int settingsX = width - margin - corner;
        int langX = settingsX - topGap - corner;
        configure(slotSettings, Action.SETTINGS, IC_SETTINGS, wiSettings, null, 0, false,
                settingsX, margin, corner, corner);
        configure(slotLang, Action.LANG, IC_PUBLIC, wiPublic, null, 0, false,
                langX, margin, corner, corner);

        int leftEnd = slotHud.x + slotHud.w + 8;
        int maxPillW = Math.max(56, langX - topGap - leftEnd);
        headSize = corner >= 20 ? 12 : 10;
        accountPadL = 5;
        accountHeadGap = 5;
        int padR = 8;
        int maxTextW = Math.max(16, maxPillW - accountPadL - headSize - accountHeadGap - padR);
        String trimmedUser = trimUi(user, maxTextW);
        shownUserComp = Theme.ui(trimmedUser);
        int accW = accountPadL + headSize + accountHeadGap + Theme.textRenderer().width(shownUserComp) + padR;
        configure(slotAccount, Action.ACCOUNT, null, 0, shownUserComp, 0, false,
                langX - topGap - accW, margin, accW, corner);

        // Desktop composition: a compact left rail carries the brand and
        // primary navigation; the right side remains dedicated to the world art.
        railLayout = width >= 600 && height >= 300;
        railWidth = railLayout ? Math.min(width - 220, Math.max(300, Math.round(width * 0.405F))) : 0;

        int pillH = railLayout ? 36 : (ultraTight ? 20 : 23);
        int pillGap = railLayout ? 8 : (ultraTight ? 4 : 6);
        int stackW = railLayout
                ? Math.min(286, Math.max(210, railWidth - (margin + 24) - 24))
                : Math.min(208, Math.max(156, width - 28));
        int halfGap = railLayout ? 8 : (ultraTight ? 4 : 6);
        int halfW = (stackW - halfGap) / 2;

        heroLogoSize = railLayout ? 30 : (ultraTight ? 18 : (tight ? 21 : 25));
        int brandTextGap = railLayout ? 10 : (ultraTight ? 6 : 8);
        heroWordScale = railLayout ? 1.58F : (ultraTight ? 1.12F : (tight ? 1.26F : 1.42F));
        int heroH = Math.max(heroLogoSize, Math.round(9 * heroWordScale));
        int heroToStack = railLayout ? 27 : (ultraTight ? 10 : (tight ? 16 : 22));
        int stackH = pillH * 2 + pillGap * 2 + (railLayout ? pillH : pillH);
        int groupH = heroH + heroToStack + stackH;

        int quitH = railLayout ? 30 : (ultraTight ? 18 : 21);
        capScale = railLayout ? 0.82F : (ultraTight ? 0.72F : 0.78F);
        int bottomCaptionH = 11;
        int topLimit = margin + corner + (ultraTight ? 6 : 14);
        int bottomLimit = height - margin - quitH - bottomCaptionH - (ultraTight ? 8 : 14);
        int groupTop = railLayout
                ? Math.max(topLimit + 42, Math.min(bottomLimit - groupH, (height - groupH) / 2 - 2))
                : Math.max(topLimit, Math.min(bottomLimit - groupH, (height - groupH) / 2 - 4));

        int wordW = Math.round(wBrand * heroWordScale);
        int heroTotalW = heroLogoSize + brandTextGap + wordW;
        heroLogoX = railLayout ? margin + 24 : (width - heroTotalW) / 2;
        heroLogoY = groupTop + (heroH - heroLogoSize) / 2;
        heroWordX = heroLogoX + heroLogoSize + brandTextGap;
        heroWordY = groupTop + (heroH - 8 * heroWordScale) / 2.0F;

        int stackX = railLayout ? margin + 24 : (width - stackW) / 2;
        int stackY = groupTop + heroH + heroToStack;
        configure(slotSp, Action.SINGLEPLAYER, IC_PERSON, wiPerson, LBL_SINGLEPLAYER, wSp, true,
                stackX, stackY, stackW, pillH);
        configure(slotMp, Action.MULTIPLAYER, IC_GROUP, wiGroup, LBL_MULTIPLAYER, wMp, true,
                stackX, stackY + pillH + pillGap, stackW, pillH);
        int row3Y = stackY + (pillH + pillGap) * 2;
        configure(slotOpt, Action.OPTIONS, IC_SETTINGS, wiSettings, LBL_OPTIONS, wOpt, true,
                stackX, row3Y, halfW, pillH);
        if (offline) {
            configure(slotFourth, Action.MODS, IC_GRID, wiGrid, LBL_MODULES, wMods, true,
                    stackX + halfW + halfGap, row3Y, halfW, pillH);
        } else {
            configure(slotFourth, Action.REALMS, IC_CROWN, wiCrown, LBL_REALMS, wRealms, true,
                    stackX + halfW + halfGap, row3Y, halfW, pillH);
        }

        // Keep secondary exit/version details anchored to the same rail.
        int capW = Math.round(wCaption * capScale);
        capX = railLayout ? stackX : (width - capW) / 2;
        capY = height - margin - 6;
        int quitW = railLayout ? Math.min(112, stackW) : (ultraTight ? 82 : 96);
        int quitX = railLayout ? stackX : (width - quitW) / 2;
        int quitY = railLayout
                ? capY - quitH - 14
                : capY - quitH - (ultraTight ? 5 : 7);
        configure(slotQuit, Action.QUIT, IC_POWER, wiPower, LBL_QUIT, wQuit, false,
                quitX, quitY, quitW, quitH);
    }

    private static void configure(ButtonSlot slot, Action action, Component icon, int iconW,
                                  Component label, int labelW, boolean semi,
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
            case MODS -> minecraft.gui.setScreen(new JayverOverlayScreen());
            case HUD -> minecraft.gui.setScreen(new JayverHudEditorScreen(this));
            case LANG -> minecraft.gui.setScreen(
                    new LanguageSelectScreen(this, minecraft.options, minecraft.getLanguageManager()));
            case SETTINGS -> minecraft.gui.setScreen(new JayverSettingsScreen(this));
            case SINGLEPLAYER -> minecraft.gui.setScreen(new SelectWorldScreen(this));
            case MULTIPLAYER -> minecraft.gui.setScreen(new JoinMultiplayerScreen(this));
            case OPTIONS -> minecraft.gui.setScreen(new OptionsScreen(this, minecraft.options));
            case REALMS -> minecraft.gui.setScreen(new RealmsMainScreen(this));
            case QUIT -> minecraft.stop();
            default -> {
            }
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

    private static String trimUi(String text, int maxW) {
        if (Theme.uiWidth(text) <= maxW) {
            return text;
        }
        String out = text;
        while (out.length() > 1 && Theme.uiWidth(out + "\u2026") > maxW) {
            out = out.substring(0, out.length() - 1);
        }
        return out + "\u2026";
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
        for (int i = allSlots.length - 1; i >= 0; i--) {
            ButtonSlot slot = allSlots[i];
            if (slot.contains(event.x(), event.y())) {
                pressedAction = slot.action;
                runAction(slot.action);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        pressedAction = Action.NONE;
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
