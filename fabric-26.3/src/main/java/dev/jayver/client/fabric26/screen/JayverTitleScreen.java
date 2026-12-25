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
    private static final Component LBL_PLAY = Theme.uiSmall("PLAY");
    private static final Component LBL_CLIENT_VERSION = Theme.uiSmall(
            "JAYVER CLIENT  " + JayverClientState.CLIENT_VERSION + "  /  FABRIC " + JayverClientState.MC_VERSION);
    private static final Component LBL_ACCOUNT_SIGNED_IN = Theme.uiSmall("Current profile");
    private static final Component LBL_ACCOUNT_NOTE = Theme.uiSmall("Manage accounts in Launcher.");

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
            slotMods, slotHud, slotAccount, slotLang, slotSettings,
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
    private boolean compactLayout;
    private boolean railLayout;
    private int panelX, panelY, panelW, panelH;
    private int accountPopupX, accountPopupY, accountPopupW, accountPopupH = 58;
    private boolean accountOpen;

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
        accountOpen = false;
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

        // Keep the animated world artwork unobstructed; hierarchy comes from
        // a compact centered action column and a quiet icon-only top bar.
        // Top bar (Modules, HUD Editor | Account, Language, Settings).
        drawButton(context, slotMods, mouseX, mouseY, dt, fade, fadeTextOffsetY, false);
        drawButton(context, slotHud, mouseX, mouseY, dt, fade, fadeTextOffsetY, false);
        drawAccountPill(context, mouseX, mouseY, dt, fade, fadeTextOffsetY);
        drawButton(context, slotLang, mouseX, mouseY, dt, fade, fadeTextOffsetY, false);
        drawButton(context, slotSettings, mouseX, mouseY, dt, fade, fadeTextOffsetY, false);

        // Shared left-side menu shell, inspired by FastClient's deliberate
        // navigation/content separation without obscuring the animated world.
        if (railLayout) {
            drawMenuPanel(context, fade);
        }

        // Brand hero: panel-aligned on desktop, centered on compact viewports.
        drawBrandHero(context, fade, fadeTextOffsetY);

        // Primary action stack.
        drawButton(context, slotSp, mouseX, mouseY, dt, fade, fadeTextOffsetY, false);
        drawButton(context, slotMp, mouseX, mouseY, dt, fade, fadeTextOffsetY, false);
        drawButton(context, slotOpt, mouseX, mouseY, dt, fade, fadeTextOffsetY, false);
        drawButton(context, slotFourth, mouseX, mouseY, dt, fade, fadeTextOffsetY, false);

        // Minimal bottom footer.
        drawButton(context, slotQuit, mouseX, mouseY, dt, fade, fadeTextOffsetY, true);
        int capColor = scaleAlpha(CAPTION_COLOR, fade);
        if (!railLayout && (capColor >>> 24) > 2) {
            var matrices = context.pose();
            matrices.pushMatrix();
            matrices.translate((float) capX, (float) (capY + fadeTextOffsetY));
            matrices.scale(capScale, capScale);
            Theme.ui(context, CAPTION_COMP, 0, 0, capColor);
            matrices.popMatrix();
        }
        if (accountOpen) {
            drawAccountDropdown(context, fade);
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
                4.5f, slotAccount.hoverT, slotAccount.pressT, fade);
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

    private void drawAccountDropdown(GuiGraphicsExtractor context, float fade) {
        JayverFx.shadow(context, accountPopupX, accountPopupY, accountPopupW, accountPopupH,
                8.0F, 8.0F, scaleAlpha(0x88000000, fade));
        JayverFx.card(context, accountPopupX, accountPopupY, accountPopupW, accountPopupH,
                8.0F, scaleAlpha(0xE9090B10, fade), scaleAlpha(0x30FFFFFF, fade));
        Theme.ui(context, shownUserComp, accountPopupX + 12, accountPopupY + 10,
                scaleAlpha(Theme.TEXT_PRIMARY, fade));
        Theme.uiSmall(context, LBL_ACCOUNT_SIGNED_IN, accountPopupX + 12, accountPopupY + 23,
                scaleAlpha(Theme.TEXT_MUTED, fade));
        context.fill(accountPopupX + 12, accountPopupY + 36,
                accountPopupX + accountPopupW - 12, accountPopupY + 37, scaleAlpha(0x20FFFFFF, fade));
        Theme.uiSmall(context, LBL_ACCOUNT_NOTE, accountPopupX + 12, accountPopupY + 43,
                scaleAlpha(Theme.TEXT_SECONDARY, fade));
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
        Theme.uiSmall(context, LBL_PLAY, panelX + 22, panelY + 78,
                scaleAlpha(0xFF8F98A5, fade));
        context.fill(panelX + 22, panelY + 94, panelX + panelW - 22, panelY + 95,
                scaleAlpha(0x24FFFFFF, fade));
        // Keep the divider above the Quit button instead of drawing it underneath.
        context.fill(panelX + 22, panelY + panelH - 66, panelX + panelW - 22,
                panelY + panelH - 65, scaleAlpha(0x20FFFFFF, fade));
        Theme.uiSmall(context, LBL_CLIENT_VERSION, panelX + 22, panelY + panelH - 27,
                scaleAlpha(0xFF737B87, fade));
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
                4.5f, slot.hoverT, slot.pressT, fade);

        int iconColor = scaleAlpha(Ease.lerpColor(ICON_IDLE, ICON_HOVER, slot.hoverT), fade);
        if ((iconColor >>> 24) <= 2) {
            return;
        }
        int ty = y + (slot.h - 8) / 2;
        if (slot.label == null) {
            JayverFx.iconCentered(context, slot.icon, slot.iconW, slot.x, y, slot.w, slot.h, iconColor);
            return;
        }
        int gap = 5;
        int contentW = slot.iconW + gap + slot.labelW;
        int startX = slot.x + Math.max(6, (slot.w - contentW) / 2);
        JayverFx.icon(context, slot.icon, startX, ty + 2, iconColor);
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

        boolean ultraTight = height < 240;
        compactLayout = width >= 520 && height >= 340;
        int margin = Math.max(10, Math.min(20, width / 56));
        int corner = compactLayout ? 20 : 18;
        int topGap = 6;

        // FastClient-inspired utility strip: icon-only shortcuts, compact account pill.
        configure(slotMods, Action.MODS, IC_GRID, wiGrid, null, 0, false,
                margin, margin, corner, corner);
        configure(slotHud, Action.HUD, IC_TUNE, wiTune, null, 0, false,
                margin + corner + topGap, margin, corner, corner);

        int settingsX = width - margin - corner;
        int langX = settingsX - topGap - corner;
        configure(slotSettings, Action.SETTINGS, IC_SETTINGS, wiSettings, null, 0, false,
                settingsX, margin, corner, corner);
        configure(slotLang, Action.LANG, IC_PUBLIC, wiPublic, null, 0, false,
                langX, margin, corner, corner);

        int leftEnd = slotHud.x + slotHud.w + 12;
        int maxPillW = Math.max(64, langX - topGap - leftEnd);
        headSize = corner >= 28 ? 16 : 12;
        accountPadL = 7;
        accountHeadGap = 6;
        int padR = 10;
        int maxTextW = Math.max(20, maxPillW - accountPadL - headSize - accountHeadGap - padR);
        String trimmedUser = trimUi(user, maxTextW);
        shownUserComp = Theme.ui(trimmedUser);
        int accW = accountPadL + headSize + accountHeadGap
                + Theme.textRenderer().width(shownUserComp) + padR;
        configure(slotAccount, Action.ACCOUNT, null, 0, shownUserComp, 0, false,
                langX - topGap - accW, margin, accW, corner);
        accountPopupW = Math.min(208, Math.max(1, width - 16));
        accountPopupH = 58;
        accountPopupX = Math.max(8, Math.min(width - accountPopupW - 8,
                slotAccount.x + slotAccount.w - accountPopupW));
        accountPopupY = slotAccount.y + slotAccount.h + 8;
        if (accountPopupY + accountPopupH > height - 8) {
            accountPopupY = slotAccount.y - accountPopupH - 8;
        }
        accountPopupY = Math.max(8, Math.min(Math.max(8, height - accountPopupH - 8), accountPopupY));

        // Keep the clean centered FastClient composition across all viewports.
        railLayout = false;
        if (railLayout) {
            // Desktop: a restrained, fixed-width action rail leaves most of the
            // animated Minecraft artwork unobstructed.
            panelW = Math.min(300, Math.max(252, Math.round(width * 0.35F)));
            panelX = margin + 10;
            panelY = margin + corner + 12;
            panelH = Math.max(260, height - panelY - margin - 8);

            heroLogoSize = 28;
            heroWordScale = 0.92F;
            int brandGap = 9;
            heroLogoX = panelX + 22;
            heroLogoY = panelY + 22;
            heroWordX = heroLogoX + heroLogoSize + brandGap;
            heroWordY = panelY + 32;

            int stackW = panelW - 44;
            int buttonH = 31;
            int buttonGap = 8;
            int halfW = (stackW - buttonGap) / 2;
            int stackX = panelX + 22;
            int stackY = panelY + 104;
            configure(slotSp, Action.SINGLEPLAYER, IC_PERSON, wiPerson, LBL_SINGLEPLAYER, wSp, true,
                    stackX, stackY, stackW, buttonH);
            configure(slotMp, Action.MULTIPLAYER, IC_GROUP, wiGroup, LBL_MULTIPLAYER, wMp, true,
                    stackX, stackY + buttonH + buttonGap, stackW, buttonH);
            int row3Y = stackY + (buttonH + buttonGap) * 2;
            configure(slotOpt, Action.OPTIONS, IC_SETTINGS, wiSettings, LBL_OPTIONS, wOpt, true,
                    stackX, row3Y, halfW, buttonH);
            if (offline) {
                configure(slotFourth, Action.MODS, IC_GRID, wiGrid, LBL_MODULES, wMods, true,
                        stackX + halfW + buttonGap, row3Y, halfW, buttonH);
            } else {
                configure(slotFourth, Action.REALMS, IC_CROWN, wiCrown, LBL_REALMS, wRealms, true,
                        stackX + halfW + buttonGap, row3Y, halfW, buttonH);
            }

            int quitH = 28;
            int quitW = stackW;
            capScale = 0.60F;
            capX = panelX + 22;
            capY = height - margin - 6;
            configure(slotQuit, Action.QUIT, IC_POWER, wiPower, LBL_QUIT, wQuit, false,
                    stackX, panelY + panelH - 58, quitW, quitH);
        } else {
            // Crisp, FastClient-proportioned centered layout that never clips button labels.
            heroLogoSize = compactLayout ? 26 : (ultraTight ? 18 : 22);
            heroWordScale = compactLayout ? 1.0F : (ultraTight ? 0.88F : 0.94F);
            int brandGap = compactLayout ? 6 : 4;
            int brandHeight = Math.round(8 * heroWordScale);
            int heroH = heroLogoSize + brandGap + brandHeight;
            int buttonGap = compactLayout ? 6 : 5;
            int minHalfW = Math.max(wiSettings + 5 + wOpt,
                    Math.max(wiCrown + 5 + wRealms, wiGrid + 5 + wMods)) + 16;
            int minFullW = Math.max(wiPerson + 5 + wSp, wiGroup + 5 + wMp) + 24;
            int preferredW = Math.min(184, Math.max(152, Math.round(width * 0.28F)));
            int stackW = Math.min(Math.max(120, width - margin * 2),
                    Math.max(preferredW, Math.max(minFullW, minHalfW * 2 + buttonGap)));
            int buttonH = compactLayout ? 22 : (ultraTight ? 16 : 19);
            int halfW = (stackW - buttonGap) / 2;
            int rightHalfW = stackW - halfW - buttonGap;
            int stackH = buttonH * 3 + buttonGap * 2;
            int quitH = compactLayout ? 19 : (ultraTight ? 15 : 17);
            int quitW = Math.min(stackW, Math.max(wiPower + 5 + wQuit + 24, Math.round(stackW * 0.62F)));
            capScale = compactLayout ? 0.62F : (ultraTight ? 0.54F : 0.58F);
            int topReserve = margin + corner + (compactLayout ? 18 : 8);
            int bottomReserve = margin + quitH + 18;
            int groupGap = compactLayout ? 14 : 9;
            int groupH = heroH + groupGap + stackH;
            int availableBottom = Math.max(topReserve, height - bottomReserve);
            int preferredTop = (height - groupH - quitH - 12) / 2;
            int groupTop = Math.max(topReserve, Math.min(availableBottom - groupH, preferredTop));
            if (availableBottom - groupH < topReserve) groupTop = topReserve;

            heroLogoX = (width - heroLogoSize) / 2;
            heroLogoY = groupTop;
            int wordW = Math.round(wBrand * heroWordScale);
            heroWordX = (width - wordW) / 2;
            heroWordY = groupTop + heroLogoSize + brandGap;
            int stackX = (width - stackW) / 2;
            int stackY = groupTop + heroH + groupGap;
            configure(slotSp, Action.SINGLEPLAYER, IC_PERSON, wiPerson, LBL_SINGLEPLAYER, wSp, true,
                    stackX, stackY, stackW, buttonH);
            configure(slotMp, Action.MULTIPLAYER, IC_GROUP, wiGroup, LBL_MULTIPLAYER, wMp, true,
                    stackX, stackY + buttonH + buttonGap, stackW, buttonH);
            int row3Y = stackY + (buttonH + buttonGap) * 2;
            configure(slotOpt, Action.OPTIONS, IC_SETTINGS, wiSettings, LBL_OPTIONS, wOpt, true,
                    stackX, row3Y, halfW, buttonH);
            if (offline) {
                configure(slotFourth, Action.MODS, IC_GRID, wiGrid, LBL_MODULES, wMods, true,
                        stackX + halfW + buttonGap, row3Y, rightHalfW, buttonH);
            } else {
                configure(slotFourth, Action.REALMS, IC_CROWN, wiCrown, LBL_REALMS, wRealms, true,
                        stackX + halfW + buttonGap, row3Y, rightHalfW, buttonH);
            }
            int capW = Math.round(wCaption * capScale);
            capX = (width - capW) / 2;
            capY = height - margin - 4;
            int quitY = Math.min(capY - quitH - 10, row3Y + buttonH + (compactLayout ? 14 : 10));
            configure(slotQuit, Action.QUIT, IC_POWER, wiPower, LBL_QUIT, wQuit, false,
                    (width - quitW) / 2, quitY, quitW, quitH);
        }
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
            case ACCOUNT -> accountOpen = !accountOpen;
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
        if (accountOpen) {
            if (accountPopupContains(event.x(), event.y())) {
                return true;
            }
            if (!slotAccount.contains(event.x(), event.y())) {
                accountOpen = false;
                return true;
            }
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
    public boolean keyPressed(KeyEvent event) {
        if (accountOpen && event.isEscape()) {
            accountOpen = false;
            return true;
        }
        return super.keyPressed(event);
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
