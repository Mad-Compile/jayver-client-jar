package dev.jayver.client.fabric26.screen;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.platform.InputConstants;
import dev.jayver.client.core.ui.Ease;
import dev.jayver.client.core.ui.MotionState;
import dev.jayver.client.fabric26.Theme;
import dev.jayver.client.fabric26.ui.JayverDisplaySpace;
import dev.jayver.client.fabric26.ui.JayverFx;
import dev.jayver.client.fabric26.ui.JayverLogoCache;
import dev.jayver.client.fabric26.ui.JayverText;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Quiet-luxury smoked-obsidian pause menu (MC 26.3).
 *
 * <p>Built on the exact same {@link JayverDisplaySpace} ({@code 1600x900}) scale,
 * {@link JayverFx#tactileButton} surfaces, typography hierarchy, and delta-time
 * motion curves as {@link JayverTitleScreen}. Applies live GPU background blur
 * + vignette scrim and suppresses Jayver HUD bleed behind the menu.</p>
 */
public final class JayverPauseScreen extends Screen {

    private static final int MARGIN = 26;
    private static final int BTN_SQ = 42;
    private static final int TOP_GAP = 10;
    private static final float BTN_RADIUS = 10.0f;
    private static final float UI_TEXT_SIZE = 13.5f;
    private static final float UI_ICON_SIZE = 16.5f;
    private static final float BRAND_SIZE = 19.0f;
    private static final float TIP_SIZE = 11.5f;
    private static final float SMALL_SIZE = 11.0f;

    private static final int DROPDOWN_W = 296;
    private static final int DROPDOWN_H = 130;
    private static final double OPEN_TAU_SEC = 0.120;

    private static final int BTN_TEXT = 0xFFE8EBF0;
    private static final int BTN_TEXT_HOVER = 0xFFFFFFFF;
    private static final int ICON_IDLE = 0xB8FFFFFF;
    private static final int ICON_HOVER = 0xFFFFFFFF;

    // Pre-allocated static Strings (zero per-frame Component/Style allocations via JayverText).
    private static final String BRAND_TEXT = "JAYVER CLIENT";
    private static final String LBL_BACK = "Back to Game";
    private static final String LBL_JAYVER = "Jayver Settings";
    private static final String LBL_MULTIPLAYER = "Multiplayer";
    private static final String LBL_OPTIONS = "Options";
    private static final String LBL_DISCONNECT = "Leave Server";
    private static final String LBL_SAVE_QUIT = "Save & Quit";
    private static final String LBL_SIGNED_IN = "Signed in";
    private static final String LBL_PLAYING = "Playing";
    private static final String LBL_SWITCH_WARN = "Leave the server first to switch account.";
    private static final String LBL_LAUNCHER_NOTE = "Manage accounts in Jayver Launcher.";

    private static final String TIP_MOD_MENU = "Mod Menu";
    private static final String TIP_HUD = "Edit HUD";
    private static final String TIP_OPTIONS = "Options";
    private static final String TIP_SETTINGS = "Jayver Settings";
    private static final String TIP_ADV = "Advancements";
    private static final String TIP_STATS = "Statistics";
    private static final String TIP_SHOTS = "Screenshots";

    private enum Action {
        NONE, MODS, HUD, OPTIONS, JAYVER_SETTINGS, ACCOUNT,
        BACK, MULTIPLAYER, QUIT_WORLD,
        ADVANCEMENTS, STATS, SCREENSHOTS
    }

    private static final class Slot {
        Action action = Action.NONE;
        String icon;
        float iconW;
        String label;
        float labelW;
        String tooltip;
        float tooltipW;
        boolean useLogo;
        int logoSize;
        int x, y, w, h;
        float hoverT;
        float pressT;

        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final Slot slotTopLogo = new Slot();
    private final Slot slotAccount = new Slot();
    private final Slot slotTopMods = new Slot();
    private final Slot slotTopHud = new Slot();
    private final Slot slotTopOpts = new Slot();
    private final Slot slotCenterBack = new Slot();
    private final Slot slotCenterJayver = new Slot();
    private final Slot slotCenterMp = new Slot();
    private final Slot slotCenterOpts = new Slot();
    private final Slot slotCenterQuit = new Slot();
    private final Slot slotBotTune = new Slot();
    private final Slot slotBotAdv = new Slot();
    private final Slot slotBotStats = new Slot();
    private final Slot slotBotShots = new Slot();

    private final Slot[] centerSlots = {
            slotCenterBack, slotCenterJayver, slotCenterMp, slotCenterOpts, slotCenterQuit
    };
    private final Slot[] topIconSlots = {
            slotTopLogo, slotTopMods, slotTopHud, slotTopOpts
    };
    private final Slot[] dockSlots = {
            slotBotTune, slotBotAdv, slotBotStats, slotBotShots
    };

    private float cachedMetricsScale = -1.0f;
    private float wBrand, wPlaying, wSwitchWarn, wLauncherNote;
    private float wBack, wJayver, wMp, wOpts, wDisconnect, wSaveQuit;
    private float wiBack, wiGroup, wiSettings, wiLogout, wiGrid, wiLayout, wiTune, wiTrophy, wiChart, wiFolder;
    private float wtModMenu, wtHud, wtOptions, wtSettings, wtAdv, wtStats, wtShots;

    private int lastLayoutW = -1;
    private int lastLayoutH = -1;
    private boolean lastLocalServer;
    private String lastUser;
    private String shownUser = "";
    private float userW;
    private int heroLogoX, heroLogoY, heroLogoSize;
    private int heroWordX;
    private float heroWordY;
    private int dockX, dockY, dockW, dockH;
    private int dropX, dropY;

    private static final long CLICK_BEAT_NANOS = 45_000_000L;

    private boolean accountOpen;
    private Slot pressedSlot;
    private long pressStartNs;
    private Action pendingAction = Action.NONE;
    private long pendingAtNs;
    private boolean dispatchScheduled;
    private int focusedCenterIdx = -1;
    private long lastFrameNs;
    private float openFade;
    private float dropFade;
    private Slot hoveredTooltipSlot;

    public JayverPauseScreen() {
        super(Component.literal("Pause Menu"));
    }

    private void clearPending() {
        pressedSlot = null;
        pendingAction = Action.NONE;
        dispatchScheduled = false;
    }

    @Override
    protected void init() {
        super.init();
        lastLayoutW = -1;
        openFade = 0.0f;
        dropFade = 0.0f;
        clearPending();
        focusedCenterIdx = -1;
        lastFrameNs = System.nanoTime();
        accountOpen = false;
    }

    @Override
    public void removed() {
        clearPending();
        super.removed();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        // Animated live GPU background blur + dark radial vignette scrim so world/HUD never bleed harshly.
        long nowNs = System.nanoTime();
        double dt = lastFrameNs == 0L ? (1.0 / 60.0) : Math.max(0.0, Math.min(0.25, (nowNs - lastFrameNs) / 1.0e9));
        lastFrameNs = nowNs;
        openFade = approach(openFade, 1.0f, dt, OPEN_TAU_SEC);

        if (minecraft != null && minecraft.level != null) {
            extractBlurredBackground(context);
        }
        int scrimAlpha = Math.round(Ease.easeOutCubic(openFade) * 140.0f);
        context.fill(0, 0, width, height, (scrimAlpha << 24) | 0x05070B);
        JayverBackgrounds.drawVignetteAndScrim(context, width, height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        long nowNs = System.nanoTime();
        double dt = lastFrameNs == 0L ? (1.0 / 60.0) : Math.max(0.0, Math.min(0.25, (nowNs - lastFrameNs) / 1.0e9));
        lastFrameNs = nowNs;
        openFade = approach(openFade, 1.0f, dt, OPEN_TAU_SEC);
        dropFade = approach(dropFade, accountOpen ? 1.0f : 0.0f, dt, 0.075);
        hoveredTooltipSlot = null;

        int mx = JayverDisplaySpace.mouseX(mouseX);
        int my = JayverDisplaySpace.mouseY(mouseY);
        int dw = JayverDisplaySpace.width();
        int dh = JayverDisplaySpace.height();
        float fade = Ease.easeOutCubic(openFade);

        JayverDisplaySpace.begin(context);
        JayverText.beginScale(JayverDisplaySpace.designScale());
        try {
            ensureLayout();
            // Subtle open scale/lift on the central hero + action stack (0.96 -> 1.0).
            float centerScale = 0.96f + 0.04f * fade;

            // Top chrome (anchors cleanly to corners without drifting).
            drawCornerIconButton(context, slotTopLogo, mx, my, dt, fade);
            drawAccountPill(context, mx, my, dt, fade);
            drawCornerIconButton(context, slotTopMods, mx, my, dt, fade);
            drawCornerIconButton(context, slotTopHud, mx, my, dt, fade);
            drawCornerIconButton(context, slotTopOpts, mx, my, dt, fade);

            // Center hero + balanced 2x2 action stack with smooth scale-in.
            var m = context.pose();
            m.pushMatrix();
            m.translate(dw * 0.5f, dh * 0.5f);
            m.scale(centerScale, centerScale);
            m.translate(-dw * 0.5f, -dh * 0.5f);

            int logoTint = scaleAlpha(0xFFFFFFFF, fade);
            if ((logoTint >>> 24) > 2) {
                JayverLogoCache.drawMark(context, heroLogoX, heroLogoY, heroLogoSize, logoTint);
                JayverText.drawVCentered(context, JayverText.BOLD, BRAND_TEXT, BRAND_SIZE,
                        heroWordX, heroWordY, 24.0f, scaleAlpha(Theme.TEXT_PRIMARY, fade));
            }
            for (int i = 0; i < centerSlots.length; i++) {
                drawCenterButton(context, centerSlots[i], i == focusedCenterIdx, mx, my, dt, fade);
            }
            m.popMatrix();

            // Sleek bottom-right grouped utility dock (well clear of the hotbar).
            drawUtilityDock(context, mx, my, dt, fade);

            // Account dropdown card.
            if (dropFade > 0.02f) {
                drawAccountDropdown(context, dropFade * fade);
            }

            // Crisp hover tooltip.
            if (!accountOpen && hoveredTooltipSlot != null && hoveredTooltipSlot.tooltip != null) {
                drawTooltip(context, hoveredTooltipSlot, dw, dh, fade);
            }
        } finally {
            JayverText.endScale();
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
                execute(target);
            } else {
                clearPending();
            }
        });
    }

    private void drawCornerIconButton(GuiGraphicsExtractor context, Slot slot, int mouseX, int mouseY,
                                      double dt, float fade) {
        boolean hover = !accountOpen && slot.contains(mouseX, mouseY);
        slot.hoverT = approach(slot.hoverT, hover ? 1.0f : 0.0f, dt, MotionState.HOVER_TAU_SEC);
        slot.pressT = approach(slot.pressT, pressedSlot == slot ? 1.0f : 0.0f,
                dt, MotionState.PRESS_TAU_SEC);
        JayverFx.tactileButton(context, slot.x, slot.y, slot.w, slot.h,
                BTN_RADIUS, slot.hoverT, slot.pressT, fade);
        JayverFx.pushPressTransform(context, slot.x, slot.y, slot.w, slot.h, slot.pressT);
        if (slot.useLogo) {
            int logoTint = scaleAlpha(0xFFFFFFFF, fade);
            if ((logoTint >>> 24) > 2) {
                JayverLogoCache.drawMark(context,
                        slot.x + (slot.w - slot.logoSize) * 0.5f,
                        slot.y + (slot.h - slot.logoSize) * 0.5f,
                        slot.logoSize, logoTint);
            }
        } else {
            int icColor = scaleAlpha(Ease.lerpColor(
                    Ease.lerpColor(ICON_IDLE, ICON_HOVER, slot.hoverT), 0xFFB0B8C8, slot.pressT), fade);
            JayverText.iconCentered(context, slot.icon, UI_ICON_SIZE,
                    slot.x, slot.y, slot.w, slot.h, icColor);
        }
        JayverFx.popPressTransform(context);
        if (hover && slot.tooltip != null) {
            hoveredTooltipSlot = slot;
        }
    }

    private void drawAccountPill(GuiGraphicsExtractor context, int mouseX, int mouseY, double dt, float fade) {
        boolean hover = slotAccount.contains(mouseX, mouseY) || accountOpen;
        slotAccount.hoverT = approach(slotAccount.hoverT, hover ? 1.0f : 0.0f, dt, MotionState.HOVER_TAU_SEC);
        slotAccount.pressT = approach(slotAccount.pressT, pressedSlot == slotAccount ? 1.0f : 0.0f,
                dt, MotionState.PRESS_TAU_SEC);
        JayverFx.tactileButton(context, slotAccount.x, slotAccount.y, slotAccount.w, slotAccount.h,
                BTN_RADIUS, slotAccount.hoverT, slotAccount.pressT, fade);
        JayverFx.pushPressTransform(context, slotAccount.x, slotAccount.y, slotAccount.w, slotAccount.h, slotAccount.pressT);
        if (fade > 0.15f) {
            PlayerAvatarCache.draw(context, minecraft,
                    slotAccount.x + 11, slotAccount.y + (slotAccount.h - 22) / 2, 22);
        }
        int fg = scaleAlpha(Ease.lerpColor(BTN_TEXT, BTN_TEXT_HOVER, slotAccount.hoverT), fade);
        if ((fg >>> 24) > 2) {
            JayverText.drawVCentered(context, JayverText.SEMIBOLD, shownUser, UI_TEXT_SIZE,
                    slotAccount.x + 42, slotAccount.y, slotAccount.h, fg);
        }
        JayverFx.popPressTransform(context);
    }

    private void drawCenterButton(GuiGraphicsExtractor context, Slot slot, boolean kbFocused,
                                  int mouseX, int mouseY, double dt, float fade) {
        boolean hover = (!accountOpen && slot.contains(mouseX, mouseY)) || kbFocused;
        slot.hoverT = approach(slot.hoverT, hover ? 1.0f : 0.0f, dt, MotionState.HOVER_TAU_SEC);
        slot.pressT = approach(slot.pressT, pressedSlot == slot ? 1.0f : 0.0f,
                dt, MotionState.PRESS_TAU_SEC);
        JayverFx.tactileButton(context, slot.x, slot.y, slot.w, slot.h,
                BTN_RADIUS, slot.hoverT, slot.pressT, fade);
        if (kbFocused && fade > 0.2f) {
            JayverFx.roundedGradientBorder(context, slot.x - 1, slot.y - 1, slot.w + 2, slot.h + 2,
                    BTN_RADIUS + 1.0f, 1, scaleAlpha(0x8834D399, fade), scaleAlpha(0x4434D399, fade));
        }

        JayverFx.pushPressTransform(context, slot.x, slot.y, slot.w, slot.h, slot.pressT);
        float iconDrawW = slot.useLogo ? slot.logoSize : slot.iconW;
        float gap = 9.0f;
        float contentW = iconDrawW + gap + slot.labelW;
        float startX = slot.x + (slot.w - contentW) * 0.5f;

        if (slot.useLogo) {
            int logoTint = scaleAlpha(0xFFFFFFFF, fade);
            if ((logoTint >>> 24) > 2) {
                JayverLogoCache.drawMark(context, startX,
                        slot.y + (slot.h - slot.logoSize) * 0.5f, slot.logoSize, logoTint);
            }
        } else {
            int icColor = scaleAlpha(Ease.lerpColor(
                    Ease.lerpColor(ICON_IDLE, ICON_HOVER, slot.hoverT), 0xFFB0B8C8, slot.pressT), fade);
            JayverText.icon(context, slot.icon, startX,
                    JayverText.iconCenterBaselineY(UI_ICON_SIZE, slot.y, slot.h), UI_ICON_SIZE, icColor);
        }

        int fg = scaleAlpha(Ease.lerpColor(
                Ease.lerpColor(BTN_TEXT, BTN_TEXT_HOVER, slot.hoverT), 0xFFC5CCD8, slot.pressT), fade);
        JayverText.drawVCentered(context, JayverText.SEMIBOLD, slot.label, UI_TEXT_SIZE,
                startX + iconDrawW + gap, slot.y, slot.h, fg);
        JayverFx.popPressTransform(context);
    }

    private void drawUtilityDock(GuiGraphicsExtractor context, int mouseX, int mouseY, double dt, float fade) {
        JayverFx.shadow(context, dockX, dockY, dockW, dockH, 11.0f, 10.0f, scaleAlpha(0x70000000, fade));
        JayverFx.hudGlassCustom(context, dockX, dockY, dockW, dockH, 11.0f,
                scaleAlpha(0xCC0C0F15, fade), scaleAlpha(0x34FFFFFF, fade), scaleAlpha(0x14FFFFFF, fade));
        JayverFx.topSpecular(context, dockX, dockY, dockW, 11.0f, scaleAlpha(0x20FFFFFF, fade));

        for (int i = 0; i < dockSlots.length; i++) {
            Slot s = dockSlots[i];
            boolean hover = !accountOpen && s.contains(mouseX, mouseY);
            s.hoverT = approach(s.hoverT, hover ? 1.0f : 0.0f, dt, MotionState.HOVER_TAU_SEC);
            s.pressT = approach(s.pressT, pressedSlot == s ? 1.0f : 0.0f,
                    dt, MotionState.PRESS_TAU_SEC);

            var m = context.pose();
            m.pushMatrix();
            if (s.pressT > 0.002f) {
                float pScale = 1.0f - 0.07f * s.pressT; // 1.0 -> 0.93 tactile press-down
                float cx = s.x + s.w * 0.5f;
                float cy = s.y + s.h * 0.5f;
                m.translate(cx, cy + 0.75f * s.pressT);
                m.scale(pScale, pScale);
                m.translate(-cx, -cy);
            }
            if (s.hoverT > 0.01f || s.pressT > 0.01f) {
                int hoverFill = Ease.lerpColor(0x00FFFFFF, 0x22FFFFFF, s.hoverT);
                int bgFill = Ease.lerpColor(hoverFill, 0xCC06080C, s.pressT);
                JayverFx.roundedFill(context, s.x, s.y, s.w, s.h, 8.0f, scaleAlpha(bgFill, fade));
                if (s.pressT > 0.02f) {
                    JayverFx.roundedGradientBorder(context, s.x, s.y, s.w, s.h, 8.0f, 1,
                            scaleAlpha(0x36FFFFFF, s.pressT * fade), scaleAlpha(0x16FFFFFF, s.pressT * fade));
                }
            }
            int icBase = Ease.lerpColor(ICON_IDLE, ICON_HOVER, s.hoverT);
            int icColor = scaleAlpha(Ease.lerpColor(icBase, 0xFFAAB4C4, s.pressT), fade);
            JayverText.iconCentered(context, s.icon, UI_ICON_SIZE, s.x, s.y, s.w, s.h, icColor);
            m.popMatrix();

            if (hover && s.tooltip != null) {
                hoveredTooltipSlot = s;
            }
        }
    }

    private void drawAccountDropdown(GuiGraphicsExtractor context, float fade) {
        int slideY = Math.round((1.0f - dropFade) * -6.0f);
        int dy = dropY + slideY;
        JayverFx.shadow(context, dropX, dy, DROPDOWN_W, DROPDOWN_H, 12.0f, 14.0f, scaleAlpha(0x88000000, fade));
        JayverFx.card(context, dropX, dy, DROPDOWN_W, DROPDOWN_H, 12.0f,
                scaleAlpha(0xF00B0D12, fade), scaleAlpha(0x2EFFFFFF, fade));
        JayverFx.topSpecular(context, dropX, dy, DROPDOWN_W, 12.0f, scaleAlpha(0x20FFFFFF, fade));

        if (fade > 0.15f) {
            PlayerAvatarCache.draw(context, minecraft, dropX + 16, dy + 16, 30);
        }
        JayverText.drawVCentered(context, JayverText.SEMIBOLD, shownUser, UI_TEXT_SIZE,
                dropX + 56, dy + 14, 18.0f, scaleAlpha(Theme.TEXT_PRIMARY, fade));
        JayverText.drawVCentered(context, JayverText.MEDIUM, LBL_SIGNED_IN, SMALL_SIZE,
                dropX + 56, dy + 32, 16.0f, scaleAlpha(Theme.TEXT_MUTED, fade));

        if (minecraft != null && minecraft.level != null) {
            int badgeW = Math.round(wPlaying) + 18;
            int badgeH = 20;
            int bx = dropX + DROPDOWN_W - 16 - badgeW;
            int by = dy + 20;
            JayverFx.roundedFill(context, bx, by, badgeW, badgeH, 10.0f, scaleAlpha(0x2E28B37C, fade));
            JayverFx.roundedGradientBorder(context, bx, by, badgeW, badgeH, 10.0f, 1,
                    scaleAlpha(0x7034D399, fade), scaleAlpha(0x3634D399, fade));
            JayverText.drawCentered(context, JayverText.SEMIBOLD, LBL_PLAYING, SMALL_SIZE,
                    bx, by, badgeW, badgeH, scaleAlpha(Theme.EMERALD, fade));
        }

        int rx = dropX + 16;
        int ry = dy + 60;
        int rw = DROPDOWN_W - 32;
        int rh = 34;
        JayverFx.card(context, rx, ry, rw, rh, 8.0f,
                scaleAlpha(Theme.SURFACE_RECESSED, fade), scaleAlpha(Theme.BORDER_IDLE, fade));
        JayverText.drawCentered(context, JayverText.MEDIUM, LBL_SWITCH_WARN, SMALL_SIZE,
                rx, ry, rw, rh, scaleAlpha(Theme.TEXT_SECONDARY, fade));

        JayverText.drawCentered(context, JayverText.MEDIUM, LBL_LAUNCHER_NOTE, SMALL_SIZE,
                dropX, dy + DROPDOWN_H - 28, DROPDOWN_W, 20.0f, scaleAlpha(Theme.TEXT_MUTED, fade));
    }

    private void drawTooltip(GuiGraphicsExtractor context, Slot slot, int dw, int dh, float fade) {
        int padX = 10;
        int tw = Math.round(slot.tooltipW) + padX * 2;
        int th = 24;
        int tx = slot.x + (slot.w - tw) / 2;
        tx = Math.max(12, Math.min(dw - tw - 12, tx));
        int ty = slot.y >= dh / 2 ? slot.y - th - 8 : slot.y + slot.h + 8;
        JayverFx.card(context, tx, ty, tw, th, 6.0f,
                scaleAlpha(0xF50E1016, fade), scaleAlpha(0x2EFFFFFF, fade));
        JayverFx.topSpecular(context, tx, ty, tw, 6.0f, scaleAlpha(0x18FFFFFF, fade));
        JayverText.drawCentered(context, JayverText.MEDIUM, slot.tooltip, TIP_SIZE,
                tx, ty, tw, th, scaleAlpha(Theme.TEXT_PRIMARY, fade));
    }

    private boolean ensureWidths(float scale) {
        if (Math.abs(scale - cachedMetricsScale) < 0.002f) {
            return false;
        }
        cachedMetricsScale = scale;
        wBrand = JayverText.width(JayverText.BOLD, BRAND_TEXT, BRAND_SIZE, scale);
        wPlaying = JayverText.width(JayverText.SEMIBOLD, LBL_PLAYING, SMALL_SIZE, scale);
        wSwitchWarn = JayverText.width(JayverText.MEDIUM, LBL_SWITCH_WARN, SMALL_SIZE, scale);
        wLauncherNote = JayverText.width(JayverText.MEDIUM, LBL_LAUNCHER_NOTE, SMALL_SIZE, scale);

        wBack = JayverText.width(JayverText.SEMIBOLD, LBL_BACK, UI_TEXT_SIZE, scale);
        wJayver = JayverText.width(JayverText.SEMIBOLD, LBL_JAYVER, UI_TEXT_SIZE, scale);
        wMp = JayverText.width(JayverText.SEMIBOLD, LBL_MULTIPLAYER, UI_TEXT_SIZE, scale);
        wOpts = JayverText.width(JayverText.SEMIBOLD, LBL_OPTIONS, UI_TEXT_SIZE, scale);
        wDisconnect = JayverText.width(JayverText.SEMIBOLD, LBL_DISCONNECT, UI_TEXT_SIZE, scale);
        wSaveQuit = JayverText.width(JayverText.SEMIBOLD, LBL_SAVE_QUIT, UI_TEXT_SIZE, scale);

        wiBack = JayverText.width(JayverText.ICONS, JayverFx.ICON_BACK, UI_ICON_SIZE, scale);
        wiGroup = JayverText.width(JayverText.ICONS, JayverFx.ICON_GROUP, UI_ICON_SIZE, scale);
        wiSettings = JayverText.width(JayverText.ICONS, JayverFx.ICON_SETTINGS, UI_ICON_SIZE, scale);
        wiLogout = JayverText.width(JayverText.ICONS, JayverFx.ICON_LOGOUT, UI_ICON_SIZE, scale);
        wiGrid = JayverText.width(JayverText.ICONS, JayverFx.ICON_GRID, UI_ICON_SIZE, scale);
        wiLayout = JayverText.width(JayverText.ICONS, JayverFx.ICON_LAYOUT, UI_ICON_SIZE, scale);
        wiTune = JayverText.width(JayverText.ICONS, JayverFx.ICON_TUNE, UI_ICON_SIZE, scale);
        wiTrophy = JayverText.width(JayverText.ICONS, JayverFx.ICON_TROPHY, UI_ICON_SIZE, scale);
        wiChart = JayverText.width(JayverText.ICONS, JayverFx.ICON_CHART, UI_ICON_SIZE, scale);
        wiFolder = JayverText.width(JayverText.ICONS, JayverFx.ICON_FOLDER, UI_ICON_SIZE, scale);

        wtModMenu = JayverText.width(JayverText.MEDIUM, TIP_MOD_MENU, TIP_SIZE, scale);
        wtHud = JayverText.width(JayverText.MEDIUM, TIP_HUD, TIP_SIZE, scale);
        wtOptions = JayverText.width(JayverText.MEDIUM, TIP_OPTIONS, TIP_SIZE, scale);
        wtSettings = JayverText.width(JayverText.MEDIUM, TIP_SETTINGS, TIP_SIZE, scale);
        wtAdv = JayverText.width(JayverText.MEDIUM, TIP_ADV, TIP_SIZE, scale);
        wtStats = JayverText.width(JayverText.MEDIUM, TIP_STATS, TIP_SIZE, scale);
        wtShots = JayverText.width(JayverText.MEDIUM, TIP_SHOTS, TIP_SIZE, scale);
        return true;
    }

    private void ensureLayout() {
        float scale = JayverDisplaySpace.designScale();
        boolean scaleChanged = ensureWidths(scale);
        String raw = (minecraft != null && minecraft.getUser() != null) ? minecraft.getUser().getName() : "Player";
        String user = raw == null || raw.isBlank() ? "Player" : raw;
        boolean local = minecraft != null && minecraft.isLocalServer();
        int dw = JayverDisplaySpace.width();
        int dh = JayverDisplaySpace.height();
        if (!scaleChanged && dw == lastLayoutW && dh == lastLayoutH && local == lastLocalServer && user.equals(lastUser)) {
            return;
        }
        lastLayoutW = dw;
        lastLayoutH = dh;
        lastLocalServer = local;
        lastUser = user;
        shownUser = user;
        userW = JayverText.width(JayverText.SEMIBOLD, shownUser, UI_TEXT_SIZE, scale);

        // Top-left logo button.
        setLogoSlot(slotTopLogo, Action.MODS, MARGIN, MARGIN, BTN_SQ, BTN_SQ, 22, TIP_MOD_MENU, wtModMenu);

        // Top-right row: Account pill + Mods + HUD Editor + Options.
        int optsX = dw - MARGIN - BTN_SQ;
        int hudX = optsX - TOP_GAP - BTN_SQ;
        int modsX = hudX - TOP_GAP - BTN_SQ;
        setIconSlot(slotTopOpts, Action.OPTIONS, JayverFx.ICON_SETTINGS, wiSettings, optsX, MARGIN, BTN_SQ, BTN_SQ, TIP_OPTIONS, wtOptions);
        setIconSlot(slotTopHud, Action.HUD, JayverFx.ICON_LAYOUT, wiLayout, hudX, MARGIN, BTN_SQ, BTN_SQ, TIP_HUD, wtHud);
        setIconSlot(slotTopMods, Action.MODS, JayverFx.ICON_GRID, wiGrid, modsX, MARGIN, BTN_SQ, BTN_SQ, TIP_MOD_MENU, wtModMenu);

        int accW = Math.min(260, 11 + 22 + 9 + Math.round(userW) + 16);
        int accX = modsX - TOP_GAP - accW;
        slotAccount.action = Action.ACCOUNT;
        slotAccount.x = accX;
        slotAccount.y = MARGIN;
        slotAccount.w = accW;
        slotAccount.h = BTN_SQ;

        dropX = Math.max(MARGIN, Math.min(dw - MARGIN - DROPDOWN_W, accX + accW - DROPDOWN_W));
        dropY = MARGIN + BTN_SQ + 10;

        // Match JayverTitleScreen hero + action stack proportions.
        heroLogoSize = 56;
        int brandGap = 10;
        int brandH = 24;
        int heroH = heroLogoSize + brandGap + brandH;

        int stackW = 356;
        int btnH = 46;
        int btnGap = 10;
        int halfW = (stackW - btnGap) / 2;
        int rightHalfW = stackW - halfW - btnGap;
        int stackH = btnH * 3 + btnGap * 2;
        int groupGap = 24;
        int groupH = heroH + groupGap + stackH;
        int groupTop = Math.max(MARGIN + BTN_SQ + 24, (dh - groupH) / 2 - 16);

        heroLogoX = (dw - heroLogoSize) / 2;
        heroLogoY = groupTop;
        heroWordX = Math.round((dw - wBrand) * 0.5f);
        heroWordY = groupTop + heroLogoSize + brandGap;

        int cx = (dw - stackW) / 2;
        int cy = groupTop + heroH + groupGap;
        setCenterSlot(slotCenterBack, Action.BACK, JayverFx.ICON_BACK, wiBack, LBL_BACK, wBack,
                false, 0, cx, cy, stackW, btnH);
        cy += btnH + btnGap;
        setCenterSlot(slotCenterJayver, Action.JAYVER_SETTINGS, null, 0, LBL_JAYVER, wJayver,
                true, 18, cx, cy, halfW, btnH);
        setCenterSlot(slotCenterMp, Action.MULTIPLAYER, JayverFx.ICON_GROUP, wiGroup, LBL_MULTIPLAYER, wMp,
                false, 0, cx + halfW + btnGap, cy, rightHalfW, btnH);
        cy += btnH + btnGap;
        setCenterSlot(slotCenterOpts, Action.OPTIONS, JayverFx.ICON_SETTINGS, wiSettings, LBL_OPTIONS, wOpts,
                false, 0, cx, cy, halfW, btnH);
        setCenterSlot(slotCenterQuit, Action.QUIT_WORLD, JayverFx.ICON_LOGOUT, wiLogout,
                local ? LBL_SAVE_QUIT : LBL_DISCONNECT, local ? wSaveQuit : wDisconnect,
                false, 0, cx + halfW + btnGap, cy, rightHalfW, btnH);

        // Sleek grouped bottom-right utility dock (stays clear of vanilla hotbar).
        int dockPad = 5;
        int dockBtn = 36;
        int dockGap = 4;
        dockW = dockPad * 2 + dockBtn * 4 + dockGap * 3;
        dockH = dockPad * 2 + dockBtn;
        dockX = dw - MARGIN - dockW;
        dockY = dh - MARGIN - dockH;
        int dx = dockX + dockPad;
        int dy = dockY + dockPad;
        setIconSlot(slotBotTune, Action.JAYVER_SETTINGS, JayverFx.ICON_TUNE, wiTune, dx, dy, dockBtn, dockBtn, TIP_SETTINGS, wtSettings);
        dx += dockBtn + dockGap;
        setIconSlot(slotBotAdv, Action.ADVANCEMENTS, JayverFx.ICON_TROPHY, wiTrophy, dx, dy, dockBtn, dockBtn, TIP_ADV, wtAdv);
        dx += dockBtn + dockGap;
        setIconSlot(slotBotStats, Action.STATS, JayverFx.ICON_CHART, wiChart, dx, dy, dockBtn, dockBtn, TIP_STATS, wtStats);
        dx += dockBtn + dockGap;
        setIconSlot(slotBotShots, Action.SCREENSHOTS, JayverFx.ICON_FOLDER, wiFolder, dx, dy, dockBtn, dockBtn, TIP_SHOTS, wtShots);
    }

    private static void setLogoSlot(Slot s, Action action, int x, int y, int w, int h,
                                    int logoSize, String tip, float tipW) {
        s.action = action;
        s.useLogo = true;
        s.logoSize = logoSize;
        s.icon = null;
        s.iconW = 0;
        s.tooltip = tip;
        s.tooltipW = tipW;
        s.x = x;
        s.y = y;
        s.w = w;
        s.h = h;
    }

    private static void setIconSlot(Slot s, Action action, String icon, float iconW,
                                    int x, int y, int w, int h, String tip, float tipW) {
        s.action = action;
        s.useLogo = false;
        s.icon = icon;
        s.iconW = iconW;
        s.tooltip = tip;
        s.tooltipW = tipW;
        s.x = x;
        s.y = y;
        s.w = w;
        s.h = h;
    }

    private static void setCenterSlot(Slot s, Action action, String icon, float iconW,
                                      String label, float labelW, boolean useLogo, int logoSize,
                                      int x, int y, int w, int h) {
        s.action = action;
        s.icon = icon;
        s.iconW = iconW;
        s.label = label;
        s.labelW = labelW;
        s.useLogo = useLogo;
        s.logoSize = logoSize;
        s.x = x;
        s.y = y;
        s.w = w;
        s.h = h;
    }

    private Slot hitTestSlot(double mx, double my) {
        if (slotAccount.contains(mx, my)) {
            return slotAccount;
        }
        if (accountOpen) {
            return null;
        }
        for (int i = 0; i < centerSlots.length; i++) {
            if (centerSlots[i].contains(mx, my)) {
                return centerSlots[i];
            }
        }
        for (int i = 0; i < topIconSlots.length; i++) {
            if (topIconSlots[i].contains(mx, my)) {
                return topIconSlots[i];
            }
        }
        for (int i = 0; i < dockSlots.length; i++) {
            if (dockSlots[i].contains(mx, my)) {
                return dockSlots[i];
            }
        }
        return null;
    }

    private void execute(Action action) {
        if (minecraft == null) {
            return;
        }
        switch (action) {
            case BACK -> minecraft.gui.setScreen(null);
            case MODS -> minecraft.gui.setScreen(new JayverOverlayScreen(JayverOverlayScreen.Section.MODS, this));
            case JAYVER_SETTINGS -> minecraft.gui.setScreen(new JayverOverlayScreen(JayverOverlayScreen.Section.SETTINGS, this));
            case HUD -> minecraft.gui.setScreen(new JayverHudEditorScreen(this));
            case MULTIPLAYER -> minecraft.gui.setScreen(new JoinMultiplayerScreen(this));
            case OPTIONS -> minecraft.gui.setScreen(new OptionsScreen(this, minecraft.options));
            case ACCOUNT -> accountOpen = !accountOpen;
            case QUIT_WORLD -> minecraft.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
            case ADVANCEMENTS -> {
                if (minecraft.player != null && minecraft.player.connection != null) {
                    minecraft.gui.setScreen(new AdvancementsScreen(
                            minecraft.player.connection.getAdvancements(), this));
                }
            }
            case STATS -> {
                if (minecraft.player != null) {
                    minecraft.gui.setScreen(new StatsScreen(this, minecraft.player.getStats()));
                }
            }
            case SCREENSHOTS -> {
                Path shots = minecraft.gameDirectory.toPath().resolve("screenshots");
                try {
                    Files.createDirectories(shots);
                } catch (Exception ignored) {
                }
                Blaze3D.openPath(shots);
            }
            default -> {
            }
        }
    }

    private void triggerWithBeat(Slot slot, long elapsedNs) {
        if (pendingAction != Action.NONE || slot == null || slot.action == Action.NONE) {
            return;
        }
        JayverFx.playClick();
        if (slot.action == Action.ACCOUNT) {
            pressedSlot = null;
            execute(Action.ACCOUNT);
            return;
        }
        long remainingNs = CLICK_BEAT_NANOS - Math.max(0L, elapsedNs);
        if (remainingNs <= 0L) {
            Action target = slot.action;
            clearPending();
            execute(target);
        } else {
            pressedSlot = slot;
            pendingAction = slot.action;
            pendingAtNs = System.nanoTime() + remainingNs;
            dispatchScheduled = false;
        }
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
        if (accountOpen && !inside(mx, my, dropX, dropY, DROPDOWN_W, DROPDOWN_H)
                && !slotAccount.contains(mx, my)) {
            accountOpen = false;
            return true;
        }
        Slot hit = hitTestSlot(mx, my);
        if (hit != null) {
            pressedSlot = hit;
            pressStartNs = System.nanoTime();
            hit.pressT = Math.max(hit.pressT, 0.85f);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            if (pendingAction != Action.NONE) {
                return true;
            }
            Slot slot = pressedSlot;
            if (slot != null) {
                double mx = JayverDisplaySpace.mouseX(event.x());
                double my = JayverDisplaySpace.mouseY(event.y());
                if (hitTestSlot(mx, my) == slot) {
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
    public boolean keyPressed(KeyEvent event) {
        if (pendingAction != Action.NONE) {
            return true;
        }
        if (event.isEscape()) {
            if (accountOpen) {
                accountOpen = false;
                return true;
            }
            if (minecraft != null) {
                JayverFx.playClick();
                clearPending();
                minecraft.gui.setScreen(null);
            }
            return true;
        }
        if (!accountOpen && event.key() == InputConstants.KEY_TAB) {
            focusedCenterIdx = (focusedCenterIdx + 1) % centerSlots.length;
            return true;
        }
        if (!accountOpen && focusedCenterIdx >= 0 && focusedCenterIdx < centerSlots.length
                && (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_SPACE)) {
            Slot target = centerSlots[focusedCenterIdx];
            pressStartNs = System.nanoTime();
            target.pressT = Math.max(target.pressT, 0.85f);
            triggerWithBeat(target, 0L);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    private static float approach(float current, float target, double dt, double tau) {
        if (dt <= 0.0) {
            return current;
        }
        float factor = (float) (1.0 - Math.exp(-dt / tau));
        float next = current + (target - current) * factor;
        return Math.abs(target - next) < 0.002f ? target : next;
    }

    private static int scaleAlpha(int argb, float mul) {
        int a = Math.round(((argb >>> 24) & 0xFF) * Math.max(0.0f, Math.min(1.0f, mul)));
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
