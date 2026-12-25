package dev.jayver.client.fabric26.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.jayver.client.core.config.JayverConfig;
import dev.jayver.client.core.hud.HudWidget;
import dev.jayver.client.core.keybinds.BindMode;
import dev.jayver.client.core.keybinds.Keybind;
import dev.jayver.client.core.keybinds.KeybindManager;
import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;
import dev.jayver.client.core.modules.ModuleSettings;
import dev.jayver.client.core.ui.BackgroundPool;
import dev.jayver.client.core.ui.Ease;
import dev.jayver.client.fabric26.InputCodeMapper;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.JayverKeybinds;
import dev.jayver.client.fabric26.Theme;
import dev.jayver.client.fabric26.ui.JayverDisplaySpace;
import dev.jayver.client.fabric26.ui.JayverFx;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Smoked-obsidian R-Shift Mod Menu (MC 26.3).
 *
 * <ul>
 *   <li>Floating centered obsidian window with left 72px icon-rail sidebar.</li>
 *   <li>Unified header bar with tab title, search icon, and native borderless
 *       {@link EditBox} (preserving SDL3 {@code TextInputManager} lifecycle).</li>
 *   <li>Responsive 4-column (3-col narrow) icon tile grid with inline
 *       drill-down module options view and floating bottom category pill dock.</li>
 *   <li>Cohesive Keybinds &amp; Settings tabs sharing the exact same design system.</li>
 *   <li>Zero per-frame {@link net.minecraft.network.chat.Style}, {@code Hit}, or
 *       icon {@link Component} allocations.</li>
 * </ul>
 */
public final class JayverOverlayScreen extends Screen {

    private static final int RAIL_W = 62;
    private static final int HEADER_H = 30;
    private static final int TILE_H_MAX = 104;
    private static final int TILE_FOOTER_H_DEFAULT = 24;
    private static final int TILE_GAP_DEFAULT = 10;
    private static final int DOCK_H = 26;
    private static final int SETTING_ROW_H = 30;
    private static final int KEYBIND_ROW_H = 28;
    private static final int KEYBIND_ROW_STEP = 33;
    private static final double HOVER_TAU_SEC = 0.050;

    // Enabled states use restrained silver rather than a non-monochrome accent.
    private static final int ACTIVE_ACCENT = 0xFFE1E5EB;
    private static final int ACTIVE_BORDER = 0x667C8796;
    private static final int ACTIVE_BORDER_HOVER = 0x8896A1B0;
    private static final int ACTIVE_FOOTER = 0xE81C2027;
    private static final int ACTIVE_BADGE_BG = 0x24DCE2EA;
    private static final int SWITCH_ACTIVE_TRACK = 0xFF3A414B;

    private static final int[] COLOR_SWATCHES = {
            0xFFFFFFFF, 0xFF34D399, 0xFF38BDF8, 0xFFFBBF24,
            0xFFF87171, 0xFFFF5555, 0xFFA78BFA, 0xFFFB923C
    };

    // Cached static Components (zero per-frame allocs).
    private static final Component SEARCH_TITLE = Component.literal("Search modules");
    private static final Component LBL_MODS_RAIL = Theme.uiSmall("MODS");
    private static final Component LBL_KEYBINDS_RAIL = Theme.uiSmall("KEYBINDS");
    private static final Component LBL_EDIT_HUD_RAIL = Theme.uiSmall("EDIT HUD");
    private static final Component LBL_SETTINGS_RAIL = Theme.uiSmall("SETTINGS");

    private static final Component TITLE_MODS = Theme.ui("Mods");
    private static final Component TITLE_KEYBINDS = Theme.ui("Keybinds");
    private static final Component TITLE_SETTINGS = Theme.ui("Settings");
    private static final Component LBL_RESET = Theme.ui("Reset");
    private static final Component LBL_CONFIRM = Theme.ui("Confirm");
    private static final Component LBL_BACK_MODS = Theme.ui("Back to Mods");
    private static final Component LBL_BACK_HUD = Theme.ui("Back to HUD");
    private static final Component LBL_HUD_EDITOR = Theme.ui("Open HUD Editor");
    private static final Component LBL_RESET_WIDGET = Theme.ui("Reset Position & Scale");
    private static final Component LBL_EMPTY = Theme.ui("No modules match your search.");
    private static final Component LBL_GLOBAL = Theme.uiSmall("GLOBAL");
    private static final Component LBL_MODULES_HDR = Theme.uiSmall("MODULES");
    private static final Component LBL_KEYBIND_HINT =
            Theme.uiSmall("Click a bind to rebind  \u00b7  ESC cancels  \u00b7  Backspace/Del unbinds");
    private static final Component LBL_CONFLICT = Theme.uiSmall("Conflict");
    private static final Component LBL_SERVER_LOCK = Theme.uiSmall("Server Lock");

    private static final Component IC_GRID = Theme.icon(JayverFx.ICON_GRID);
    private static final Component IC_KEYBOARD = Theme.icon(JayverFx.ICON_KEYBOARD);
    private static final Component IC_EDIT = Theme.icon(JayverFx.ICON_EDIT);
    private static final Component IC_SETTINGS = Theme.icon(JayverFx.ICON_SETTINGS);
    private static final Component IC_SEARCH = Theme.icon(JayverFx.ICON_SEARCH);
    private static final Component IC_CLOSE = Theme.icon(JayverFx.ICON_CLOSE);
    private static final Component IC_BACK = Theme.icon(JayverFx.ICON_BACK);
    private static final Component IC_GAMEPAD = Theme.icon(JayverFx.ICON_GAMEPAD);
    private static final Component IC_SPRINT = Theme.icon(JayverFx.ICON_SPRINT);
    private static final Component IC_EYE = Theme.icon(JayverFx.ICON_VISIBILITY);
    private static final Component IC_CHART = Theme.icon(JayverFx.ICON_CHART);
    private static final Component IC_TUNE = Theme.icon(JayverFx.ICON_TUNE);

    // Large (20px) module tile icon Components.
    private static final Component LG_SPEED = Theme.iconLg(JayverFx.ICON_SPEED);
    private static final Component LG_COMPASS = Theme.iconLg(JayverFx.ICON_COMPASS);
    private static final Component LG_CLOCK = Theme.iconLg(JayverFx.ICON_CLOCK);
    private static final Component LG_CROSSHAIR = Theme.iconLg(JayverFx.ICON_CROSSHAIR);
    private static final Component LG_SUN = Theme.iconLg(JayverFx.ICON_SUN);
    private static final Component LG_SPRINT = Theme.iconLg(JayverFx.ICON_SPRINT);
    private static final Component LG_ZOOM = Theme.iconLg(JayverFx.ICON_ZOOM);
    private static final Component LG_CHAT = Theme.iconLg(JayverFx.ICON_CHAT);
    private static final Component LG_SHIELD = Theme.iconLg(JayverFx.ICON_SHIELD);
    private static final Component LG_EYE = Theme.iconLg(JayverFx.ICON_VISIBILITY);
    private static final Component LG_GAMEPAD = Theme.iconLg(JayverFx.ICON_GAMEPAD);
    private static final Component LG_CHART = Theme.iconLg(JayverFx.ICON_CHART);
    private static final Component LG_WIFI = Theme.iconLg(JayverFx.ICON_WIFI);
    private static final Component LG_CPU = Theme.iconLg(JayverFx.ICON_CPU);
    private static final Component LG_LAYERS = Theme.iconLg(JayverFx.ICON_LAYERS);
    private static final Component LG_KEYBOARD = Theme.iconLg(JayverFx.ICON_KEYBOARD);

    private static final Component[] CAT_LABELS = {
            Theme.uiSmall("All"),
            Theme.uiSmall("Combat"),
            Theme.uiSmall("Movement"),
            Theme.uiSmall("Visual"),
            Theme.uiSmall("HUD"),
            Theme.uiSmall("QoL")
    };
    private static final Component IC_SHIELD = Theme.icon(JayverFx.ICON_SHIELD);
    private static final Component[] CAT_ICONS = {
            IC_GRID, IC_SHIELD, IC_SPRINT, IC_EYE, IC_CHART, IC_TUNE
    };
    private static final ModuleCategory[] CAT_VALUES = {
            null, ModuleCategory.COMBAT, ModuleCategory.MOVEMENT,
            ModuleCategory.VISUAL, ModuleCategory.HUD, ModuleCategory.QOL
    };

    private static final String[][] GLOBAL_BINDS = {
            {KeybindManager.GLOBAL_MENU, "Open Jayver Client Menu"},
            {KeybindManager.GLOBAL_HUD_EDITOR, "Open HUD Editor"},
            {KeybindManager.GLOBAL_ZOOM, "Smooth Zoom"},
            {KeybindManager.GLOBAL_FREELOOK, "Freelook"},
            {KeybindManager.GLOBAL_SNAPLOOK, "Snaplook (Rear View)"}
    };

    private static final String[] SETTINGS_LABELS = {
            "Custom Title Screen", "Title Background Blur", "Obsidian Splash Screen",
            "HUD Glass Pills", "Show 1% Low FPS", "Show Biome in Coords",
            "24-hour Clock", "Keybind Toggle Feedback", "Keystrokes Embedded CPS",
            "Armor Numeric Durability", "Dynamic FPS Limiter", "Disable Terrain Fog",
            "Reduce Rain Particles", "Disable Entity Shadows",
            "PvP Items: Totems", "PvP Items: Golden Apples", "PvP Items: Ender Pearls",
            "PvP Items: Arrows", "PvP Items: End Crystals"
    };

    private enum Section { MODS, KEYBINDS, SETTINGS }

    private Section section = Section.MODS;
    private ModuleCategory filterCategory; // null = All
    private ClientModule activeModule; // non-null when inside inline Options drill-down
    private HudWidget activeHudWidget; // non-null when inside inline HUD widget settings panel
    private EditBox searchBox;
    private String searchQuery = "";
    private String capturingBindId;
    private boolean resetConfirmArmed;
    private long resetArmUntilMs;

    // Pooled mutable hit slots (zero per-frame Hit record allocations).
    private final List<HitSlot> hitPool = new ArrayList<>(64);
    private int hitCount;

    // Reusable buffers & caches.
    private final List<ClientModule> filteredBuf = new ArrayList<>(24);
    private final List<ClientModule> sortedBuf = new ArrayList<>(24);
    private final Map<String, Component> uiCache = new HashMap<>(64);
    private final Map<String, Component> smallCache = new HashMap<>(64);
    private final Map<Component, Integer> widthCache = new IdentityHashMap<>(128);
    private final Map<String, Float> hoverMap = new HashMap<>(16);
    private final Map<String, Float> tileHoverMap = new HashMap<>(32);
    private final Map<String, Float> hudHoverMap = new HashMap<>(16);
    private final Map<String, Float> switchAnimMap = new HashMap<>(32);
    private final Map<String, Float> hudSwitchAnimMap = new HashMap<>(24);
    private final float[] catHover = new float[6];
    private final float[] railHover = new float[4];

    private int cachedModuleCount = -1;
    private Component modCountBadge = Theme.uiSmall("0");
    private int modCountBadgeW;
    private Component searchHintComp = Theme.ui("Search mods\u2026").copy()
            .withStyle(Theme.UI_STYLE.withColor(Theme.TEXT_MUTED));

    // Cached icon widths (initialized lazily once).
    private boolean iconWidthsReady;
    private int wiGrid, wiKeyboard, wiEdit, wiSettings, wiSearch, wiClose, wiBack;
    private int wReset, wConfirm, wBackMods, wEmpty, wConflict, wServerLock;
    private final int[] catLabelW = new int[6];
    private final int[] catIconW = new int[6];

    // Layout geometry.
    private int winX, winY, winW, winH;
    private int mainX, mainY, mainW, mainH;
    private int headerX, headerY, headerW;
    private int headerResetW, headerCloseW, headerControlGap;
    private int searchBoxX, searchBoxY, searchBoxW;
    private int viewX, viewY, viewW, viewH;
    private int dockX, dockY, dockW;
    private int tileH = TILE_H_MAX;
    private int tileFooterH = TILE_FOOTER_H_DEFAULT;
    private int tileGap = TILE_GAP_DEFAULT;
    private double scrollY, maxScroll;
    private SliderDrag sliderDrag;
    private boolean draggingHudScale;
    private int hudScaleTrackX, hudScaleTrackW;
    private long lastFrameNs;

    public JayverOverlayScreen() {
        super(Component.literal("Jayver Client"));
    }

    private static final class HitSlot {
        int x, y, w, h;
        boolean inView;
        Consumer<MouseButtonEvent> action;

        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private void addHit(int x, int y, int w, int h, boolean inView, Consumer<MouseButtonEvent> action) {
        HitSlot slot;
        if (hitCount < hitPool.size()) {
            slot = hitPool.get(hitCount);
        } else {
            slot = new HitSlot();
            hitPool.add(slot);
        }
        slot.x = x;
        slot.y = y;
        slot.w = w;
        slot.h = h;
        slot.inView = inView;
        slot.action = action;
        hitCount++;
    }

    private record SliderDrag(ClientModule module, String key, int trackX, int trackW, double min, double max) {
    }

    private boolean isSearchFocused() {
        return searchBox != null && searchBox.isFocused();
    }

    private void setSearchFocused(boolean focused) {
        if (searchBox == null) {
            return;
        }
        boolean want = focused && activeModule == null && activeHudWidget == null
                && section == Section.MODS && headerW >= 112;
        if (searchBox.isFocused() != want) {
            searchBox.setFocused(want);
        }
        if (want) {
            setFocused(searchBox);
            capturingBindId = null;
        } else if (getFocused() == searchBox) {
            setFocused(null);
        }
    }

    @Override
    protected void init() {
        JayverFx.clearIconCache();
        int dw = JayverDisplaySpace.widthNormalized();
        int dh = JayverDisplaySpace.heightNormalized();
        winW = Math.min(688, Math.max(520, Math.round(dw * 0.72f)));
        winW = Math.min(winW, dw - 24);
        winH = Math.min(428, Math.max(320, Math.round(dh * 0.79f)));
        winH = Math.min(winH, dh - 24);
        winX = (dw - winW) / 2;
        winY = (dh - winH) / 2;

        mainX = winX + RAIL_W + 14;
        mainY = winY + 12;
        mainW = winW - RAIL_W - 28;
        mainH = winH - 24;

        headerX = mainX;
        headerY = mainY;
        headerResetW = 48;
        headerCloseW = HEADER_H;
        headerControlGap = 6;
        int rightClusterW = headerResetW + headerCloseW + headerControlGap * 2;
        headerW = Math.max(120, mainW - rightClusterW);

        viewX = mainX;
        viewY = mainY + HEADER_H + 12;
        viewW = mainW;
        viewH = Math.max(120, winY + winH - 12 - viewY);
        int gridViewportH = Math.max(100, viewH - DOCK_H - 10);
        tileGap = TILE_GAP_DEFAULT;
        tileFooterH = TILE_FOOTER_H_DEFAULT;
        tileH = Math.max(82, Math.min(TILE_H_MAX, (gridViewportH - tileGap * 2) / 3));

        JayverClientState state = JayverClient26Mod.state();
        int modCount = state == null ? 0 : state.registry().all().size();
        if (modCount != cachedModuleCount) {
            cachedModuleCount = modCount;
            String cntStr = Integer.toString(modCount);
            modCountBadge = Theme.uiSmall(cntStr);
            modCountBadgeW = Theme.textRenderer().width(modCountBadge);
            searchHintComp = Component.literal("Search " + modCount + " mods\u2026")
                    .withStyle(Theme.UI_STYLE.withColor(Theme.TEXT_MUTED));
        }

        // Preserve query & focus across resize.
        String prevQuery = searchBox != null ? searchBox.getValue() : searchQuery;
        boolean wasFocused = searchBox != null && searchBox.isFocused()
                && section == Section.MODS && activeModule == null && activeHudWidget == null && headerW >= 112;

        searchBox = new EditBox(font, headerX + 56, headerY + 7, Math.max(1, headerW - 76), 10, SEARCH_TITLE);
        searchBox.setBordered(false);
        searchBox.setMaxLength(64);
        searchBox.setTextColor(Theme.TEXT_PRIMARY);
        searchBox.setTextColorUneditable(Theme.TEXT_MUTED);
        searchBox.setTextShadow(false);
        searchBox.setHint(searchHintComp);
        searchBox.setValue(prevQuery);
        searchBox.setResponder(q -> {
            searchQuery = q;
            scrollY = 0;
        });
        searchBox.setVisible(section == Section.MODS && activeModule == null && activeHudWidget == null && headerW >= 112);
        addWidget(searchBox);
        if (wasFocused) {
            setSearchFocused(true);
        }
        lastFrameNs = System.nanoTime();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0x8006070A);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        ensureIconWidths();
        hitCount = 0;
        long nowNs = System.nanoTime();
        double dt = lastFrameNs == 0L ? (1.0 / 60.0) : Math.max(0.0, Math.min(0.25, (nowNs - lastFrameNs) / 1.0e9));
        lastFrameNs = nowNs;

        if (resetConfirmArmed && System.currentTimeMillis() > resetArmUntilMs) {
            resetConfirmArmed = false;
        }

        int mx = JayverDisplaySpace.mouseXNormalized(mouseX);
        int my = JayverDisplaySpace.mouseYNormalized(mouseY);

        JayverDisplaySpace.beginNormalized(ctx);
        try {
            JayverFx.shadow(ctx, winX, winY, winW, winH, 9.0f, 14.0f, 0x99000000);
            JayverFx.card(ctx, winX, winY, winW, winH, 9.0f, 0xF20B0D11, 0x1EFFFFFF);
            JayverFx.topSpecular(ctx, winX, winY, winW, 9.0f, 0x1CFFFFFF);

            drawRail(ctx, mx, my, dt);
            drawHeaderBar(ctx, mx, my, delta, dt);

            if (section == Section.MODS) {
                if (activeModule != null) {
                    drawModuleOptionsView(ctx, activeModule, mx, my, dt);
                } else if (activeHudWidget != null) {
                    drawHudOptionsView(ctx, activeHudWidget, mx, my, dt);
                } else {
                    drawModsGridView(ctx, mx, my, dt);
                    drawCategoryDock(ctx, mx, my, dt);
                }
            } else if (section == Section.KEYBINDS) {
                drawKeybindsView(ctx, mx, my, dt);
            } else {
                drawSettingsView(ctx, mx, my, dt);
            }
        } finally {
            JayverDisplaySpace.endNormalized(ctx);
        }
    }

    // ------------------------------------------------------------------
    // Left 72px Icon-Rail Sidebar
    // ------------------------------------------------------------------

    private void drawRail(GuiGraphicsExtractor ctx, int mouseX, int mouseY, double dt) {
        ctx.fill(winX + RAIL_W, winY + 8, winX + RAIL_W + 1, winY + winH - 8, Theme.DIVIDER);

        int logoSz = 20;
        Theme.logo(ctx, winX + (RAIL_W - logoSz) / 2, winY + 14, logoSz);

        int tileW = RAIL_W - 10;
        int tileX = winX + 5;
        int topY = winY + 46;
        int tileH = 38;
        int gap = 6;

        drawRailTile(ctx, 0, tileX, topY, tileW, tileH, IC_GRID, wiGrid, LBL_MODS_RAIL,
                section == Section.MODS, false, mouseX, mouseY, dt, c -> switchSection(Section.MODS));
        int y2 = topY + tileH + gap;
        drawRailTile(ctx, 1, tileX, y2, tileW, tileH, IC_KEYBOARD, wiKeyboard, LBL_KEYBINDS_RAIL,
                section == Section.KEYBINDS, false, mouseX, mouseY, dt, c -> switchSection(Section.KEYBINDS));

        int bottomBlockH = tileH * 2 + gap;
        int bottomStart = Math.max(y2 + tileH + 10, winY + winH - 8 - bottomBlockH);
        ctx.fill(winX + 8, bottomStart - 5, winX + RAIL_W - 8, bottomStart - 4, Theme.DIVIDER);

        drawRailTile(ctx, 2, tileX, bottomStart, tileW, tileH, IC_EDIT, wiEdit, LBL_EDIT_HUD_RAIL,
                false, false, mouseX, mouseY, dt, c -> {
                    setSearchFocused(false);
                    minecraft.gui.setScreen(new JayverHudEditorScreen(this));
                });
        drawRailTile(ctx, 3, tileX, bottomStart + tileH + gap, tileW, tileH, IC_SETTINGS, wiSettings, LBL_SETTINGS_RAIL,
                section == Section.SETTINGS, false, mouseX, mouseY, dt, c -> switchSection(Section.SETTINGS));
    }

    private void drawRailTile(GuiGraphicsExtractor ctx, int idx, int x, int y, int w, int h,
                              Component icon, int iconW, Component label, boolean active,
                              boolean showCountBadge, int mouseX, int mouseY, double dt,
                              Consumer<MouseButtonEvent> action) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        railHover[idx] = approach(railHover[idx], (hover || active) ? 1.0f : 0.0f, dt);
        float t = railHover[idx];
        if (active) {
            JayverFx.fillRoundedRect(ctx, x, y, w, h, 5.0f, Theme.SURFACE_ACTIVE);
        } else if (t > 0.02f) {
            JayverFx.fillRoundedRect(ctx, x, y, w, h, 5.0f, scaleAlpha(0xFF1A1D25, t));
        }

        int icColor = active ? Theme.TEXT_PRIMARY : Ease.lerpColor(0xFF8E95A2, Theme.TEXT_PRIMARY, t);
        int lblW = cachedWidth(label);
        int iconY = y + (h <= 26 ? 5 : 6);
        int lblY = y + h - 9;
        ctx.text(Theme.textRenderer(), icon, x + (w - iconW) / 2, iconY, icColor, false);
        Theme.uiSmall(ctx, label, x + (w - lblW) / 2, lblY, icColor);

        addHit(x, y, w, h, false, action);
    }

    private void switchSection(Section target) {
        if (section != target || activeModule != null || activeHudWidget != null) {
            section = target;
            activeModule = null;
            activeHudWidget = null;
            draggingHudScale = false;
            scrollY = 0;
            capturingBindId = null;
            setSearchFocused(false);
            if (searchBox != null) {
                searchBox.setVisible(target == Section.MODS);
            }
        }
    }

    // ------------------------------------------------------------------
    // Top Header Bar (unified recessed title + search + Reset + Close)
    // ------------------------------------------------------------------

    private void drawHeaderBar(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta, double dt) {
        JayverFx.card(ctx, headerX, headerY, headerW, HEADER_H, 4.5f,
                Theme.SURFACE_RECESSED, isSearchFocused() ? 0x36FFFFFF : 0x16FFFFFF);

        Component titleComp = section == Section.MODS
                ? TITLE_MODS
                : (section == Section.KEYBINDS ? TITLE_KEYBINDS : TITLE_SETTINGS);
        int titleW = cachedWidth(titleComp);
        Theme.ui(ctx, titleComp, headerX + 9, headerY + (HEADER_H - 8) / 2, Theme.TEXT_PRIMARY);

        if (section == Section.MODS && activeModule == null && activeHudWidget == null && headerW >= 112) {
            int sepX = headerX + 9 + titleW + 8;
            ctx.fill(sepX, headerY + 6, sepX + 1, headerY + HEADER_H - 6, Theme.DIVIDER);
            int iconX = sepX + 7;
            JayverFx.icon(ctx, IC_SEARCH, iconX, headerY + (HEADER_H - 4) / 2, Theme.TEXT_MUTED);

            searchBoxX = iconX + wiSearch + 5;
            searchBoxY = headerY + (HEADER_H - 8) / 2;
            searchBoxW = Math.max(24, (headerX + headerW) - searchBoxX - (searchQuery.isEmpty() ? 8 : 20));
            if (searchBox != null) {
                searchBox.setVisible(true);
                searchBox.setX(-1000);
                searchBox.setY(-1000);
                searchBox.setWidth(searchBoxW);
            }
            if (searchQuery.isEmpty()) {
                Theme.ui(ctx, searchHintComp, searchBoxX, searchBoxY, Theme.TEXT_MUTED);
            } else {
                String shown = trimUi(searchQuery, Math.max(20, searchBoxW - 6));
                Theme.ui(ctx, cachedUi(shown), searchBoxX, searchBoxY, Theme.TEXT_PRIMARY);
            }
            if (isSearchFocused() && ((System.currentTimeMillis() / 520L) & 1L) == 0L) {
                int caretX = searchBoxX + (searchQuery.isEmpty() ? 0 : Theme.uiWidth(trimUi(searchQuery, Math.max(20, searchBoxW - 6)))) + 1;
                ctx.fill(caretX, searchBoxY - 1, caretX + 1, searchBoxY + 9, Theme.TEXT_PRIMARY);
            }
            if (!searchQuery.isEmpty()) {
                int cx = headerX + headerW - 15;
                boolean ch = inside(mouseX, mouseY, cx - 3, headerY + 3, 16, HEADER_H - 6);
                JayverFx.icon(ctx, IC_CLOSE, cx, headerY + (HEADER_H - 4) / 2,
                        ch ? Theme.TEXT_PRIMARY : Theme.TEXT_SECONDARY);
            }
        } else if (activeModule != null) {
            int sepX = headerX + 9 + titleW + 8;
            ctx.fill(sepX, headerY + 6, sepX + 1, headerY + HEADER_H - 6, Theme.DIVIDER);
            Theme.ui(ctx, cachedUi(activeModule.name()), sepX + 8, headerY + (HEADER_H - 8) / 2, Theme.TEXT_SECONDARY);
        } else if (activeHudWidget != null) {
            int sepX = headerX + 9 + titleW + 8;
            ctx.fill(sepX, headerY + 6, sepX + 1, headerY + HEADER_H - 6, Theme.DIVIDER);
            Theme.ui(ctx, cachedUi(activeHudWidget.label()), sepX + 8, headerY + (HEADER_H - 8) / 2, Theme.TEXT_SECONDARY);
        }

        // Reset button.
        int resetW = headerResetW;
        int resetX = headerX + headerW + headerControlGap;
        boolean rHover = inside(mouseX, mouseY, resetX, headerY, resetW, HEADER_H);
        float rt = stepHover("hdr:reset", rHover, dt);
        int rFill = resetConfirmArmed ? 0x55EF4444 : Ease.lerpColor(Theme.SURFACE_BG, Theme.SURFACE_HOVER, rt);
        int rBorder = resetConfirmArmed ? 0x99F87171 : Ease.lerpColor(Theme.BORDER_IDLE, Theme.BORDER_HOVER, rt);
        JayverFx.card(ctx, resetX, headerY, resetW, HEADER_H, 4.5f, rFill, rBorder);
        Component rLbl = resetConfirmArmed ? LBL_CONFIRM : LBL_RESET;
        int rLblW = resetConfirmArmed ? wConfirm : wReset;
        Theme.ui(ctx, rLbl, resetX + (resetW - rLblW) / 2, headerY + (HEADER_H - 8) / 2,
                resetConfirmArmed ? 0xFFFFFFFF : Ease.lerpColor(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, rt));
        addHit(resetX, headerY, resetW, HEADER_H, false, c -> handleResetClick());

        // Close button.
        int closeX = resetX + resetW + headerControlGap;
        int closeW = headerCloseW;
        boolean cHover = inside(mouseX, mouseY, closeX, headerY, closeW, HEADER_H);
        float ct = stepHover("hdr:close", cHover, dt);
        JayverFx.card(ctx, closeX, headerY, closeW, HEADER_H, 4.5f,
                Ease.lerpColor(Theme.SURFACE_BG, Theme.SURFACE_HOVER, ct),
                Ease.lerpColor(Theme.BORDER_IDLE, Theme.BORDER_HOVER, ct));
        JayverFx.iconCentered(ctx, IC_CLOSE, wiClose, closeX, headerY, closeW, HEADER_H,
                Ease.lerpColor(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, ct));
        addHit(closeX, headerY, closeW, HEADER_H, false, c -> onClose());
    }

    private void handleResetClick() {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        if (!resetConfirmArmed) {
            resetConfirmArmed = true;
            resetArmUntilMs = System.currentTimeMillis() + 3000L;
            return;
        }
        resetConfirmArmed = false;
        if (section == Section.KEYBINDS) {
            state.keybinds().resetDefaults();
            JayverKeybinds.syncFromManager(state.keybinds());
        } else {
            for (ClientModule m : state.registry().all()) {
                m.settings().loadFrom(m.settings().defaults());
                m.setEnabled(false);
            }
            state.hud().resetToDefaults();
        }
        state.save();
    }

    // ------------------------------------------------------------------
    // Mods 4-Column Icon Tile Grid
    // ------------------------------------------------------------------

    private void drawModsGridView(GuiGraphicsExtractor ctx, int mouseX, int mouseY, double dt) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        int gridBottomPad = DOCK_H + 6;
        int clipBottom = viewY + viewH - gridBottomPad;

        JayverDisplaySpace.clip(ctx, viewX - 2, viewY - 2, viewW + 4, (clipBottom - viewY) + 4);

        // Compact FastClient-style dense grid: 2-4 columns across standard Minecraft GUI scales.
        int cols = viewW >= 470 ? 4 : (viewW >= 320 ? 3 : (viewW >= 200 ? 2 : 1));
        int tileW = (viewW - (cols - 1) * tileGap) / cols;
        int contentH = 0;

        if (filterCategory == ModuleCategory.HUD) {
            int idx = 0;
            int y = viewY - (int) scrollY;
            int rows = 0;
            for (HudWidget widget : state.hud().all()) {
                int col = idx % cols;
                int row = idx / cols;
                rows = row + 1;
                int tx = viewX + col * (tileW + tileGap);
                int ty = y + row * (tileH + tileGap);
                if (ty + tileH >= viewY - 12 && ty <= clipBottom + 12) {
                    drawHudTile(ctx, state, widget, tx, ty, tileW, tileH, mouseX, mouseY, dt);
                }
                idx++;
            }
            contentH = rows * tileH + Math.max(0, rows - 1) * tileGap + 8;
        } else {
            fillFilteredModules(state);
            int total = filteredBuf.size();
            int rows = (total + cols - 1) / cols;
            int y = viewY - (int) scrollY;
            for (int i = 0; i < total; i++) {
                ClientModule mod = filteredBuf.get(i);
                int col = i % cols;
                int row = i / cols;
                int tx = viewX + col * (tileW + tileGap);
                int ty = y + row * (tileH + tileGap);
                if (ty + tileH >= viewY - 12 && ty <= clipBottom + 12) {
                    drawModuleTile(ctx, state, mod, tx, ty, tileW, tileH, mouseX, mouseY, dt);
                }
            }
            if (total == 0) {
                Theme.ui(ctx, LBL_EMPTY, viewX + (viewW - wEmpty) / 2, viewY + 26, Theme.TEXT_MUTED);
            }
            contentH = rows * tileH + Math.max(0, rows - 1) * tileGap + 8;
        }

        maxScroll = Math.max(0, contentH - (clipBottom - viewY));
        scrollY = Math.max(0, Math.min(scrollY, maxScroll));
        JayverDisplaySpace.unclip(ctx);
        drawThinScrollbar(ctx, viewX + viewW + 4, viewY, clipBottom - viewY);
    }

    private void drawModuleTile(GuiGraphicsExtractor ctx, JayverClientState state, ClientModule mod,
                                int x, int y, int w, int h, int mouseX, int mouseY, double dt) {
        boolean locked = state.fairPlay().isLocked(mod.id());
        boolean enabled = mod.isEnabled() && !locked;
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        float ht = stepHover(tileHoverMap, mod.id(), hover, dt);

        int topFill = Ease.lerpColor(0xFF10131A, 0xFF151922, ht);
        int footerFill = enabled
                ? Ease.lerpColor(0xFF1B202A, 0xFF222836, ht)
                : Ease.lerpColor(0xFF151820, 0xFF1B1F29, ht);
        int border = locked
                ? 0x70FBBF24
                : (enabled
                    ? Ease.lerpColor(0x66DCE4F0, 0x99FFFFFF, ht)
                    : Ease.lerpColor(0x1CFFFFFF, 0x36FFFFFF, ht));
        int specular = enabled ? 0x38FFFFFF : (hover ? 0x1EFFFFFF : 0x0EFFFFFF);

        JayverFx.twoToneCard(ctx, x, y, w, h, tileFooterH, 6.5f,
                topFill, footerFill, border, specular);

        // Sleek animated pill toggle switch (top-left).
        int swX = x + 7;
        int swY = y + 6;
        int swW = 24;
        int swH = 12;
        int swHitX = x + 3;
        int swHitY = y + 2;
        int swHitW = 32;
        int swHitH = 20;
        boolean swHover = inside(mouseX, mouseY, swHitX, swHitY, swHitW, swHitH);
        float st = stepTarget(switchAnimMap, mod.id(), enabled ? 1.0f : 0.0f, dt);
        JayverFx.toggleSwitch(ctx, swX, swY, swW, swH, st, swHover ? 1.0f : 0.0f, locked);

        // Top-right gear button.
        int gx = x + w - 20;
        int gy = y + 4;
        boolean gHover = inside(mouseX, mouseY, gx, gy, 16, 16);
        if (gHover) {
            JayverFx.fillRoundedRect(ctx, gx, gy, 16, 16, 4.0f, 0x22FFFFFF);
        }
        JayverFx.iconCentered(ctx, IC_SETTINGS, wiSettings, gx, gy, 16, 16,
                gHover ? Theme.TEXT_PRIMARY : 0xFF8C94A4);

        // Upper showcase zone: bespoke 120x120 / 60x60 monochrome duotone PNG icon (with glyph fallback).
        int zoneY = y + 16;
        int zoneH = Math.max(24, h - tileFooterH - 16);
        int iconSize = Math.max(28, Math.min(32, zoneH - 6));
        int iconColor = locked
                ? scaleAlpha(Theme.WARN, 0.85f)
                : (enabled
                    ? 0xFFFFFFFF
                    : scaleAlpha(0xFFFFFFFF, 0.45f + ht * 0.30f));
        if (!JayverFx.drawCustomIcon(ctx, mod.id(), x, zoneY, w, zoneH, iconSize, iconColor)) {
            Component lgIcon = moduleIcon(mod.id());
            int icW = cachedWidth(lgIcon);
            JayverFx.iconLgCentered(ctx, lgIcon, icW, x, zoneY - 2, w, zoneH + 2, iconColor);
        }

        int footerY = y + h - tileFooterH;
        Component nameComp = cachedSmall(trimSmall(mod.name(), Math.max(24, w - 14)));
        int nameW = cachedWidth(nameComp);
        int nameColor = locked ? Theme.WARN : (enabled ? Theme.TEXT_PRIMARY : Ease.lerpColor(0xFFB0B7C5, Theme.TEXT_PRIMARY, ht));
        Theme.uiSmall(ctx, nameComp, x + (w - nameW) / 2, footerY + (tileFooterH - 7) / 2, nameColor);

        // Reverse hit order: switch (added last) takes priority; body & gear open settings.
        addHit(x, y, w, h, true, c -> openModuleOptions(mod));
        addHit(gx, gy, 16, 16, true, c -> openModuleOptions(mod));
        addHit(swHitX, swHitY, swHitW, swHitH, true, c -> {
            if (!locked) {
                mod.toggle();
                state.save();
            }
        });
    }

    private void drawHudTile(GuiGraphicsExtractor ctx, JayverClientState state, HudWidget widget,
                             int x, int y, int w, int h, int mouseX, int mouseY, double dt) {
        boolean enabled = widget.isVisible();
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        float ht = stepHover(hudHoverMap, widget.id(), hover, dt);

        int topFill = Ease.lerpColor(0xFF10131A, 0xFF151922, ht);
        int footerFill = enabled
                ? Ease.lerpColor(0xFF1B202A, 0xFF222836, ht)
                : Ease.lerpColor(0xFF151820, 0xFF1B1F29, ht);
        int border = enabled
                ? Ease.lerpColor(0x66DCE4F0, 0x99FFFFFF, ht)
                : Ease.lerpColor(0x1CFFFFFF, 0x36FFFFFF, ht);
        int specular = enabled ? 0x38FFFFFF : (hover ? 0x1EFFFFFF : 0x0EFFFFFF);

        JayverFx.twoToneCard(ctx, x, y, w, h, tileFooterH, 6.5f,
                topFill, footerFill, border, specular);

        // Sleek animated pill toggle switch (top-left).
        int swX = x + 7;
        int swY = y + 6;
        int swW = 24;
        int swH = 12;
        int swHitX = x + 3;
        int swHitY = y + 2;
        int swHitW = 32;
        int swHitH = 20;
        boolean swHover = inside(mouseX, mouseY, swHitX, swHitY, swHitW, swHitH);
        float st = stepTarget(hudSwitchAnimMap, widget.id(), enabled ? 1.0f : 0.0f, dt);
        JayverFx.toggleSwitch(ctx, swX, swY, swW, swH, st, swHover ? 1.0f : 0.0f, false);

        // Top-right gear button.
        int gx = x + w - 20;
        int gy = y + 4;
        boolean gHover = inside(mouseX, mouseY, gx, gy, 16, 16);
        if (gHover) {
            JayverFx.fillRoundedRect(ctx, gx, gy, 16, 16, 4.0f, 0x22FFFFFF);
        }
        JayverFx.iconCentered(ctx, IC_SETTINGS, wiSettings, gx, gy, 16, 16,
                gHover ? Theme.TEXT_PRIMARY : 0xFF8C94A4);

        // Upper showcase zone: bespoke 120x120 / 60x60 monochrome duotone PNG icon (with glyph fallback).
        int zoneY = y + 16;
        int zoneH = Math.max(24, h - tileFooterH - 16);
        int iconSize = Math.max(28, Math.min(32, zoneH - 6));
        int iconColor = enabled
                ? 0xFFFFFFFF
                : scaleAlpha(0xFFFFFFFF, 0.45f + ht * 0.30f);
        if (!JayverFx.drawCustomIcon(ctx, widget.id(), x, zoneY, w, zoneH, iconSize, iconColor)) {
            Component icon = hudIcon(widget.id());
            JayverFx.iconLgCentered(ctx, icon, cachedWidth(icon), x, zoneY - 2, w, zoneH + 2, iconColor);
        }

        int footerY = y + h - tileFooterH;
        Component name = cachedSmall(trimSmall(widget.label(), Math.max(24, w - 14)));
        int nameW = cachedWidth(name);
        Theme.uiSmall(ctx, name, x + (w - nameW) / 2, footerY + (tileFooterH - 7) / 2,
                enabled ? Theme.TEXT_PRIMARY : Ease.lerpColor(0xFFB0B7C5, Theme.TEXT_PRIMARY, ht));

        // Reverse hit order: switch toggles visibility; body & gear open HUD widget settings.
        addHit(x, y, w, h, true, c -> openHudOptions(widget));
        addHit(gx, gy, 16, 16, true, c -> openHudOptions(widget));
        addHit(swHitX, swHitY, swHitW, swHitH, true, c -> {
            widget.setVisible(!widget.isVisible());
            state.save();
        });
    }

    private void openModuleOptions(ClientModule mod) {
        setSearchFocused(false);
        activeHudWidget = null;
        activeModule = mod;
        scrollY = 0;
        if (searchBox != null) {
            searchBox.setVisible(false);
        }
    }

    private void openHudOptions(HudWidget widget) {
        setSearchFocused(false);
        activeModule = null;
        activeHudWidget = widget;
        draggingHudScale = false;
        scrollY = 0;
        if (searchBox != null) {
            searchBox.setVisible(false);
        }
    }

    // ------------------------------------------------------------------
    // Floating Bottom Category Pill Dock
    // ------------------------------------------------------------------

    private void drawCategoryDock(GuiGraphicsExtractor ctx, int mouseX, int mouseY, double dt) {
        int pad = 2;
        int pillGap = 2;
        boolean compact = viewW < 380;
        int totalW = pad * 2;
        for (int i = 0; i < CAT_LABELS.length; i++) {
            totalW += compact ? 14 + catIconW[i] : 6 + catIconW[i] + 4 + catLabelW[i] + 6;
            if (i + 1 < CAT_LABELS.length) totalW += pillGap;
        }
        dockW = Math.min(viewW, totalW);
        dockX = viewX + (viewW - dockW) / 2;
        dockY = winY + winH - 7 - DOCK_H;

        JayverFx.card(ctx, dockX, dockY, dockW, DOCK_H, 5.0f, 0xF2111318, 0x1AFFFFFF);

        int px = dockX + pad;
        int ph = DOCK_H - pad * 2;
        int py = dockY + pad;
        for (int i = 0; i < CAT_LABELS.length; i++) {
            ModuleCategory cat = CAT_VALUES[i];
            int pw = compact ? 14 + catIconW[i] : 6 + catIconW[i] + 4 + catLabelW[i] + 6;
            if (px + pw > dockX + dockW - pad) {
                break;
            }
            boolean active = filterCategory == cat;
            boolean hover = inside(mouseX, mouseY, px, py, pw, ph);
            catHover[i] = approach(catHover[i], (hover || active) ? 1.0f : 0.0f, dt);

            if (active) {
                JayverFx.fillRoundedRect(ctx, px, py, pw, ph, 3.5f, 0xFF242730);
            } else if (catHover[i] > 0.02f) {
                JayverFx.fillRoundedRect(ctx, px, py, pw, ph, 3.5f, scaleAlpha(0xFF1A1D25, catHover[i]));
            }

            int fg = active ? 0xFFFFFFFF : Ease.lerpColor(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, catHover[i]);
            JayverFx.icon(ctx, CAT_ICONS[i], compact ? px + (pw - catIconW[i]) / 2 : px + 6,
                    py + (ph - 4) / 2, fg);
            if (!compact) {
                Theme.uiSmall(ctx, CAT_LABELS[i], px + 6 + catIconW[i] + 4, py + (ph - 7) / 2, fg);
            }

            final ModuleCategory target = cat;
            addHit(px, py, pw, ph, false, c -> {
                filterCategory = target;
                scrollY = 0;
            });
            px += pw + pillGap;
        }
    }

    // ------------------------------------------------------------------
    // Inline Module Options Drill-Down
    // ------------------------------------------------------------------

    private void drawModuleOptionsView(GuiGraphicsExtractor ctx, ClientModule mod,
                                       int mouseX, int mouseY, double dt) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        // Clean drill-down bar: Back button · Module Name + ON/OFF toggle + Keybind chip.
        int barH = 28;
        int backW = 10 + wiBack + 5 + wBackMods + 10;
        boolean bHover = inside(mouseX, mouseY, viewX, viewY, backW, barH);
        JayverFx.card(ctx, viewX, viewY, backW, barH, 6.0f,
                bHover ? Theme.SURFACE_HOVER : Theme.SURFACE_BG,
                bHover ? Theme.BORDER_HOVER : Theme.BORDER_IDLE);
        JayverFx.icon(ctx, IC_BACK, viewX + 9, viewY + (barH - 11) / 2,
                bHover ? Theme.TEXT_PRIMARY : Theme.TEXT_SECONDARY);
        Theme.ui(ctx, LBL_BACK_MODS, viewX + 9 + wiBack + 5, viewY + (barH - 9) / 2, Theme.TEXT_PRIMARY);
        addHit(viewX, viewY, backW, barH, false, c -> {
            activeModule = null;
            scrollY = 0;
            capturingBindId = null;
            if (searchBox != null) {
                searchBox.setVisible(section == Section.MODS);
            }
        });

        // Right-aligned ON/OFF pill toggle + clickable Keybind chip.
        boolean enabled = mod.isEnabled();
        int toggleW = 46;
        int tx = viewX + viewW - toggleW;
        drawPillSwitch(ctx, tx, viewY + 5, toggleW, 20, enabled);
        addHit(tx, viewY + 5, toggleW, 20, false, c -> {
            if (!state.fairPlay().isLocked(mod.id())) {
                mod.toggle();
                state.save();
            }
        });

        String bindId = KeybindManager.moduleBindId(mod.id());
        Keybind bind = state.keybinds().get(bindId);
        boolean capturing = bindId.equals(capturingBindId);
        String bindTxt = capturing ? "Press Key\u2026" : bind.displayName();
        Component bindComp = cachedSmall(bindTxt);
        int bw = Math.max(54, cachedWidth(bindComp) + 18);
        int bx = tx - 8 - bw;
        JayverFx.card(ctx, bx, viewY + 5, bw, 20, 6.0f,
                capturing ? 0x44FBBF24 : Theme.SURFACE_BG,
                capturing ? 0xAAFBBF24 : Theme.BORDER_IDLE);
        Theme.uiSmall(ctx, bindComp, bx + (bw - cachedWidth(bindComp)) / 2, viewY + 11,
                capturing ? Theme.WARN : Theme.TEXT_PRIMARY);
        addHit(bx, viewY + 5, bw, 20, false, c -> {
            setSearchFocused(false);
            capturingBindId = capturing ? null : bindId;
        });

        // Bind mode chip (TOGGLE / HOLD).
        String modeStr = bind.mode().name();
        Component modeComp = cachedSmall(modeStr);
        int mw = cachedWidth(modeComp) + 14;
        int mx = bx - 6 - mw;
        JayverFx.card(ctx, mx, viewY + 5, mw, 20, 6.0f,
                bind.mode() == BindMode.HOLD ? Theme.SURFACE_ACTIVE : Theme.SURFACE_BG, Theme.BORDER_IDLE);
        Theme.uiSmall(ctx, modeComp, mx + 7, viewY + 11, Theme.TEXT_SECONDARY);
        addHit(mx, viewY + 5, mw, 20, false, c -> {
            BindMode next = bind.mode() == BindMode.TOGGLE ? BindMode.HOLD : BindMode.TOGGLE;
            state.keybinds().setMode(bindId, next);
            JayverKeybinds.syncFromManager(state.keybinds());
            state.save();
        });

        // Scrollable list of module options.
        int listY = viewY + barH + 10;
        int listH = Math.max(40, viewY + viewH - listY);
        JayverDisplaySpace.clip(ctx, viewX - 2, listY - 2, viewW + 4, listH + 4);

        int y = listY - (int) scrollY;
        int totalH = 0;

        // Description header line.
        Component descComp = cachedSmall(mod.description());
        Theme.uiSmall(ctx, descComp, viewX + 2, y + 2, Theme.TEXT_MUTED);
        y += 18;
        totalH += 18;

        for (ModuleSettings.Descriptor desc : mod.settings().descriptors().values()) {
            if (y + SETTING_ROW_H >= listY - 8 && y <= listY + listH + 8) {
                drawSettingRow(ctx, state, mod, desc, viewX, y, viewW, SETTING_ROW_H, mouseX, mouseY);
            }
            y += SETTING_ROW_H + 6;
            totalH += SETTING_ROW_H + 6;
        }

        maxScroll = Math.max(0, totalH - listH);
        scrollY = Math.max(0, Math.min(scrollY, maxScroll));
        JayverDisplaySpace.unclip(ctx);
        drawThinScrollbar(ctx, viewX + viewW + 4, listY, listH);
    }

    private void drawHudOptionsView(GuiGraphicsExtractor ctx, HudWidget widget,
                                    int mouseX, int mouseY, double dt) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        int barH = 28;
        int backW = 10 + wiBack + 5 + cachedWidth(LBL_BACK_HUD) + 10;
        boolean bHover = inside(mouseX, mouseY, viewX, viewY, backW, barH);
        JayverFx.card(ctx, viewX, viewY, backW, barH, 6.0f,
                bHover ? Theme.SURFACE_HOVER : Theme.SURFACE_BG,
                bHover ? Theme.BORDER_HOVER : Theme.BORDER_IDLE);
        JayverFx.icon(ctx, IC_BACK, viewX + 9, viewY + (barH - 11) / 2,
                bHover ? Theme.TEXT_PRIMARY : Theme.TEXT_SECONDARY);
        Theme.ui(ctx, LBL_BACK_HUD, viewX + 9 + wiBack + 5, viewY + (barH - 9) / 2, Theme.TEXT_PRIMARY);
        addHit(viewX, viewY, backW, barH, false, c -> {
            activeHudWidget = null;
            draggingHudScale = false;
            scrollY = 0;
            if (searchBox != null) {
                searchBox.setVisible(section == Section.MODS);
            }
        });

        boolean visible = widget.isVisible();
        int toggleW = 40;
        int tx = viewX + viewW - toggleW;
        boolean swHover = inside(mouseX, mouseY, tx, viewY + 4, toggleW, 20);
        float st = stepTarget(hudSwitchAnimMap, widget.id(), visible ? 1.0f : 0.0f, dt);
        JayverFx.toggleSwitch(ctx, tx, viewY + 5, toggleW, 18, st, swHover ? 1.0f : 0.0f, false);
        addHit(tx, viewY + 4, toggleW, 20, false, c -> {
            widget.setVisible(!widget.isVisible());
            state.save();
        });

        int y = viewY + barH + 10;

        // Compact header summary card with bespoke icon.
        int infoH = 48;
        JayverFx.card(ctx, viewX, y, viewW, infoH, 7.0f, Theme.SURFACE_BG, Theme.BORDER_IDLE);
        int iconBox = 34;
        JayverFx.fillRoundedRect(ctx, viewX + 8, y + (infoH - iconBox) / 2, iconBox, iconBox, 6.0f, Theme.SURFACE_RECESSED);
        int iconColor = visible ? 0xFFFFFFFF : scaleAlpha(0xFFFFFFFF, 0.50f);
        if (!JayverFx.drawCustomIcon(ctx, widget.id(), viewX + 8, y + (infoH - iconBox) / 2, iconBox, iconBox, 24, iconColor)) {
            Component fallback = hudIcon(widget.id());
            JayverFx.iconLgCentered(ctx, fallback, cachedWidth(fallback),
                    viewX + 8, y + (infoH - iconBox) / 2, iconBox, iconBox, iconColor);
        }
        Theme.ui(ctx, cachedUi(widget.label()), viewX + 52, y + 12, Theme.TEXT_PRIMARY);
        Theme.uiSmall(ctx, cachedSmall("Anchor: " + widget.anchor().name()), viewX + 52, y + 27, Theme.TEXT_MUTED);
        y += infoH + 8;

        // Scale slider row (0.50x .. 2.00x).
        int rowH = SETTING_ROW_H;
        JayverFx.card(ctx, viewX, y, viewW, rowH, 7.0f, Theme.SURFACE_BG, Theme.BORDER_IDLE);
        Theme.ui(ctx, cachedUi("Scale"), viewX + 12, y + (rowH - 9) / 2, Theme.TEXT_PRIMARY);
        double frac = Math.max(0.0, Math.min(1.0, (widget.scale() - HudWidget.MIN_SCALE) / (HudWidget.MAX_SCALE - HudWidget.MIN_SCALE)));
        String shown = String.format(Locale.ROOT, "%.2fx", widget.scale());
        Component valComp = cachedSmall(shown);
        int vw = cachedWidth(valComp);
        int trackW = Math.min(150, Math.max(70, viewW / 3));
        int trackX = viewX + viewW - trackW - vw - 22;
        int trackY = y + rowH / 2 - 2;
        hudScaleTrackX = trackX;
        hudScaleTrackW = trackW;
        JayverFx.fillRoundedRect(ctx, trackX, trackY, trackW, 4, 2.0f, 0x26FFFFFF);
        int fillW = Math.max(4, Math.round(trackW * (float) frac));
        JayverFx.fillRoundedRect(ctx, trackX, trackY, fillW, 4, 2.0f, ACTIVE_ACCENT);
        int knobX = trackX + Math.round((trackW - 8) * (float) frac);
        JayverFx.fillRoundedRect(ctx, knobX, trackY - 2, 8, 8, 4.0f, 0xFFFFFFFF);
        Theme.uiSmall(ctx, valComp, viewX + viewW - vw - 12, y + (rowH - 7) / 2, Theme.TEXT_SECONDARY);
        addHit(trackX - 6, y, trackW + 12, rowH, false, c -> {
            draggingHudScale = true;
            applyHudScaleAt(widget, JayverDisplaySpace.mouseXNormalized(c.x()));
        });
        y += rowH + 8;

        // Action row: Reset Position & Scale | Open HUD Editor.
        int btnGap = 8;
        int btnW = (viewW - btnGap) / 2;
        int btnH = 28;
        boolean rstHover = inside(mouseX, mouseY, viewX, y, btnW, btnH);
        JayverFx.card(ctx, viewX, y, btnW, btnH, 6.0f,
                rstHover ? Theme.SURFACE_HOVER : Theme.SURFACE_BG,
                rstHover ? Theme.BORDER_HOVER : Theme.BORDER_IDLE);
        Theme.ui(ctx, LBL_RESET_WIDGET, viewX + (btnW - cachedWidth(LBL_RESET_WIDGET)) / 2,
                y + (btnH - 8) / 2, rstHover ? Theme.TEXT_PRIMARY : Theme.TEXT_SECONDARY);
        addHit(viewX, y, btnW, btnH, false, c -> {
            widget.resetToDefaults();
            state.save();
        });

        int edX = viewX + btnW + btnGap;
        boolean edHover = inside(mouseX, mouseY, edX, y, btnW, btnH);
        JayverFx.card(ctx, edX, y, btnW, btnH, 6.0f,
                edHover ? Theme.SURFACE_ACTIVE : Theme.SURFACE_BG,
                edHover ? Theme.BORDER_HOVER : ACTIVE_BORDER);
        Theme.ui(ctx, LBL_HUD_EDITOR, edX + (btnW - cachedWidth(LBL_HUD_EDITOR)) / 2,
                y + (btnH - 8) / 2, Theme.TEXT_PRIMARY);
        addHit(edX, y, btnW, btnH, false, c -> {
            setSearchFocused(false);
            minecraft.gui.setScreen(new JayverHudEditorScreen(this));
        });
    }

    private void applyHudScaleAt(HudWidget widget, double mouseX) {
        double frac = hudScaleTrackW <= 0 ? 0.0 : (mouseX - hudScaleTrackX) / hudScaleTrackW;
        frac = Math.max(0.0, Math.min(1.0, frac));
        double scale = HudWidget.MIN_SCALE + frac * (HudWidget.MAX_SCALE - HudWidget.MIN_SCALE);
        widget.setScale(scale);
    }

    private void drawSettingRow(GuiGraphicsExtractor ctx, JayverClientState state, ClientModule module,
                                ModuleSettings.Descriptor desc, int x, int y, int w, int h,
                                int mouseX, int mouseY) {
        JayverFx.card(ctx, x, y, w, h, 7.0f, Theme.SURFACE_BG, Theme.BORDER_IDLE);
        Theme.ui(ctx, cachedUi(prettyKey(desc.key())), x + 12, y + (h - 9) / 2, Theme.TEXT_PRIMARY);

        switch (desc.kind()) {
            case BOOLEAN -> {
                boolean val = module.settings().getBoolean(desc.key());
                int sw = 34;
                drawPillSwitch(ctx, x + w - sw - 10, y + (h - 16) / 2, sw, 16, val);
                addHit(x, y, w, h, true, c -> {
                    module.settings().set(desc.key(), !module.settings().getBoolean(desc.key()));
                    state.save();
                });
            }
            case INT, DOUBLE -> {
                double min = desc.min();
                double max = desc.max();
                double current = desc.kind() == ModuleSettings.Kind.INT
                        ? module.settings().getInt(desc.key())
                        : module.settings().getDouble(desc.key());
                double frac = max <= min ? 0.0 : Math.max(0.0, Math.min(1.0, (current - min) / (max - min)));
                String shown = desc.kind() == ModuleSettings.Kind.INT
                        ? Integer.toString((int) Math.round(current))
                        : String.format(Locale.ROOT, "%.2f", current);
                Component valComp = cachedSmall(shown);
                int vw = cachedWidth(valComp);
                int trackW = Math.min(140, Math.max(60, w / 3));
                int trackX = x + w - trackW - vw - 22;
                int trackY = y + h / 2 - 2;
                JayverFx.fillRoundedRect(ctx, trackX, trackY, trackW, 4, 2.0f, 0x26FFFFFF);
                int fillW = Math.max(4, Math.round(trackW * (float) frac));
                JayverFx.fillRoundedRect(ctx, trackX, trackY, fillW, 4, 2.0f, ACTIVE_ACCENT);
                int knobX = trackX + Math.round((trackW - 8) * (float) frac);
                JayverFx.fillRoundedRect(ctx, knobX, trackY - 2, 8, 8, 4.0f, 0xFFFFFFFF);
                Theme.uiSmall(ctx, valComp, x + w - vw - 12, y + (h - 7) / 2, Theme.TEXT_SECONDARY);

                SliderDrag drag = new SliderDrag(module, desc.key(), trackX, trackW, min, max);
                addHit(trackX - 6, y, trackW + 12, h, true, c -> {
                    sliderDrag = drag;
                    applySliderAt(drag, JayverDisplaySpace.mouseXNormalized(c.x()));
                });
            }
            case COLOR -> {
                int current = module.settings().getColor(desc.key());
                int sw = 14;
                int sx = x + w - COLOR_SWATCHES.length * (sw + 4) - 8;
                for (int swatch : COLOR_SWATCHES) {
                    boolean active = (swatch & 0x00FFFFFF) == (current & 0x00FFFFFF);
                    if (active) {
                        JayverFx.drawRoundedOutline(ctx, sx - 2, y + (h - sw) / 2 - 2, sw + 4, sw + 4, 5.0f, 0xFFFFFFFF);
                    }
                    JayverFx.fillRoundedRect(ctx, sx, y + (h - sw) / 2, sw, sw, 4.0f, swatch);
                    final int pick = swatch;
                    addHit(sx - 1, y + (h - sw) / 2 - 1, sw + 2, sw + 2, true, c -> {
                        module.settings().set(desc.key(), pick);
                        state.save();
                    });
                    sx += sw + 4;
                }
            }
            case STRING -> {
                List<String> choices = desc.choices();
                if (!choices.isEmpty()) {
                    String current = module.settings().getString(desc.key());
                    int px = x + w - 10;
                    for (int i = choices.size() - 1; i >= 0; i--) {
                        String choice = choices.get(i);
                        Component cc = cachedSmall(choice);
                        int cw = cachedWidth(cc) + 14;
                        px -= cw;
                        boolean active = choice.equalsIgnoreCase(current);
                        JayverFx.fillRoundedRect(ctx, px, y + 6, cw, h - 12, 5.0f,
                                active ? Theme.SURFACE_ACTIVE : Theme.SURFACE_RECESSED);
                        Theme.uiSmall(ctx, cc, px + 7, y + (h - 7) / 2,
                                active ? 0xFFFFFFFF : Theme.TEXT_SECONDARY);
                        final String pick = choice;
                        addHit(px, y + 6, cw, h - 12, true, c -> {
                            module.settings().set(desc.key(), pick);
                            state.save();
                        });
                        px -= 4;
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Keybinds View
    // ------------------------------------------------------------------

    private void drawKeybindsView(GuiGraphicsExtractor ctx, int mouseX, int mouseY, double dt) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        Theme.uiSmall(ctx, LBL_KEYBIND_HINT, viewX + 2, viewY + 2, Theme.TEXT_MUTED);
        int listY = viewY + 18;
        int listH = Math.max(40, viewH - 18);

        JayverDisplaySpace.clip(ctx, viewX - 2, listY - 2, viewW + 4, listH + 4);
        int y = listY - (int) scrollY;
        int totalH = 0;
        Set<String> conflicts = state.keybinds().conflicts();

        Theme.uiSmall(ctx, LBL_GLOBAL, viewX + 2, y + 2, Theme.TEXT_MUTED);
        y += 14;
        totalH += 14;
        for (String[] row : GLOBAL_BINDS) {
            if (y + KEYBIND_ROW_H >= listY - 12 && y <= listY + listH + 12) {
                drawBindRow(ctx, state, row[0], row[1], viewX, y, viewW, KEYBIND_ROW_H,
                        conflicts.contains(row[0]), mouseX, mouseY);
            }
            y += KEYBIND_ROW_STEP;
            totalH += KEYBIND_ROW_STEP;
        }

        y += 8;
        totalH += 8;
        Theme.uiSmall(ctx, LBL_MODULES_HDR, viewX + 2, y + 2, Theme.TEXT_MUTED);
        y += 14;
        totalH += 14;

        sortedBuf.clear();
        sortedBuf.addAll(state.registry().all());
        sortedBuf.sort(Comparator.comparing(ClientModule::name));
        for (ClientModule mod : sortedBuf) {
            if (KeybindManager.isGlobalBackedModule(mod.id())) {
                continue;
            }
            String id = KeybindManager.moduleBindId(mod.id());
            if (y + KEYBIND_ROW_H >= listY - 12 && y <= listY + listH + 12) {
                drawBindRow(ctx, state, id, mod.name(), viewX, y, viewW, KEYBIND_ROW_H,
                        conflicts.contains(id), mouseX, mouseY);
            }
            y += KEYBIND_ROW_STEP;
            totalH += KEYBIND_ROW_STEP;
        }

        maxScroll = Math.max(0, totalH - listH);
        scrollY = Math.max(0, Math.min(scrollY, maxScroll));
        JayverDisplaySpace.unclip(ctx);
        drawThinScrollbar(ctx, viewX + viewW + 4, listY, listH);
    }

    private void drawBindRow(GuiGraphicsExtractor ctx, JayverClientState state, String bindId, String label,
                             int x, int y, int w, int h, boolean conflict, int mouseX, int mouseY) {
        boolean capturing = bindId.equals(capturingBindId);
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        JayverFx.card(ctx, x, y, w, h, 5.5f,
                hover ? 0xFF171B24 : 0xFF11141B,
                capturing ? 0xAAFBBF24 : (conflict ? 0x55FBBF24 : 0x16FFFFFF));

        Keybind bind = state.keybinds().get(bindId);
        int keyW = 86;
        int modeW = 54;
        int keyX = x + w - keyW - 6;
        int modeX = keyX - modeW - 6;
        int rightEdge = (conflict && !capturing) ? (modeX - wConflict - 18) : (modeX - 12);
        int maxLabelW = Math.max(48, rightEdge - (x + 12));
        Theme.ui(ctx, cachedUi(trimUi(label, maxLabelW)), x + 12, y + (h - 8) / 2, Theme.TEXT_PRIMARY);

        if (conflict && !capturing) {
            Theme.uiSmall(ctx, LBL_CONFLICT, modeX - wConflict - 10, y + (h - 7) / 2, Theme.WARN);
        }

        Component modeComp = cachedSmall(bind.mode().name());
        JayverFx.fillRoundedRect(ctx, modeX, y + 5, modeW, h - 10, 5.0f,
                bind.mode() == BindMode.HOLD ? Theme.SURFACE_ACTIVE : Theme.SURFACE_RECESSED);
        Theme.uiSmall(ctx, modeComp, modeX + (modeW - cachedWidth(modeComp)) / 2, y + (h - 7) / 2, Theme.TEXT_SECONDARY);
        addHit(modeX, y + 5, modeW, h - 10, true, c -> {
            BindMode next = bind.mode() == BindMode.TOGGLE ? BindMode.HOLD : BindMode.TOGGLE;
            state.keybinds().setMode(bindId, next);
            JayverKeybinds.syncFromManager(state.keybinds());
            state.save();
        });

        String keyTxt = capturing ? "Press Key\u2026" : bind.displayName();
        Component keyComp = cachedSmall(keyTxt);
        JayverFx.fillRoundedRect(ctx, keyX, y + 5, keyW, h - 10, 5.0f,
                capturing ? 0x44FBBF24 : Theme.SURFACE_RECESSED);
        Theme.uiSmall(ctx, keyComp, keyX + (keyW - cachedWidth(keyComp)) / 2, y + (h - 7) / 2,
                capturing || conflict ? Theme.WARN : Theme.TEXT_PRIMARY);
        addHit(keyX, y + 5, keyW, h - 10, true, c -> {
            setSearchFocused(false);
            capturingBindId = capturing ? null : bindId;
        });
    }

    // ------------------------------------------------------------------
    // Client Settings View
    // ------------------------------------------------------------------

    private void drawSettingsView(GuiGraphicsExtractor ctx, int mouseX, int mouseY, double dt) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        var c = state.config().client;
        JayverDisplaySpace.clip(ctx, viewX - 2, viewY - 2, viewW + 4, viewH + 4);

        int y = viewY - (int) scrollY;
        int totalH = 0;
        int rowH = SETTING_ROW_H;

        // Menu & Loading Background selector row.
        if (y + rowH >= viewY - 12 && y <= viewY + viewH + 12) {
            boolean hover = inside(mouseX, mouseY, viewX, y, viewW, rowH);
            JayverFx.card(ctx, viewX, y, viewW, rowH, 7.0f,
                    hover ? Theme.SURFACE_HOVER : Theme.SURFACE_BG, Theme.BORDER_IDLE);
            Theme.ui(ctx, cachedUi("Menu & Loading Background"), viewX + 12, y + (rowH - 9) / 2, Theme.TEXT_PRIMARY);
            Component bgComp = cachedSmall(BackgroundPool.displayName(c.backgroundMode));
            int bw = cachedWidth(bgComp) + 14;
            JayverFx.fillRoundedRect(ctx, viewX + viewW - bw - 8, y + 5, bw, rowH - 10, 5.0f, ACTIVE_BADGE_BG);
            Theme.uiSmall(ctx, bgComp, viewX + viewW - bw - 1, y + (rowH - 7) / 2, ACTIVE_ACCENT);
            addHit(viewX, y, viewW, rowH, true, click -> JayverBackgrounds.cycleMode(minecraft));
        }
        y += rowH + 4;
        totalH += rowH + 4;

        for (int i = 0; i < SETTINGS_LABELS.length; i++) {
            if (y + rowH >= viewY - 12 && y <= viewY + viewH + 12) {
                boolean hover = inside(mouseX, mouseY, viewX, y, viewW, rowH);
                JayverFx.card(ctx, viewX, y, viewW, rowH, 7.0f,
                        hover ? Theme.SURFACE_HOVER : Theme.SURFACE_BG, Theme.BORDER_IDLE);
                Theme.ui(ctx, cachedUi(SETTINGS_LABELS[i]), viewX + 12, y + (rowH - 9) / 2, Theme.TEXT_PRIMARY);
                drawPillSwitch(ctx, viewX + viewW - 42, y + (rowH - 16) / 2, 34, 16, getClientSetting(c, i));
                final int idx = i;
                addHit(viewX, y, viewW, rowH, true, click -> {
                    toggleClientSetting(c, idx);
                    state.save();
                });
            }
            y += rowH + 4;
            totalH += rowH + 4;
        }

        maxScroll = Math.max(0, totalH - viewH);
        scrollY = Math.max(0, Math.min(scrollY, maxScroll));
        JayverDisplaySpace.unclip(ctx);
        drawThinScrollbar(ctx, viewX + viewW + 4, viewY, viewH);
    }

    private static boolean getClientSetting(JayverConfig.ClientSettings c, int idx) {
        return switch (idx) {
            case 0 -> c.customTitleScreen;
            case 1 -> c.titleBackgroundBlur;
            case 2 -> c.customSplashScreen;
            case 3 -> c.hudStyle == JayverConfig.HudStyle.PILL;
            case 4 -> c.showFpsLow;
            case 5 -> c.showCoordsBiome;
            case 6 -> c.clock24h;
            case 7 -> c.bindFeedback;
            case 8 -> c.keystrokesShowCps;
            case 9 -> c.armorNumericDurability;
            case 10 -> c.dynamicFpsLimiter;
            case 11 -> c.disableTerrainFog;
            case 12 -> c.reduceRainParticles;
            case 13 -> c.disableEntityShadows;
            case 14 -> c.pvpItemsTotems;
            case 15 -> c.pvpItemsGapples;
            case 16 -> c.pvpItemsPearls;
            case 17 -> c.pvpItemsArrows;
            case 18 -> c.pvpItemsCrystals;
            default -> false;
        };
    }

    private static void toggleClientSetting(JayverConfig.ClientSettings c, int idx) {
        switch (idx) {
            case 0 -> c.customTitleScreen = !c.customTitleScreen;
            case 1 -> c.titleBackgroundBlur = !c.titleBackgroundBlur;
            case 2 -> c.customSplashScreen = !c.customSplashScreen;
            case 3 -> c.hudStyle = c.hudStyle == JayverConfig.HudStyle.PILL
                    ? JayverConfig.HudStyle.NATIVE : JayverConfig.HudStyle.PILL;
            case 4 -> c.showFpsLow = !c.showFpsLow;
            case 5 -> c.showCoordsBiome = !c.showCoordsBiome;
            case 6 -> c.clock24h = !c.clock24h;
            case 7 -> c.bindFeedback = !c.bindFeedback;
            case 8 -> c.keystrokesShowCps = !c.keystrokesShowCps;
            case 9 -> c.armorNumericDurability = !c.armorNumericDurability;
            case 10 -> c.dynamicFpsLimiter = !c.dynamicFpsLimiter;
            case 11 -> c.disableTerrainFog = !c.disableTerrainFog;
            case 12 -> c.reduceRainParticles = !c.reduceRainParticles;
            case 13 -> c.disableEntityShadows = !c.disableEntityShadows;
            case 14 -> c.pvpItemsTotems = !c.pvpItemsTotems;
            case 15 -> c.pvpItemsGapples = !c.pvpItemsGapples;
            case 16 -> c.pvpItemsPearls = !c.pvpItemsPearls;
            case 17 -> c.pvpItemsArrows = !c.pvpItemsArrows;
            case 18 -> c.pvpItemsCrystals = !c.pvpItemsCrystals;
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------
    // Shared Primitives
    // ------------------------------------------------------------------

    private void drawPillSwitch(GuiGraphicsExtractor ctx, int x, int y, int w, int h, boolean on) {
        JayverFx.toggleSwitch(ctx, x, y, w, h, on ? 1.0f : 0.0f, 0.0f, false);
    }

    private void drawThinScrollbar(GuiGraphicsExtractor ctx, int x, int y, int h) {
        if (maxScroll <= 0 || h <= 16) {
            return;
        }
        int thumbH = Math.max(18, Math.round((float) (h * h / (h + maxScroll))));
        int thumbY = y + Math.round((float) ((scrollY / maxScroll) * (h - thumbH)));
        JayverFx.fillRoundedRect(ctx, x, thumbY, 3, thumbH, 1.5f, 0x38FFFFFF);
    }

    // ------------------------------------------------------------------
    // Input Handling (preserving SDL3 EditBox lifecycle)
    // ------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (capturingBindId != null) {
            int canonicalMouse = InputCodeMapper.sdlToCanonicalMouse(event.button());
            if (canonicalMouse >= 0) {
                JayverClientState state = JayverClient26Mod.state();
                if (state != null) {
                    BindMode mode = state.keybinds().get(capturingBindId).mode();
                    state.keybinds().set(capturingBindId, Keybind.mouse(canonicalMouse, mode));
                    JayverKeybinds.syncFromManager(state.keybinds());
                    state.save();
                }
            }
            capturingBindId = null;
            return true;
        }

        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }

        double mx = JayverDisplaySpace.mouseXNormalized(event.x());
        double my = JayverDisplaySpace.mouseYNormalized(event.y());

        if (section == Section.MODS && activeModule == null && activeHudWidget == null && searchBox != null && headerW >= 112) {
            if (!searchQuery.isEmpty() && inside(mx, my, headerX + headerW - 23, headerY + 5, 20, HEADER_H - 10)) {
                searchBox.setValue("");
                searchBox.moveCursorToEnd(false);
                scrollY = 0;
                setSearchFocused(true);
                return true;
            }
            if (inside(mx, my, headerX, headerY, headerW, HEADER_H)) {
                setSearchFocused(true);
                searchBox.moveCursorToEnd(false);
                return true;
            }
        }

        setSearchFocused(false);
        int viewBottom = (section == Section.MODS && activeModule == null && activeHudWidget == null)
                ? (viewY + viewH - DOCK_H - 6)
                : (viewY + viewH);
        boolean overView = inside(mx, my, viewX, viewY, viewW, Math.max(0, viewBottom - viewY));
        for (int i = hitCount - 1; i >= 0; i--) {
            HitSlot hit = hitPool.get(i);
            if (hit.inView && !overView) {
                continue;
            }
            if (hit.contains(mx, my)) {
                hit.action.accept(event);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (sliderDrag != null) {
            applySliderAt(sliderDrag, JayverDisplaySpace.mouseXNormalized(event.x()));
            return true;
        }
        if (draggingHudScale && activeHudWidget != null) {
            applyHudScaleAt(activeHudWidget, JayverDisplaySpace.mouseXNormalized(event.x()));
            return true;
        }
        if (isSearchFocused() && searchBox.mouseDragged(event, deltaX, deltaY)) {
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (sliderDrag != null || draggingHudScale) {
            sliderDrag = null;
            draggingHudScale = false;
            JayverClientState state = JayverClient26Mod.state();
            if (state != null) {
                state.save();
            }
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amountX, double amountY) {
        double mx = JayverDisplaySpace.mouseXNormalized(mouseX);
        double my = JayverDisplaySpace.mouseYNormalized(mouseY);
        if (inside(mx, my, viewX, viewY, viewW, viewH)) {
            scrollY = Math.max(0, Math.min(scrollY - amountY * 26, maxScroll));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, amountX, amountY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (capturingBindId != null) {
            if (event.key() == InputConstants.KEY_ESCAPE) {
                capturingBindId = null;
                return true;
            }
            JayverClientState state = JayverClient26Mod.state();
            if (state != null) {
                if (event.key() == InputConstants.KEY_BACKSPACE || event.key() == InputConstants.KEY_DELETE) {
                    state.keybinds().unbind(capturingBindId);
                } else {
                    int glfw = InputCodeMapper.sdlToGlfwKey(event.key());
                    BindMode mode = state.keybinds().get(capturingBindId).mode();
                    state.keybinds().set(capturingBindId, Keybind.key(glfw, mode));
                }
                JayverKeybinds.syncFromManager(state.keybinds());
                state.save();
            }
            capturingBindId = null;
            return true;
        }

        if (isSearchFocused()) {
            if (event.key() == InputConstants.KEY_ESCAPE || event.key() == InputConstants.KEY_RETURN) {
                setSearchFocused(false);
                return true;
            }
            searchBox.keyPressed(event);
            return true;
        }

        if (event.isEscape()) {
            if (activeModule != null || activeHudWidget != null) {
                activeModule = null;
                activeHudWidget = null;
                draggingHudScale = false;
                scrollY = 0;
                if (searchBox != null) {
                    searchBox.setVisible(section == Section.MODS);
                }
                return true;
            }
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (isSearchFocused() && capturingBindId == null) {
            return searchBox.charTyped(event);
        }
        return super.charTyped(event);
    }

    @Override
    public void removed() {
        setSearchFocused(false);
        super.removed();
    }

    @Override
    public void onClose() {
        setSearchFocused(false);
        JayverClientState state = JayverClient26Mod.state();
        if (state != null) {
            state.save();
        }
        minecraft.gui.setScreen(null);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------
    // Icon mapping & cached helpers
    // ------------------------------------------------------------------

    private static Component moduleIcon(String id) {
        return switch (id) {
            case "fullbright" -> LG_SUN;
            case "time_changer" -> LG_CLOCK;
            case "weather_changer" -> LG_SUN;
            case "smooth_zoom" -> LG_ZOOM;
            case "toggle_sprint", "toggle_sneak" -> LG_SPRINT;
            case "snaplook", "freelook" -> LG_COMPASS;
            case "custom_crosshair" -> LG_CROSSHAIR;
            case "custom_hitboxes" -> LG_CROSSHAIR;
            case "hit_color", "viewmodel_tweak" -> LG_GAMEPAD;
            case "no_hurt_cam", "low_fire" -> LG_SHIELD;
            case "dynamic_fov" -> LG_SPEED;
            case "chat_tab_qol" -> LG_CHAT;
            case "particle_multiplier", "visual_clarity" -> LG_EYE;
            default -> LG_LAYERS;
        };
    }

    private static Component hudIcon(String id) {
        return switch (id) {
            case "fps" -> LG_SPEED;
            case "frame_time" -> LG_CPU;
            case "coords", "direction" -> LG_COMPASS;
            case "clock" -> LG_CLOCK;
            case "ping" -> LG_WIFI;
            case "armor", "pvp_items" -> LG_SHIELD;
            case "keystrokes" -> LG_KEYBOARD;
            case "cps", "combo", "reach" -> LG_GAMEPAD;
            case "target_hud" -> LG_CROSSHAIR;
            case "effects", "cooldowns" -> LG_CHART;
            default -> LG_CHART;
        };
    }

    private void ensureIconWidths() {
        if (iconWidthsReady) {
            return;
        }
        iconWidthsReady = true;
        Font font = Theme.textRenderer();
        wiGrid = font.width(IC_GRID);
        wiKeyboard = font.width(IC_KEYBOARD);
        wiEdit = font.width(IC_EDIT);
        wiSettings = font.width(IC_SETTINGS);
        wiSearch = font.width(IC_SEARCH);
        wiClose = font.width(IC_CLOSE);
        wiBack = font.width(IC_BACK);
        wReset = font.width(LBL_RESET);
        wConfirm = font.width(LBL_CONFIRM);
        wBackMods = font.width(LBL_BACK_MODS);
        wEmpty = font.width(LBL_EMPTY);
        wConflict = font.width(LBL_CONFLICT);
        wServerLock = font.width(LBL_SERVER_LOCK);
        for (int i = 0; i < CAT_LABELS.length; i++) {
            catLabelW[i] = font.width(CAT_LABELS[i]);
            catIconW[i] = font.width(CAT_ICONS[i]);
        }
    }

    private Component cachedUi(String text) {
        Component c = uiCache.get(text);
        if (c == null) {
            c = Theme.ui(text);
            uiCache.put(text, c);
        }
        return c;
    }

    private Component cachedSmall(String text) {
        Component c = smallCache.get(text);
        if (c == null) {
            c = Theme.uiSmall(text);
            smallCache.put(text, c);
        }
        return c;
    }

    private int cachedWidth(Component comp) {
        Integer w = widthCache.get(comp);
        if (w == null) {
            w = Theme.textRenderer().width(comp);
            widthCache.put(comp, w);
        }
        return w;
    }

    private float stepHover(String key, boolean hovered, double dt) {
        return stepHover(hoverMap, key, hovered, dt);
    }

    private float stepHover(Map<String, Float> map, String key, boolean hovered, double dt) {
        Float curObj = map.get(key);
        float cur = curObj == null ? 0.0f : curObj;
        float next = approach(cur, hovered ? 1.0f : 0.0f, dt);
        if (curObj == null || next != cur) {
            map.put(key, next);
        }
        return next;
    }

    private float stepTarget(Map<String, Float> map, String key, float target, double dt) {
        Float curObj = map.get(key);
        if (curObj == null) {
            map.put(key, target);
            return target;
        }
        float cur = curObj;
        float next = approach(cur, target, dt);
        if (next != cur) {
            map.put(key, next);
        }
        return next;
    }

    private void fillFilteredModules(JayverClientState state) {
        filteredBuf.clear();
        String q = searchQuery.trim().toLowerCase(Locale.ROOT);
        for (ClientModule m : state.registry().all()) {
            if (filterCategory != null && filterCategory != ModuleCategory.HUD && m.category() != filterCategory) {
                continue;
            }
            if (!q.isEmpty()
                    && !m.name().toLowerCase(Locale.ROOT).contains(q)
                    && !m.description().toLowerCase(Locale.ROOT).contains(q)
                    && !m.id().toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            filteredBuf.add(m);
        }
        filteredBuf.sort(Comparator.comparing(ClientModule::name));
    }

    private void applySliderAt(SliderDrag drag, double mouseX) {
        double frac = drag.trackW() <= 0 ? 0.0 : (mouseX - drag.trackX()) / drag.trackW();
        frac = Math.max(0.0, Math.min(1.0, frac));
        double val = drag.min() + frac * (drag.max() - drag.min());
        ModuleSettings.Descriptor desc = drag.module().settings().descriptors().get(drag.key());
        if (desc == null) return;
        if (desc.kind() == ModuleSettings.Kind.INT) {
            drag.module().settings().set(drag.key(), (int) Math.round(val));
        } else {
            drag.module().settings().set(drag.key(), val);
        }
    }

    private static String prettyKey(String key) {
        if (key == null || key.isEmpty()) return "";
        StringBuilder out = new StringBuilder(key.length() + 4);
        for (int i = 0; i < key.length(); i++) {
            char c = key.charAt(i);
            if (i == 0) out.append(Character.toUpperCase(c));
            else if (Character.isUpperCase(c)) out.append(' ').append(c);
            else out.append(c);
        }
        return out.toString();
    }

    private static float approach(float current, float target, double dt) {
        float factor = (float) (1.0 - Math.exp(-dt / HOVER_TAU_SEC));
        float next = current + (target - current) * factor;
        return Math.abs(target - next) < 0.002f ? target : next;
    }

    private static int scaleAlpha(int argb, float mul) {
        int a = Math.round(((argb >>> 24) & 0xFF) * Math.max(0.0f, Math.min(1.0f, mul)));
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    private static String trimUi(String text, int maxW) {
        if (text == null || Theme.uiWidth(text) <= maxW) {
            return text == null ? "" : text;
        }
        String out = text;
        while (out.length() > 1 && Theme.uiWidth(out + "\u2026") > maxW) {
            out = out.substring(0, out.length() - 1);
        }
        return out + "\u2026";
    }

    private static String trimSmall(String text, int maxW) {
        if (Theme.uiSmallWidth(text) <= maxW) {
            return text;
        }
        String out = text;
        while (out.length() > 1 && Theme.uiSmallWidth(out + "\u2026") > maxW) {
            out = out.substring(0, out.length() - 1);
        }
        return out + "\u2026";
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
