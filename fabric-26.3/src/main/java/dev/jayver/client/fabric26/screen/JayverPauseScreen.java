package dev.jayver.client.fabric26.screen;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.platform.InputConstants;
import dev.jayver.client.core.ui.Ease;
import dev.jayver.client.fabric26.Theme;
import dev.jayver.client.fabric26.ui.JayverFx;
import net.minecraft.client.gui.Font;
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
 * Smoked-obsidian custom pause menu (MC 26.3).
 *
 * <p>Floating minimal layout over a light scrim ({@code 0x66000000}) so the
 * live Minecraft world stays visible behind it. Zero per-frame object or
 * lambda allocations via cached {@link Component}s, fixed button slots, and
 * primitive hover interpolation.</p>
 */
public final class JayverPauseScreen extends Screen {

    private static final int MARGIN = 10;
    private static final int BTN_SQ = 24;
    private static final int GAP = 5;
    private static final int CENTER_MAX_W = 216;
    private static final int CENTER_H = 23;
    private static final int DROPDOWN_W = 220;
    private static final int DROPDOWN_H = 98;
    private static final double HOVER_TAU_SEC = 0.050;
    private static final int ACTIVE_ACCENT = 0xFFE1E5EB;
    private static final int ACTIVE_BADGE_BG = 0x24DCE2EA;

    // Pre-allocated static Components.
    private static final Component BRAND_TEXT = Theme.brand("JAYVER CLIENT");
    private static final Component LBL_BACK = Theme.ui("Back to Game");
    private static final Component LBL_JAYVER = Theme.ui("Jayver Settings");
    private static final Component LBL_MULTIPLAYER = Theme.ui("Multiplayer");
    private static final Component LBL_OPTIONS = Theme.ui("Options");
    private static final Component LBL_DISCONNECT = Theme.ui("Leave Server");
    private static final Component LBL_SAVE_QUIT = Theme.ui("Save & Quit");
    private static final Component LBL_SIGNED_IN = Theme.uiSmall("Signed in");
    private static final Component LBL_PLAYING = Theme.uiSmall("Playing");
    private static final Component LBL_SWITCH_WARN = Theme.uiSmall("Leave the server first to switch account.");
    private static final Component LBL_LAUNCHER_NOTE = Theme.uiSmall("Manage accounts in Jayver Launcher.");

    private static final Component IC_BACK = Theme.icon(JayverFx.ICON_BACK);
    private static final Component IC_GROUP = Theme.icon(JayverFx.ICON_GROUP);
    private static final Component IC_SETTINGS = Theme.icon(JayverFx.ICON_SETTINGS);
    private static final Component IC_LOGOUT = Theme.icon(JayverFx.ICON_LOGOUT);
    private static final Component IC_GRID = Theme.icon(JayverFx.ICON_GRID);
    private static final Component IC_EDIT = Theme.icon(JayverFx.ICON_EDIT);
    private static final Component IC_TUNE = Theme.icon(JayverFx.ICON_TUNE);
    private static final Component IC_TROPHY = Theme.icon(JayverFx.ICON_TROPHY);
    private static final Component IC_CHART = Theme.icon(JayverFx.ICON_CHART);
    private static final Component IC_FOLDER = Theme.icon(JayverFx.ICON_FOLDER);

    private static final Component TIP_MOD_MENU = Theme.uiSmall("Mod Menu");
    private static final Component TIP_HUD = Theme.uiSmall("Edit HUD");
    private static final Component TIP_OPTIONS = Theme.uiSmall("Options");
    private static final Component TIP_SETTINGS = Theme.uiSmall("Jayver Settings");
    private static final Component TIP_ADV = Theme.uiSmall("Advancements");
    private static final Component TIP_STATS = Theme.uiSmall("Statistics");
    private static final Component TIP_SHOTS = Theme.uiSmall("Screenshots");

    private enum Action {
        NONE, MODS, HUD, OPTIONS, JAYVER_SETTINGS, ACCOUNT,
        BACK, MULTIPLAYER, QUIT_WORLD,
        ADVANCEMENTS, STATS, SCREENSHOTS
    }

    private static final class Slot {
        Action action;
        Component icon;
        int iconW;
        Component label;
        int labelW;
        Component tooltip;
        int tooltipW;
        boolean useLogo;
        int logoSize;
        int x, y, w, h;
        float hoverT;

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
    private final Slot[] iconSlots = {
            slotTopLogo, slotTopMods, slotTopHud, slotTopOpts,
            slotBotTune, slotBotAdv, slotBotStats, slotBotShots
    };

    private boolean widthsCached;
    private int wBrand, wSignedIn, wPlaying, wSwitchWarn, wLauncherNote;
    private int wBack, wJayver, wMp, wOpts, wDisconnect, wSaveQuit;
    private int wiBack, wiGroup, wiSettings, wiLogout, wiGrid, wiEdit, wiTune, wiTrophy, wiChart, wiFolder;
    private int wtModMenu, wtHud, wtOptions, wtSettings, wtAdv, wtStats, wtShots;

    private int lastLayoutW = -1;
    private int lastLayoutH = -1;
    private boolean lastLocalServer;
    private String lastUser;
    private Component userComp = Component.empty();
    private int userW;
    private int heroLogoX, heroLogoY, heroBrandX, heroBrandY;
    private int heroLogoSize, centerW, centerH, centerGap;
    private int dropX, dropY;

    private boolean accountOpen;
    private long lastFrameNs;
    private Slot hoveredTooltipSlot;

    public JayverPauseScreen() {
        super(Component.literal("Pause Menu"));
    }

    @Override
    protected void init() {
        super.init();
        lastLayoutW = -1;
        lastFrameNs = System.nanoTime();
        accountOpen = false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        // Light dark scrim keeping the Minecraft world clearly visible behind the menu.
        context.fill(0, 0, width, height, 0x66000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        ensureLayout();
        long nowNs = System.nanoTime();
        double dt = lastFrameNs == 0L ? (1.0 / 60.0) : Math.max(0.0, Math.min(0.25, (nowNs - lastFrameNs) / 1.0e9));
        lastFrameNs = nowNs;
        hoveredTooltipSlot = null;

        // Top-left logo button.
        drawIconButton(context, slotTopLogo, mouseX, mouseY, dt);

        // Top-right Account pill + icon buttons.
        drawAccountPill(context, mouseX, mouseY, dt);
        drawIconButton(context, slotTopMods, mouseX, mouseY, dt);
        drawIconButton(context, slotTopHud, mouseX, mouseY, dt);
        drawIconButton(context, slotTopOpts, mouseX, mouseY, dt);

        // Center hero: logo + bold BRAND_STYLE wordmark.
        Theme.logo(context, heroLogoX, heroLogoY, heroLogoSize);
        Theme.brand(context, BRAND_TEXT, heroBrandX, heroBrandY, Theme.TEXT_PRIMARY);

        // Center 5 stacked rounded dark-glass buttons.
        for (int i = 0; i < centerSlots.length; i++) {
            drawCenterButton(context, centerSlots[i], mouseX, mouseY, dt);
        }

        // Bottom-right icon strip.
        drawIconButton(context, slotBotTune, mouseX, mouseY, dt);
        drawIconButton(context, slotBotAdv, mouseX, mouseY, dt);
        drawIconButton(context, slotBotStats, mouseX, mouseY, dt);
        drawIconButton(context, slotBotShots, mouseX, mouseY, dt);

        // Account dropdown rendered above buttons when toggled.
        if (accountOpen) {
            drawAccountDropdown(context);
        }

        // Crisp hover tooltip for icon buttons.
        if (!accountOpen && hoveredTooltipSlot != null && hoveredTooltipSlot.tooltip != null) {
            drawTooltip(context, hoveredTooltipSlot);
        }
    }

    private void drawIconButton(GuiGraphicsExtractor context, Slot slot, int mouseX, int mouseY, double dt) {
        boolean hover = !accountOpen && slot.contains(mouseX, mouseY);
        slot.hoverT = approach(slot.hoverT, hover ? 1.0f : 0.0f, dt);
        int fill = Ease.lerpColor(Theme.SURFACE_BG, Theme.SURFACE_HOVER, slot.hoverT);
        int border = Ease.lerpColor(Theme.BORDER_IDLE, Theme.BORDER_HOVER, slot.hoverT);
        JayverFx.card(context, slot.x, slot.y, slot.w, slot.h, 6.0f, fill, border);
        if (slot.useLogo) {
            Theme.logo(context, slot.x + (slot.w - slot.logoSize) / 2,
                    slot.y + (slot.h - slot.logoSize) / 2, slot.logoSize);
        } else {
            int icColor = Ease.lerpColor(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, slot.hoverT);
            JayverFx.iconCentered(context, slot.icon, slot.iconW, slot.x, slot.y, slot.w, slot.h, icColor);
        }
        if (hover && slot.tooltip != null) {
            hoveredTooltipSlot = slot;
        }
    }

    private void drawAccountPill(GuiGraphicsExtractor context, int mouseX, int mouseY, double dt) {
        boolean hover = slotAccount.contains(mouseX, mouseY) || accountOpen;
        slotAccount.hoverT = approach(slotAccount.hoverT, hover ? 1.0f : 0.0f, dt);
        int fill = accountOpen
                ? Theme.SURFACE_ACTIVE
                : Ease.lerpColor(Theme.SURFACE_BG, Theme.SURFACE_HOVER, slotAccount.hoverT);
        int border = Ease.lerpColor(Theme.BORDER_IDLE, Theme.BORDER_HOVER, slotAccount.hoverT);
        JayverFx.card(context, slotAccount.x, slotAccount.y, slotAccount.w, slotAccount.h, 6.0f, fill, border);
        PlayerAvatarCache.draw(context, minecraft, slotAccount.x + 8, slotAccount.y + (BTN_SQ - 16) / 2, 16);
        int fg = Ease.lerpColor(Theme.TEXT_PRIMARY, 0xFFFFFFFF, slotAccount.hoverT);
        Theme.ui(context, userComp, slotAccount.x + 8 + 16 + 6, slotAccount.y + (BTN_SQ - 8) / 2, fg);
    }

    private void drawCenterButton(GuiGraphicsExtractor context, Slot slot, int mouseX, int mouseY, double dt) {
        boolean hover = !accountOpen && slot.contains(mouseX, mouseY);
        slot.hoverT = approach(slot.hoverT, hover ? 1.0f : 0.0f, dt);
        int fill = Ease.lerpColor(Theme.SURFACE_BG, Theme.SURFACE_HOVER, slot.hoverT);
        int border = Ease.lerpColor(Theme.BORDER_IDLE, Theme.BORDER_HOVER, slot.hoverT);
        JayverFx.card(context, slot.x, slot.y, slot.w, slot.h, 6.0f, fill, border);

        int iconW = slot.useLogo ? slot.logoSize : slot.iconW;
        int gap = 7;
        int contentW = iconW + gap + slot.labelW;
        int startX = slot.x + (slot.w - contentW) / 2;
        if (slot.useLogo) {
            Theme.logo(context, startX, slot.y + (slot.h - slot.logoSize) / 2, slot.logoSize);
        } else {
            int icColor = Ease.lerpColor(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, slot.hoverT);
            JayverFx.icon(context, slot.icon, startX, slot.y + (slot.h - 9) / 2, icColor);
        }
        int fg = Ease.lerpColor(Theme.TEXT_PRIMARY, 0xFFFFFFFF, slot.hoverT);
        Theme.ui(context, slot.label, startX + iconW + gap, slot.y + (slot.h - 8) / 2, fg);
    }

    private void drawAccountDropdown(GuiGraphicsExtractor context) {
        // Outer drop shadow + smoked-obsidian rounded card.
        JayverFx.shadow(context, dropX, dropY, DROPDOWN_W, DROPDOWN_H, 8.0f, 8.0f, 0x78000000);
        JayverFx.card(context, dropX, dropY, DROPDOWN_W, DROPDOWN_H, 8.0f, Theme.WINDOW_BG, 0x20FFFFFF);

        // Header row: player head 22x22 + username + "Signed in" + "Playing" badge.
        PlayerAvatarCache.draw(context, minecraft, dropX + 12, dropY + 12, 22);
        Theme.ui(context, userComp, dropX + 42, dropY + 12, Theme.TEXT_PRIMARY);
        Theme.uiSmall(context, LBL_SIGNED_IN, dropX + 42, dropY + 24, Theme.TEXT_MUTED);

        if (minecraft != null && minecraft.level != null) {
            int badgeW = wPlaying + 12;
            int bx = dropX + DROPDOWN_W - 12 - badgeW;
            int by = dropY + 15;
            JayverFx.fillRoundedRect(context, bx, by, badgeW, 14, 7.0f, ACTIVE_BADGE_BG);
            Theme.uiSmall(context, LBL_PLAYING, bx + 6, by + 3, ACTIVE_ACCENT);
        }

        // Recessed body notice.
        int rx = dropX + 12;
        int ry = dropY + 44;
        int rw = DROPDOWN_W - 24;
        JayverFx.card(context, rx, ry, rw, 26, 6.0f, Theme.SURFACE_RECESSED, Theme.BORDER_IDLE);
        Theme.uiSmall(context, LBL_SWITCH_WARN, rx + (rw - wSwitchWarn) / 2, ry + 9, Theme.TEXT_SECONDARY);

        // Footer caption.
        Theme.uiSmall(context, LBL_LAUNCHER_NOTE, dropX + (DROPDOWN_W - wLauncherNote) / 2,
                dropY + DROPDOWN_H - 18, Theme.TEXT_MUTED);
    }

    private void drawTooltip(GuiGraphicsExtractor context, Slot slot) {
        int pad = 6;
        int tw = slot.tooltipW + pad * 2;
        int th = 16;
        int tx = slot.x + (slot.w - tw) / 2;
        tx = Math.max(6, Math.min(width - tw - 6, tx));
        int ty = slot.y >= height / 2 ? slot.y - th - 5 : slot.y + slot.h + 5;
        JayverFx.card(context, tx, ty, tw, th, 4.0f, 0xF50E1015, 0x26FFFFFF);
        Theme.uiSmall(context, slot.tooltip, tx + pad, ty + 4, Theme.TEXT_PRIMARY);
    }

    private void ensureWidths() {
        if (widthsCached) {
            return;
        }
        widthsCached = true;
        Font font = Theme.textRenderer();
        wBrand = font.width(BRAND_TEXT);
        wSignedIn = font.width(LBL_SIGNED_IN);
        wPlaying = font.width(LBL_PLAYING);
        wSwitchWarn = font.width(LBL_SWITCH_WARN);
        wLauncherNote = font.width(LBL_LAUNCHER_NOTE);

        wBack = font.width(LBL_BACK);
        wJayver = font.width(LBL_JAYVER);
        wMp = font.width(LBL_MULTIPLAYER);
        wOpts = font.width(LBL_OPTIONS);
        wDisconnect = font.width(LBL_DISCONNECT);
        wSaveQuit = font.width(LBL_SAVE_QUIT);

        wiBack = font.width(IC_BACK);
        wiGroup = font.width(IC_GROUP);
        wiSettings = font.width(IC_SETTINGS);
        wiLogout = font.width(IC_LOGOUT);
        wiGrid = font.width(IC_GRID);
        wiEdit = font.width(IC_EDIT);
        wiTune = font.width(IC_TUNE);
        wiTrophy = font.width(IC_TROPHY);
        wiChart = font.width(IC_CHART);
        wiFolder = font.width(IC_FOLDER);

        wtModMenu = font.width(TIP_MOD_MENU);
        wtHud = font.width(TIP_HUD);
        wtOptions = font.width(TIP_OPTIONS);
        wtSettings = font.width(TIP_SETTINGS);
        wtAdv = font.width(TIP_ADV);
        wtStats = font.width(TIP_STATS);
        wtShots = font.width(TIP_SHOTS);
    }

    private void ensureLayout() {
        ensureWidths();
        String raw = (minecraft != null && minecraft.getUser() != null) ? minecraft.getUser().getName() : "Player";
        String user = raw == null || raw.isBlank() ? "Player" : raw;
        boolean local = minecraft != null && minecraft.isLocalServer();
        if (width == lastLayoutW && height == lastLayoutH && local == lastLocalServer && user.equals(lastUser)) {
            return;
        }
        lastLayoutW = width;
        lastLayoutH = height;
        lastLocalServer = local;
        lastUser = user;
        userComp = Theme.ui(user);
        userW = Theme.textRenderer().width(userComp);

        // Top-left logo button.
        setLogoSlot(slotTopLogo, Action.MODS, MARGIN, MARGIN, BTN_SQ, BTN_SQ, 16, TIP_MOD_MENU, wtModMenu);

        // Top-right row: Account pill + Mods + HUD Editor + Options.
        int optsX = width - MARGIN - BTN_SQ;
        int hudX = optsX - GAP - BTN_SQ;
        int modsX = hudX - GAP - BTN_SQ;
        setIconSlot(slotTopOpts, Action.OPTIONS, IC_SETTINGS, wiSettings, optsX, MARGIN, BTN_SQ, BTN_SQ, TIP_OPTIONS, wtOptions);
        setIconSlot(slotTopHud, Action.HUD, IC_EDIT, wiEdit, hudX, MARGIN, BTN_SQ, BTN_SQ, TIP_HUD, wtHud);
        setIconSlot(slotTopMods, Action.MODS, IC_GRID, wiGrid, modsX, MARGIN, BTN_SQ, BTN_SQ, TIP_MOD_MENU, wtModMenu);

        int accW = Math.min(180, 8 + 16 + 6 + userW + 8);
        int accX = modsX - GAP - accW;
        slotAccount.action = Action.ACCOUNT;
        slotAccount.x = accX;
        slotAccount.y = MARGIN;
        slotAccount.w = accW;
        slotAccount.h = BTN_SQ;

        dropX = Math.max(MARGIN, Math.min(width - MARGIN - DROPDOWN_W, accX + accW - DROPDOWN_W));
        dropY = MARGIN + BTN_SQ + 6;

        // Compact three-row action group. A full-width return action is followed
        // by two balanced pairs, keeping Leave Server visible at every GUI scale.
        centerW = Math.min(CENTER_MAX_W, Math.max(164, width - 48));
        centerH = height < 320 ? 22 : CENTER_H;
        centerGap = height < 320 ? 5 : GAP;
        heroLogoSize = height < 320 ? 24 : 28;
        int heroTextGap = 6;
        int heroH = heroLogoSize + heroTextGap + 10;
        int stackH = centerH * 3 + centerGap * 2;
        int groupH = heroH + 12 + stackH;
        int topReserve = MARGIN + BTN_SQ + 10;
        int bottomReserve = MARGIN + BTN_SQ + 8;
        int maxTop = Math.max(topReserve, height - bottomReserve - groupH);
        int groupTop = Math.max(topReserve, Math.min(maxTop, (height - groupH) / 2));

        heroLogoX = (width - heroLogoSize) / 2;
        heroLogoY = groupTop;
        heroBrandX = (width - wBrand) / 2;
        heroBrandY = groupTop + heroLogoSize + heroTextGap;

        int cx = (width - centerW) / 2;
        int halfW = (centerW - centerGap) / 2;
        int cy = groupTop + heroH + 12;
        setCenterSlot(slotCenterBack, Action.BACK, IC_BACK, wiBack, LBL_BACK, wBack,
                false, 0, cx, cy, centerW, centerH);
        cy += centerH + centerGap;
        setCenterSlot(slotCenterJayver, Action.JAYVER_SETTINGS, null, 0, LBL_JAYVER, wJayver,
                true, 13, cx, cy, halfW, centerH);
        setCenterSlot(slotCenterMp, Action.MULTIPLAYER, IC_GROUP, wiGroup, LBL_MULTIPLAYER, wMp,
                false, 0, cx + halfW + centerGap, cy, halfW, centerH);
        cy += centerH + centerGap;
        setCenterSlot(slotCenterOpts, Action.OPTIONS, IC_SETTINGS, wiSettings, LBL_OPTIONS, wOpts,
                false, 0, cx, cy, halfW, centerH);
        setCenterSlot(slotCenterQuit, Action.QUIT_WORLD, IC_LOGOUT, wiLogout,
                local ? LBL_SAVE_QUIT : LBL_DISCONNECT, local ? wSaveQuit : wDisconnect,
                false, 0, cx + halfW + centerGap, cy, halfW, centerH);

        // Bottom-right icon strip.
        int by = height - MARGIN - BTN_SQ;
        int sx = width - MARGIN - BTN_SQ;
        setIconSlot(slotBotShots, Action.SCREENSHOTS, IC_FOLDER, wiFolder, sx, by, BTN_SQ, BTN_SQ, TIP_SHOTS, wtShots);
        sx -= GAP + BTN_SQ;
        setIconSlot(slotBotStats, Action.STATS, IC_CHART, wiChart, sx, by, BTN_SQ, BTN_SQ, TIP_STATS, wtStats);
        sx -= GAP + BTN_SQ;
        setIconSlot(slotBotAdv, Action.ADVANCEMENTS, IC_TROPHY, wiTrophy, sx, by, BTN_SQ, BTN_SQ, TIP_ADV, wtAdv);
        sx -= GAP + BTN_SQ;
        setIconSlot(slotBotTune, Action.JAYVER_SETTINGS, IC_TUNE, wiTune, sx, by, BTN_SQ, BTN_SQ, TIP_SETTINGS, wtSettings);
    }

    private static void setLogoSlot(Slot s, Action action, int x, int y, int w, int h,
                                    int logoSize, Component tip, int tipW) {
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

    private static void setIconSlot(Slot s, Action action, Component icon, int iconW,
                                    int x, int y, int w, int h, Component tip, int tipW) {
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

    private static void setCenterSlot(Slot s, Action action, Component icon, int iconW,
                                      Component label, int labelW, boolean useLogo, int logoSize,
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

    private void execute(Action action) {
        if (minecraft == null) {
            return;
        }
        switch (action) {
            case BACK -> minecraft.gui.setScreen(null);
            case MODS -> minecraft.gui.setScreen(new JayverOverlayScreen());
            case JAYVER_SETTINGS -> minecraft.gui.setScreen(new JayverSettingsScreen(this));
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

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        if (slotAccount.contains(event.x(), event.y())) {
            execute(Action.ACCOUNT);
            return true;
        }
        if (accountOpen) {
            if (!inside(event.x(), event.y(), dropX, dropY, DROPDOWN_W, DROPDOWN_H)) {
                accountOpen = false;
            }
            return true;
        }
        for (int i = 0; i < centerSlots.length; i++) {
            if (centerSlots[i].contains(event.x(), event.y())) {
                execute(centerSlots[i].action);
                return true;
            }
        }
        for (int i = 0; i < iconSlots.length; i++) {
            if (iconSlots[i].contains(event.x(), event.y())) {
                execute(iconSlots[i].action);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            if (accountOpen) {
                accountOpen = false;
                return true;
            }
            if (minecraft != null) {
                minecraft.gui.setScreen(null);
            }
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    private static float approach(float current, float target, double dt) {
        float factor = (float) (1.0 - Math.exp(-dt / HOVER_TAU_SEC));
        float next = current + (target - current) * factor;
        return Math.abs(target - next) < 0.002f ? target : next;
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
