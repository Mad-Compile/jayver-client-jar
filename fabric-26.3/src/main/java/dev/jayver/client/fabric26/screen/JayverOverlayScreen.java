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
import dev.jayver.client.core.ui.MotionState;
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
 * Quiet-luxury smoked-obsidian Mod Menu, Keybinds &amp; Client Settings (MC 26.3).
 *
 * <ul>
 *   <li>Unified {@link JayverDisplaySpace} ({@code 960x540}) normalized layout with
 *       live background blur scrim and smooth open fade/scale entrance.</li>
 *   <li>Crisp horizontal left navigation rail with bespoke keyboard icon, sliding
 *       active pill indicator, and bottom version footer.</li>
 *   <li>Two-tone obsidian module &amp; HUD cards with high-contrast animated
 *       emerald pill switches, aligned gear icons, and pixel-snapped bespoke
 *       monochrome duotone PNG icons.</li>
 *   <li>Kinetic damped smooth scrolling with gradient fade masks, sliding category
 *       dock indicator, and zero per-frame allocations in hot render paths.</li>
 *   <li>Preserves native borderless {@link EditBox} SDL3 text-input lifecycle.</li>
 * </ul>
 */
public final class JayverOverlayScreen extends Screen {

    public enum Section { MODS, KEYBINDS, SETTINGS }

    private static final int RAIL_W = 108;
    private static final int RAIL_ROW_H = 24;
    private static final int RAIL_ROW_GAP = 3;
    private static final int HEADER_H = 30;
    private static final int TILE_H_MAX = 104;
    private static final int TILE_FOOTER_H_DEFAULT = 24;
    private static final int TILE_GAP_DEFAULT = 10;
    private static final int DOCK_H = 26;
    private static final int SETTING_ROW_H = 30;
    private static final int KEYBIND_ROW_H = 28;
    private static final int KEYBIND_ROW_STEP = 33;
    private static final int WINDOW_BG_RGB = 0x0B0D11;

    private static final double OPEN_TAU_SEC = 0.110;
    private static final double HOVER_TAU_SEC = MotionState.HOVER_TAU_SEC;
    private static final double SWITCH_TAU_SEC = 0.055;
    private static final double SLIDE_TAU_SEC = 0.055;
    private static final double SCROLL_TAU_SEC = 0.055;
    private static final double SUBVIEW_TAU_SEC = 0.085;

    private static final int ACTIVE_BORDER = 0x6234D399;
    private static final int ACTIVE_BORDER_HOVER = 0x9034D399;
    private static final int ACTIVE_TOP_WASH = 0xFF0E1614;
    private static final int ACTIVE_TOP_WASH_HOVER = 0xFF131E1B;
    private static final int ACTIVE_FOOTER = 0xFF121C19;
    private static final int ACTIVE_FOOTER_HOVER = 0xFF182521;
    private static final int ACTIVE_ACCENT = Theme.EMERALD;
    private static final int ACTIVE_BADGE_BG = 0x2628B37C;

    private static final int[] COLOR_SWATCHES = {
            0xFFFFFFFF, 0xFF34D399, 0xFF38BDF8, 0xFFFBBF24,
            0xFFF87171, 0xFFFF5555, 0xFFA78BFA, 0xFFFB923C
    };

    // Cached static Components (zero per-frame allocs).
    private static final Component SEARCH_TITLE = Component.literal("Search modules");
    private static final Component BRAND_MICRO = Theme.brand("JAYVER");
    private static final Component VERSION_CHIP = Theme.uiSmall(
            "v" + JayverClientState.CLIENT_VERSION + " \u00b7 " + JayverClientState.MC_VERSION);

    private static final Component LBL_MODS_RAIL = Theme.ui("Mods");
    private static final Component LBL_KEYBINDS_RAIL = Theme.ui("Keybinds");
    private static final Component LBL_EDIT_HUD_RAIL = Theme.ui("HUD Editor");
    private static final Component LBL_SETTINGS_RAIL = Theme.ui("Settings");

    private static final Component TITLE_MODS = Theme.ui("Mods");
    private static final Component TITLE_KEYBINDS = Theme.ui("Keybinds");
    private static final Component TITLE_SETTINGS = Theme.ui("Settings");
    private static final Component LBL_BACK_MODS = Theme.ui("Back to Mods");
    private static final Component LBL_BACK_HUD = Theme.ui("Back to HUD");
    private static final Component LBL_HUD_EDITOR = Theme.ui("Open HUD Editor");
    private static final Component LBL_RESET_WIDGET = Theme.ui("Reset Position & Scale");
    private static final Component LBL_RESET_ALL = Theme.ui("Reset All Defaults");
    private static final Component LBL_CONFIRM_RESET = Theme.ui("Click Again to Confirm Reset");
    private static final Component LBL_EMPTY = Theme.ui("No modules match your search.");
    private static final Component LBL_NO_SETTINGS = Theme.uiSmall("No configurable options for this module.");
    private static final Component LBL_GLOBAL = Theme.uiSmall("GLOBAL");
    private static final Component LBL_MODULES_HDR = Theme.uiSmall("MODULES");
    private static final Component LBL_KEYBIND_HINT =
            Theme.uiSmall("Click a bind to rebind  \u00b7  ESC cancels  \u00b7  Backspace/Del unbinds");
    private static final Component LBL_CONFLICT = Theme.uiSmall("Conflict");
    private static final Component LBL_BG_LABEL = Theme.ui("Menu & Loading Background");

    private static final Component LBL_SEC_DISPLAY = Theme.uiSmall("DISPLAY & APPEARANCE");
    private static final Component LBL_SEC_HUD = Theme.uiSmall("HUD & TELEMETRY");
    private static final Component LBL_SEC_PERF = Theme.uiSmall("PERFORMANCE");
    private static final Component LBL_SEC_PVP_ITEMS = Theme.uiSmall("PVP ITEM COUNTERS");

    private static final Component IC_GRID = JayverFx.iconComponent(JayverFx.ICON_GRID);
    private static final Component IC_LAYOUT = JayverFx.iconComponent(JayverFx.ICON_LAYOUT);
    private static final Component IC_SETTINGS = JayverFx.iconComponent(JayverFx.ICON_SETTINGS);
    private static final Component IC_SEARCH = JayverFx.iconComponent(JayverFx.ICON_SEARCH);
    private static final Component IC_CLOSE = JayverFx.iconComponent(JayverFx.ICON_CLOSE);
    private static final Component IC_BACK = JayverFx.iconComponent(JayverFx.ICON_BACK);
    private static final Component IC_GAMEPAD = JayverFx.iconComponent(JayverFx.ICON_GAMEPAD);
    private static final Component IC_SPRINT = JayverFx.iconComponent(JayverFx.ICON_SPRINT);
    private static final Component IC_SPARKLES = JayverFx.iconComponent(JayverFx.ICON_SPARKLES);
    private static final Component IC_CHART = JayverFx.iconComponent(JayverFx.ICON_CHART);
    private static final Component IC_TUNE = JayverFx.iconComponent(JayverFx.ICON_TUNE);
    private static final Component IC_REFRESH = JayverFx.iconComponent(JayverFx.ICON_REFRESH);
    private static final Component IC_SPEED = JayverFx.iconComponent(JayverFx.ICON_SPEED);

    // Fallback large (20px) module/HUD icons (only used if a custom PNG is absent).
    private static final Component LG_SPEED = JayverFx.iconLgComponent(JayverFx.ICON_SPEED);
    private static final Component LG_ORBIT = JayverFx.iconLgComponent(JayverFx.ICON_ORBIT);
    private static final Component LG_REPLAY = JayverFx.iconLgComponent(JayverFx.ICON_REPLAY);
    private static final Component LG_SPARKLES = JayverFx.iconLgComponent(JayverFx.ICON_SPARKLES);
    private static final Component LG_SPRINT = JayverFx.iconLgComponent(JayverFx.ICON_SPRINT);
    private static final Component LG_SEARCH = JayverFx.iconLgComponent(JayverFx.ICON_SEARCH);
    private static final Component LG_CHAT = JayverFx.iconLgComponent(JayverFx.ICON_CHAT);
    private static final Component LG_SHIELD = JayverFx.iconLgComponent(JayverFx.ICON_SHIELD);
    private static final Component LG_EYE = JayverFx.iconLgComponent(JayverFx.ICON_VISIBILITY);
    private static final Component LG_GAMEPAD = JayverFx.iconLgComponent(JayverFx.ICON_GAMEPAD);
    private static final Component LG_CHART = JayverFx.iconLgComponent(JayverFx.ICON_CHART);
    private static final Component LG_MONITOR = JayverFx.iconLgComponent(JayverFx.ICON_MONITOR);
    private static final Component LG_LAYERS = JayverFx.iconLgComponent(JayverFx.ICON_LAYERS);

    private static final Component[] CAT_LABELS = {
            Theme.uiSmall("All"),
            Theme.uiSmall("Performance"),
            Theme.uiSmall("Combat"),
            Theme.uiSmall("Movement"),
            Theme.uiSmall("Visual"),
            Theme.uiSmall("HUD"),
            Theme.uiSmall("QoL")
    };
    private static final Component[] CAT_ICONS = {
            IC_GRID, IC_SPEED, IC_GAMEPAD, IC_SPRINT, IC_SPARKLES, IC_CHART, IC_TUNE
    };
    private static final ModuleCategory[] CAT_VALUES = {
            null, ModuleCategory.PERFORMANCE, ModuleCategory.COMBAT, ModuleCategory.MOVEMENT,
            ModuleCategory.VISUAL, ModuleCategory.HUD, ModuleCategory.QOL
    };

    private static final String[][] GLOBAL_BINDS = {
            {KeybindManager.GLOBAL_MENU, "Open Jayver Client Menu"},
            {KeybindManager.GLOBAL_HUD_EDITOR, "Open HUD Editor"},
            {KeybindManager.GLOBAL_ZOOM, "Smooth Zoom"},
            {KeybindManager.GLOBAL_FREELOOK, "Freelook"},
            {KeybindManager.GLOBAL_SNAPLOOK, "Snaplook (Rear View)"},
            {KeybindManager.GLOBAL_MACRO_1, "Chat Macro 1"},
            {KeybindManager.GLOBAL_MACRO_2, "Chat Macro 2"},
            {KeybindManager.GLOBAL_MACRO_3, "Chat Macro 3"},
            {KeybindManager.GLOBAL_MACRO_4, "Chat Macro 4"},
            {KeybindManager.GLOBAL_WAYPOINT_ADD, "Quick Add Waypoint"}
    };

    private static final String[] SETTINGS_LABELS = {
            // Display & Appearance (0..2)
            "Custom Title Screen", "Title Background Blur", "Obsidian Splash Screen",
            // HUD & Telemetry (3..9)
            "HUD Glass Pills", "Show 1% Low FPS", "Show Biome in Coords",
            "24-hour Clock", "Keybind Toggle Feedback", "Keystrokes Embedded CPS",
            "Armor Numeric Durability",
            // Performance (10..13)
            "Dynamic FPS Limiter", "Disable Terrain Fog",
            "Reduce Rain Particles", "Disable Entity Shadows",
            // PvP Item Counters (14..18)
            "PvP Items: Totems", "PvP Items: Golden Apples", "PvP Items: Ender Pearls",
            "PvP Items: Arrows", "PvP Items: End Crystals"
    };

    private final Screen parent;
    private Section section;
    private ModuleCategory filterCategory; // null = All
    private ClientModule activeModule;
    private HudWidget activeHudWidget;
    private EditBox searchBox;
    private String searchQuery = "";
    private String cachedShownQuery = "";
    private int cachedShownQueryMaxW = -1;
    private int cachedShownQueryW;
    private String capturingBindId;
    private boolean resetConfirmArmed;
    private long resetArmUntilMs;

    // Pooled mutable hit slots (zero per-frame Hit allocations).
    private final List<HitSlot> hitPool = new ArrayList<>(80);
    private int hitCount;

    // Reusable buffers & caches.
    private final List<ClientModule> filteredBuf = new ArrayList<>(24);
    private final List<ClientModule> sortedBuf = new ArrayList<>(24);
    private final Map<String, Component> uiCache = new HashMap<>(64);
    private final Map<String, Component> smallCache = new HashMap<>(64);
    private final Map<Component, Integer> widthCache = new IdentityHashMap<>(128);
    private final Map<String, Float> hoverMap = new HashMap<>(32);
    private final Map<String, Float> tileHoverMap = new HashMap<>(32);
    private final Map<String, Float> hudHoverMap = new HashMap<>(16);
    private final Map<String, Float> switchAnimMap = new HashMap<>(32);
    private final Map<String, Float> hudSwitchAnimMap = new HashMap<>(24);
    private final Map<String, Map<String, Float>> settingSwitchAnim = new HashMap<>(24);
    private final Map<String, Map<String, Float>> settingHoverAnim = new HashMap<>(24);
    private final float[] clientSwitchAnim = new float[SETTINGS_LABELS.length];
    private final float[] clientRowHover = new float[SETTINGS_LABELS.length];
    private boolean clientAnimInit;
    private final float[] catHover = new float[7];
    private final float[] railHover = new float[4];

    // Live 4 Hz zero-allocation FPS Boost diagnostics pill.
    private long lastPerfLabelMs;
    private int lastCulledE = -1, lastCulledBe = -1, lastCulledP = -1;
    private boolean lastPerfStab;
    private String lastPerfPreset = "";
    private Component perfBadgeComp = Theme.uiSmall("Competitive");
    private int perfBadgeW;

    // Smooth motion state.
    private float openFade;
    private float subViewFade = 1.0f;
    private float railIndicatorY;
    private boolean railIndicatorInit;
    private float dockIndicatorX;
    private float dockIndicatorW;
    private boolean dockIndicatorInit;

    // Kinetic smooth scrolling.
    private double scrollY;
    private double targetScrollY;
    private double maxScroll;

    // Single reusable mutable slider drag state (zero per-frame allocs).
    private boolean sliderDragging;
    private ClientModule sliderModule;
    private String sliderKey;
    private int sliderTrackX, sliderTrackW;
    private double sliderMin, sliderMax;
    private boolean draggingHudScale;
    private int hudScaleTrackX, hudScaleTrackW;

    private int cachedModuleCount = -1;
    private Component modCountBadge = Theme.uiSmall("0");
    private int modCountBadgeW;
    private Component searchHintComp = Theme.ui("Search mods\u2026").copy()
            .withStyle(Theme.UI_STYLE.withColor(Theme.TEXT_MUTED));

    // Cached widths (initialized lazily once).
    private boolean iconWidthsReady;
    private int wiGrid, wiLayout, wiSettings, wiSearch, wiClose, wiBack, wiRefresh;
    private int wBackMods, wBackHud, wEmpty, wConflict, wResetAll, wConfirmReset, wBgLabel;
    private int wHudEditor, wResetWidget, wNoSettings;
    private final int[] catLabelW = new int[7];
    private final int[] catIconW = new int[7];

    // Layout geometry.
    private int winX, winY, winW, winH;
    private int mainX, mainY, mainW, mainH;
    private int headerX, headerY, headerW;
    private int headerCloseW, headerControlGap;
    private int searchBoxX, searchBoxY, searchBoxW;
    private int viewX, viewY, viewW, viewH;
    private int dockX, dockY, dockW;
    private int tileH = TILE_H_MAX;
    private int tileFooterH = TILE_FOOTER_H_DEFAULT;
    private int tileGap = TILE_GAP_DEFAULT;
    private long lastFrameNs;

    public JayverOverlayScreen() {
        this(Section.MODS, null);
    }

    public JayverOverlayScreen(Section initialSection, Screen parent) {
        super(Component.literal("Jayver Client"));
        this.section = initialSection == null ? Section.MODS : initialSection;
        this.parent = parent;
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

    private boolean isSearchVisible() {
        return section == Section.MODS && activeModule == null && activeHudWidget == null && headerW >= 120;
    }

    private boolean isSearchFocused() {
        return searchBox != null && searchBox.isFocused();
    }

    private void setSearchFocused(boolean focused) {
        if (searchBox == null) {
            return;
        }
        boolean want = focused && isSearchVisible();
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
        openFade = 0.0f;
        subViewFade = 1.0f;
        railIndicatorInit = false;
        dockIndicatorInit = false;
        clientAnimInit = false;

        int dw = JayverDisplaySpace.widthNormalized();
        int dh = JayverDisplaySpace.heightNormalized();
        winW = Math.min(726, Math.max(540, Math.round(dw * 0.76f)));
        winW = Math.min(winW, dw - 24);
        winH = Math.min(436, Math.max(320, Math.round(dh * 0.80f)));
        winH = Math.min(winH, dh - 24);
        winX = (dw - winW) / 2;
        winY = (dh - winH) / 2;

        mainX = winX + RAIL_W + 14;
        mainY = winY + 12;
        mainW = winW - RAIL_W - 28;
        mainH = winH - 24;

        headerX = mainX;
        headerY = mainY;
        headerCloseW = HEADER_H;
        headerControlGap = 6;
        headerW = Math.max(120, mainW - headerCloseW - headerControlGap);

        viewX = mainX;
        viewY = mainY + HEADER_H + 10;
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
            modCountBadge = Theme.uiSmall(Integer.toString(modCount));
            modCountBadgeW = Theme.textRenderer().width(modCountBadge);
            searchHintComp = Component.literal("Search " + modCount + " mods\u2026")
                    .withStyle(Theme.UI_STYLE.withColor(Theme.TEXT_MUTED));
        }

        // Preserve query & focus across resize.
        String prevQuery = searchBox != null ? searchBox.getValue() : searchQuery;
        boolean wasFocused = searchBox != null && searchBox.isFocused() && isSearchVisible();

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
            cachedShownQueryMaxW = -1;
            targetScrollY = 0;
            scrollY = 0;
        });
        searchBox.setVisible(isSearchVisible());
        addWidget(searchBox);
        if (wasFocused) {
            setSearchFocused(true);
        }
        lastFrameNs = System.nanoTime();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        if (minecraft != null && minecraft.level != null) {
            extractBlurredBackground(context);
        } else if (parent != null) {
            context.fill(0, 0, width, height, 0x8805070B);
            extractBlurredBackground(context);
        }
        int scrimA = Math.round(Ease.easeOutCubic(Math.max(0.15f, openFade)) * 136.0f);
        context.fill(0, 0, width, height, (scrimA << 24) | 0x05070B);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        ensureIconWidths();
        hitCount = 0;
        long nowNs = System.nanoTime();
        double dt = lastFrameNs == 0L ? (1.0 / 60.0) : Math.max(0.0, Math.min(0.25, (nowNs - lastFrameNs) / 1.0e9));
        lastFrameNs = nowNs;

        openFade = approach(openFade, 1.0f, dt, OPEN_TAU_SEC);
        subViewFade = approach(subViewFade, 1.0f, dt, SUBVIEW_TAU_SEC);

        // Kinetic damped smooth scrolling.
        targetScrollY = Math.max(0.0, Math.min(targetScrollY, maxScroll));
        if (Math.abs(targetScrollY - scrollY) < 0.15) {
            scrollY = targetScrollY;
        } else {
            float factor = (float) (1.0 - Math.exp(-dt / SCROLL_TAU_SEC));
            scrollY += (targetScrollY - scrollY) * factor;
        }

        if (resetConfirmArmed && System.currentTimeMillis() > resetArmUntilMs) {
            resetConfirmArmed = false;
        }

        int mx = JayverDisplaySpace.mouseXNormalized(mouseX);
        int my = JayverDisplaySpace.mouseYNormalized(mouseY);
        float fade = Ease.easeOutCubic(openFade);
        float modalScale = 0.97f + 0.03f * fade;

        JayverDisplaySpace.beginNormalized(ctx);
        try {
            var m = ctx.pose();
            m.pushMatrix();
            float cx = winX + winW * 0.5f;
            float cy = winY + winH * 0.5f;
            m.translate(cx, cy);
            m.scale(modalScale, modalScale);
            m.translate(-cx, -cy);

            JayverFx.shadow(ctx, winX, winY, winW, winH, 10.0f, 16.0f, scaleAlpha(0xA8000000, fade));
            JayverFx.hudGlassCustom(ctx, winX, winY, winW, winH, 10.0f,
                    scaleAlpha(0xF40B0D11, fade), scaleAlpha(0x28FFFFFF, fade), scaleAlpha(0x12FFFFFF, fade));
            JayverFx.topSpecular(ctx, winX, winY, winW, 10.0f, scaleAlpha(0x24FFFFFF, fade));

            drawRail(ctx, mx, my, dt);
            drawHeaderBar(ctx, mx, my, dt);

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

            m.popMatrix();
        } finally {
            JayverDisplaySpace.endNormalized(ctx);
        }
    }

    // ------------------------------------------------------------------
    // Redesigned Horizontal Icon + Label Navigation Rail
    // ------------------------------------------------------------------

    private void drawRail(GuiGraphicsExtractor ctx, int mouseX, int mouseY, double dt) {
        // Subtle recessed sidebar backing + crisp vertical hairline divider.
        JayverFx.roundedFill(ctx, winX + 1, winY + 1, RAIL_W - 1, winH - 2, 9.0f, 0xFF0E1016);
        ctx.fill(winX + RAIL_W - 8, winY + 1, winX + RAIL_W, winY + winH - 1, 0xFF0E1016);
        ctx.fill(winX + RAIL_W, winY + 8, winX + RAIL_W + 1, winY + winH - 8, Theme.DIVIDER);

        // Brand lockup header.
        int brandY = winY + 14;
        int logoSz = 18;
        Theme.logo(ctx, winX + 12, brandY, logoSz);
        Theme.brand(ctx, BRAND_MICRO, winX + 36, Math.round(JayverFx.uiCenterY(brandY, logoSz)) + 1, Theme.TEXT_PRIMARY);
        ctx.fill(winX + 10, winY + 42, winX + RAIL_W - 10, winY + 43, Theme.DIVIDER);

        int rowX = winX + 8;
        int rowW = RAIL_W - 16;
        int yMods = winY + 52;
        int yKeys = yMods + RAIL_ROW_H + RAIL_ROW_GAP;
        int divY = yKeys + RAIL_ROW_H + 8;
        int yHud = divY + 8;
        int ySet = yHud + RAIL_ROW_H + RAIL_ROW_GAP;

        // Smooth sliding active pill indicator.
        float targetY = switch (section) {
            case MODS -> yMods;
            case KEYBINDS -> yKeys;
            case SETTINGS -> ySet;
        };
        if (!railIndicatorInit) {
            railIndicatorInit = true;
            railIndicatorY = targetY;
        } else {
            railIndicatorY = approach(railIndicatorY, targetY, dt, SLIDE_TAU_SEC);
        }
        JayverFx.hudGlassCustom(ctx, rowX, railIndicatorY, rowW, RAIL_ROW_H, 6.0f,
                0xFF1F2430, 0x2EFFFFFF, 0x10FFFFFF);

        drawRailRow(ctx, 0, rowX, yMods, rowW, RAIL_ROW_H, IC_GRID, false, LBL_MODS_RAIL,
                section == Section.MODS, true, mouseX, mouseY, dt, c -> switchSection(Section.MODS));
        drawRailRow(ctx, 1, rowX, yKeys, rowW, RAIL_ROW_H, null, true, LBL_KEYBINDS_RAIL,
                section == Section.KEYBINDS, false, mouseX, mouseY, dt, c -> switchSection(Section.KEYBINDS));

        ctx.fill(winX + 10, divY, winX + RAIL_W - 10, divY + 1, Theme.DIVIDER);

        drawRailRow(ctx, 2, rowX, yHud, rowW, RAIL_ROW_H, IC_LAYOUT, false, LBL_EDIT_HUD_RAIL,
                false, false, mouseX, mouseY, dt, c -> {
                    setSearchFocused(false);
                    minecraft.gui.setScreen(new JayverHudEditorScreen(this));
                });
        drawRailRow(ctx, 3, rowX, ySet, rowW, RAIL_ROW_H, IC_SETTINGS, false, LBL_SETTINGS_RAIL,
                section == Section.SETTINGS, false, mouseX, mouseY, dt, c -> switchSection(Section.SETTINGS));

        // Pinned subtle bottom version footer so rail feels balanced top-to-bottom.
        int chipH = 18;
        int chipY = winY + winH - 12 - chipH;
        JayverFx.roundedFill(ctx, rowX, chipY, rowW, chipH, 5.0f, 0xFF12151C);
        JayverFx.roundedGradientBorder(ctx, rowX, chipY, rowW, chipH, 5.0f, 1, 0x1AFFFFFF, 0x0AFFFFFF);
        int vw = cachedWidth(VERSION_CHIP);
        Theme.uiSmall(ctx, VERSION_CHIP, rowX + (rowW - vw) / 2,
                Math.round(JayverFx.uiSmallCenterY(chipY, chipH)), Theme.TEXT_MUTED);
    }

    private void drawRailRow(GuiGraphicsExtractor ctx, int idx, int x, int y, int w, int h,
                             Component icon, boolean useKeyboardPng, Component label,
                             boolean active, boolean showCountBadge,
                             int mouseX, int mouseY, double dt, Consumer<MouseButtonEvent> action) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        railHover[idx] = approach(railHover[idx], (hover && !active) ? 1.0f : 0.0f, dt, HOVER_TAU_SEC);
        if (!active && railHover[idx] > 0.01f) {
            JayverFx.roundedFill(ctx, x, y, w, h, 6.0f, scaleAlpha(0xFF171B24, railHover[idx]));
        }

        int icColor = active ? 0xFFFFFFFF : Ease.lerpColor(0xFF8C94A4, Theme.TEXT_PRIMARY, railHover[idx]);
        int txColor = active ? Theme.TEXT_PRIMARY : Ease.lerpColor(0xFF9EA6B5, Theme.TEXT_PRIMARY, railHover[idx]);
        int iconBoxX = x + 7;
        int iconBoxW = 14;
        if (useKeyboardPng) {
            JayverFx.drawKeyboardIcon(ctx, iconBoxX, y, iconBoxW, h, 13, icColor);
        } else {
            JayverFx.iconCentered(ctx, icon, cachedWidth(icon), iconBoxX, y, iconBoxW, h, icColor);
        }
        Theme.ui(ctx, label, x + 26, Math.round(JayverFx.uiCenterY(y, h)), txColor);

        if (showCountBadge && cachedModuleCount > 0) {
            int bw = modCountBadgeW + 8;
            int bh = 13;
            int bx = x + w - bw - 4;
            int by = y + (h - bh) / 2;
            JayverFx.roundedFill(ctx, bx, by, bw, bh, 4.0f, active ? 0x26FFFFFF : 0x16FFFFFF);
            Theme.uiSmall(ctx, modCountBadge, bx + 4, Math.round(JayverFx.uiSmallCenterY(by, bh)),
                    active ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);
        }

        addHit(x, y, w, h, false, action);
    }

    private void switchSection(Section target) {
        if (section != target || activeModule != null || activeHudWidget != null) {
            section = target;
            activeModule = null;
            activeHudWidget = null;
            draggingHudScale = false;
            sliderDragging = false;
            scrollY = 0;
            targetScrollY = 0;
            subViewFade = 0.0f;
            capturingBindId = null;
            setSearchFocused(false);
            if (searchBox != null) {
                searchBox.setVisible(target == Section.MODS);
            }
        }
    }

    // ------------------------------------------------------------------
    // Top Header Bar (unified recessed title + search + Close only)
    // ------------------------------------------------------------------

    private void drawHeaderBar(GuiGraphicsExtractor ctx, int mouseX, int mouseY, double dt) {
        boolean focused = isSearchFocused();
        JayverFx.hudGlassCustom(ctx, headerX, headerY, headerW, HEADER_H, 6.0f,
                Theme.SURFACE_RECESSED,
                focused ? 0x6234D399 : 0x22FFFFFF,
                focused ? 0x2E34D399 : 0x10FFFFFF);

        Component titleComp = section == Section.MODS
                ? TITLE_MODS
                : (section == Section.KEYBINDS ? TITLE_KEYBINDS : TITLE_SETTINGS);
        int titleW = cachedWidth(titleComp);
        Theme.ui(ctx, titleComp, headerX + 10, Math.round(JayverFx.uiCenterY(headerY, HEADER_H)), Theme.TEXT_PRIMARY);

        if (isSearchVisible()) {
            int sepX = headerX + 10 + titleW + 8;
            ctx.fill(sepX, headerY + 7, sepX + 1, headerY + HEADER_H - 7, Theme.DIVIDER);
            int iconX = sepX + 7;
            JayverFx.icon(ctx, IC_SEARCH, iconX, Math.round(JayverFx.iconCenterY(headerY, HEADER_H)),
                    focused ? Theme.TEXT_SECONDARY : Theme.TEXT_MUTED);

            searchBoxX = iconX + wiSearch + 6;
            searchBoxY = Math.round(JayverFx.uiCenterY(headerY, HEADER_H));
            searchBoxW = Math.max(24, (headerX + headerW) - searchBoxX - (searchQuery.isEmpty() ? 10 : 24));
            if (searchBox != null) {
                searchBox.setVisible(true);
                searchBox.setX(-1000);
                searchBox.setY(-1000);
                searchBox.setWidth(searchBoxW);
            }
            if (searchQuery.isEmpty()) {
                Theme.ui(ctx, searchHintComp, searchBoxX, searchBoxY, Theme.TEXT_MUTED);
            } else {
                int maxW = Math.max(20, searchBoxW - 6);
                if (maxW != cachedShownQueryMaxW) {
                    cachedShownQueryMaxW = maxW;
                    cachedShownQuery = trimUi(searchQuery, maxW);
                    cachedShownQueryW = Theme.uiWidth(cachedShownQuery);
                }
                Theme.ui(ctx, cachedUi(cachedShownQuery), searchBoxX, searchBoxY, Theme.TEXT_PRIMARY);
            }
            if (focused && ((System.currentTimeMillis() / 520L) & 1L) == 0L) {
                int caretX = searchBoxX + (searchQuery.isEmpty() ? 0 : cachedShownQueryW) + 1;
                ctx.fill(caretX, headerY + 9, caretX + 1, headerY + HEADER_H - 9, Theme.EMERALD);
            }
            if (!searchQuery.isEmpty()) {
                int bx = headerX + headerW - 22;
                int by = headerY + (HEADER_H - 18) / 2;
                boolean ch = inside(mouseX, mouseY, bx, by, 18, 18);
                float ct = stepHover("hdr:clear", ch, dt);
                if (ct > 0.01f) {
                    JayverFx.roundedFill(ctx, bx, by, 18, 18, 4.5f, scaleAlpha(0x22FFFFFF, ct));
                }
                JayverFx.iconCentered(ctx, IC_CLOSE, wiClose, bx, by, 18, 18,
                        Ease.lerpColor(Theme.TEXT_MUTED, Theme.TEXT_PRIMARY, ct));
            }
        } else if (activeModule != null) {
            int sepX = headerX + 10 + titleW + 8;
            ctx.fill(sepX, headerY + 7, sepX + 1, headerY + HEADER_H - 7, Theme.DIVIDER);
            Theme.ui(ctx, cachedUi(activeModule.name()), sepX + 8,
                    Math.round(JayverFx.uiCenterY(headerY, HEADER_H)), Theme.TEXT_SECONDARY);
        } else if (activeHudWidget != null) {
            int sepX = headerX + 10 + titleW + 8;
            ctx.fill(sepX, headerY + 7, sepX + 1, headerY + HEADER_H - 7, Theme.DIVIDER);
            Theme.ui(ctx, cachedUi(activeHudWidget.label()), sepX + 8,
                    Math.round(JayverFx.uiCenterY(headerY, HEADER_H)), Theme.TEXT_SECONDARY);
        }

        // Clean standalone Close button (dangerous Reset moved safely inside Settings tab).
        int closeX = headerX + headerW + headerControlGap;
        boolean cHover = inside(mouseX, mouseY, closeX, headerY, headerCloseW, HEADER_H);
        float ct = stepHover("hdr:close", cHover, dt);
        JayverFx.hudGlassCustom(ctx, closeX, headerY, headerCloseW, HEADER_H, 6.0f,
                Ease.lerpColor(Theme.SURFACE_BG, Theme.SURFACE_HOVER, ct),
                Ease.lerpColor(0x22FFFFFF, 0x44FFFFFF, ct),
                Ease.lerpColor(0x10FFFFFF, 0x1EFFFFFF, ct));
        JayverFx.iconCentered(ctx, IC_CLOSE, wiClose, closeX, headerY, headerCloseW, HEADER_H,
                Ease.lerpColor(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, ct));
        addHit(closeX, headerY, headerCloseW, HEADER_H, false, c -> onClose());
    }

    // ------------------------------------------------------------------
    // Mods 4-Column Icon Tile Grid
    // ------------------------------------------------------------------

    private void drawModsGridView(GuiGraphicsExtractor ctx, int mouseX, int mouseY, double dt) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        int gridBottomPad = DOCK_H + 10;
        int clipH = Math.max(40, viewH - gridBottomPad);
        int clipBottom = viewY + clipH;

        JayverDisplaySpace.clip(ctx, viewX - 2, viewY - 2, viewW + 4, clipH + 4);

        int cols = viewW >= 470 ? 4 : (viewW >= 320 ? 3 : (viewW >= 200 ? 2 : 1));
        int tileW = (viewW - (cols - 1) * tileGap) / cols;
        int contentH;

        int perfBannerH = 0;
        if (filterCategory == ModuleCategory.PERFORMANCE && searchQuery.isEmpty()) {
            perfBannerH = 22;
            drawPerfDiagnosticsPill(ctx, state, viewX, viewY - (int) Math.round(scrollY), viewW, 18);
        }

        if (filterCategory == ModuleCategory.HUD) {
            int idx = 0;
            int y = viewY - (int) Math.round(scrollY);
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
            contentH = rows * tileH + Math.max(0, rows - 1) * tileGap + 10;
        } else {
            fillFilteredModules(state);
            int total = filteredBuf.size();
            int rows = (total + cols - 1) / cols;
            int y = viewY + perfBannerH - (int) Math.round(scrollY);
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
                Theme.ui(ctx, LBL_EMPTY, viewX + (viewW - wEmpty) / 2, viewY + 28, Theme.TEXT_MUTED);
            }
            contentH = perfBannerH + rows * tileH + Math.max(0, rows - 1) * tileGap + 10;
        }

        maxScroll = Math.max(0, contentH - clipH);
        targetScrollY = Math.max(0, Math.min(targetScrollY, maxScroll));

        // Subtle top & bottom gradient scroll fade masks so scrolled cards melt smoothly.
        if (scrollY > 2.0) {
            JayverFx.scrollFadeTop(ctx, viewX - 2, viewY - 2, viewW + 4, 14, WINDOW_BG_RGB,
                    (float) Math.min(0.85, scrollY / 24.0));
        }
        if (maxScroll - scrollY > 2.0) {
            JayverFx.scrollFadeBottom(ctx, viewX - 2, clipBottom - 14, viewW + 4, 16, WINDOW_BG_RGB,
                    (float) Math.min(0.85, (maxScroll - scrollY) / 24.0));
        }

        JayverDisplaySpace.unclip(ctx);
        drawThinScrollbar(ctx, viewX + viewW + 4, viewY, clipH);
    }

    private void drawModuleTile(GuiGraphicsExtractor ctx, JayverClientState state, ClientModule mod,
                                int x, int y, int w, int h, int mouseX, int mouseY, double dt) {
        boolean locked = state.fairPlay().isLocked(mod.id());
        boolean enabled = mod.isEnabled() && !locked;
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        float ht = stepHover(tileHoverMap, mod.id(), hover, dt);
        float st = stepTarget(switchAnimMap, mod.id(), enabled ? 1.0f : 0.0f, dt, SWITCH_TAU_SEC);

        int idleTop = Ease.lerpColor(0xFF10131A, 0xFF161B25, ht);
        int onTop = Ease.lerpColor(ACTIVE_TOP_WASH, ACTIVE_TOP_WASH_HOVER, ht);
        int topFill = Ease.lerpColor(idleTop, onTop, st);

        int idleFoot = Ease.lerpColor(0xFF151820, 0xFF1C212C, ht);
        int onFoot = Ease.lerpColor(ACTIVE_FOOTER, ACTIVE_FOOTER_HOVER, ht);
        int footerFill = Ease.lerpColor(idleFoot, onFoot, st);

        int border = locked
                ? 0x70FBBF24
                : Ease.lerpColor(
                    Ease.lerpColor(0x18FFFFFF, 0x34FFFFFF, ht),
                    Ease.lerpColor(ACTIVE_BORDER, ACTIVE_BORDER_HOVER, ht),
                    st);
        int specular = locked
                ? 0x26FBBF24
                : Ease.lerpColor(
                    hover ? 0x20FFFFFF : 0x10FFFFFF,
                    hover ? 0x4234D399 : 0x2834D399,
                    st);

        JayverFx.twoToneCard(ctx, x, y, w, h, tileFooterH, 7.0f,
                topFill, footerFill, border, specular);

        // Top chrome row shares ONE exact vertical center (rowCY = y + 12).
        int swW = 24;
        int swH = 12;
        int swX = x + 7;
        int swY = y + 6;
        int swHitX = x + 3;
        int swHitY = y + 2;
        int swHitW = 32;
        int swHitH = 20;
        boolean swHover = inside(mouseX, mouseY, swHitX, swHitY, swHitW, swHitH);
        float swHt = stepHover("sw:" + mod.id(), swHover, dt);
        JayverFx.toggleSwitch(ctx, swX, swY, swW, swH, st, swHt, locked);

        int gx = x + w - 21;
        int gy = y + 4;
        boolean gHover = inside(mouseX, mouseY, gx, gy, 16, 16);
        float gHt = stepHover("gr:" + mod.id(), gHover, dt);
        if (gHt > 0.01f) {
            JayverFx.roundedFill(ctx, gx, gy, 16, 16, 4.5f, scaleAlpha(0x26FFFFFF, gHt));
        }
        JayverFx.iconCentered(ctx, IC_SETTINGS, wiSettings, gx, gy, 16, 16,
                Ease.lerpColor(0xFF7D8696, Theme.TEXT_PRIMARY, gHt));

        // Upper showcase zone: pixel-snapped bespoke monochrome duotone PNG icon.
        int zoneY = y + 18;
        int zoneH = Math.max(24, h - tileFooterH - 18);
        int iconSize = Math.max(28, Math.min(32, zoneH - 6));
        int iconColor = locked
                ? scaleAlpha(Theme.WARN, 0.85f)
                : scaleAlpha(0xFFFFFFFF, Ease.lerp(0.45f + ht * 0.28f, 1.0f, st));
        if (!JayverFx.drawCustomIcon(ctx, mod.id(), x, zoneY, w, zoneH, iconSize, iconColor)) {
            Component lgIcon = moduleIcon(mod.id());
            JayverFx.iconLgCentered(ctx, lgIcon, cachedWidth(lgIcon), x, zoneY, w, zoneH, iconColor);
        }

        // Optically dead-center footer title.
        int footerY = y + h - tileFooterH;
        Component nameComp = cachedSmall(trimSmall(mod.name(), Math.max(24, w - 14)));
        int nameW = cachedWidth(nameComp);
        int nameColor = locked
                ? Theme.WARN
                : Ease.lerpColor(Ease.lerpColor(0xFFA9B1C0, Theme.TEXT_PRIMARY, ht), 0xFFFFFFFF, st);
        Theme.uiSmall(ctx, nameComp, x + (w - nameW) / 2,
                Math.round(JayverFx.uiSmallCenterY(footerY, tileFooterH)), nameColor);

        // Reverse hit order: switch toggles; body & gear open settings panel.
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
        float st = stepTarget(hudSwitchAnimMap, widget.id(), enabled ? 1.0f : 0.0f, dt, SWITCH_TAU_SEC);

        int topFill = Ease.lerpColor(
                Ease.lerpColor(0xFF10131A, 0xFF161B25, ht),
                Ease.lerpColor(ACTIVE_TOP_WASH, ACTIVE_TOP_WASH_HOVER, ht), st);
        int footerFill = Ease.lerpColor(
                Ease.lerpColor(0xFF151820, 0xFF1C212C, ht),
                Ease.lerpColor(ACTIVE_FOOTER, ACTIVE_FOOTER_HOVER, ht), st);
        int border = Ease.lerpColor(
                Ease.lerpColor(0x18FFFFFF, 0x34FFFFFF, ht),
                Ease.lerpColor(ACTIVE_BORDER, ACTIVE_BORDER_HOVER, ht), st);
        int specular = Ease.lerpColor(
                hover ? 0x20FFFFFF : 0x10FFFFFF,
                hover ? 0x4234D399 : 0x2834D399, st);

        JayverFx.twoToneCard(ctx, x, y, w, h, tileFooterH, 7.0f,
                topFill, footerFill, border, specular);

        int swW = 24;
        int swH = 12;
        int swX = x + 7;
        int swY = y + 6;
        int swHitX = x + 3;
        int swHitY = y + 2;
        int swHitW = 32;
        int swHitH = 20;
        boolean swHover = inside(mouseX, mouseY, swHitX, swHitY, swHitW, swHitH);
        float swHt = stepHover("hsw:" + widget.id(), swHover, dt);
        JayverFx.toggleSwitch(ctx, swX, swY, swW, swH, st, swHt, false);

        int gx = x + w - 21;
        int gy = y + 4;
        boolean gHover = inside(mouseX, mouseY, gx, gy, 16, 16);
        float gHt = stepHover("hgr:" + widget.id(), gHover, dt);
        if (gHt > 0.01f) {
            JayverFx.roundedFill(ctx, gx, gy, 16, 16, 4.5f, scaleAlpha(0x26FFFFFF, gHt));
        }
        JayverFx.iconCentered(ctx, IC_SETTINGS, wiSettings, gx, gy, 16, 16,
                Ease.lerpColor(0xFF7D8696, Theme.TEXT_PRIMARY, gHt));

        int zoneY = y + 18;
        int zoneH = Math.max(24, h - tileFooterH - 18);
        int iconSize = Math.max(28, Math.min(32, zoneH - 6));
        int iconColor = scaleAlpha(0xFFFFFFFF, Ease.lerp(0.45f + ht * 0.28f, 1.0f, st));
        if (!JayverFx.drawCustomIcon(ctx, widget.id(), x, zoneY, w, zoneH, iconSize, iconColor)) {
            Component icon = hudIcon(widget.id());
            JayverFx.iconLgCentered(ctx, icon, cachedWidth(icon), x, zoneY, w, zoneH, iconColor);
        }

        int footerY = y + h - tileFooterH;
        Component name = cachedSmall(trimSmall(widget.label(), Math.max(24, w - 14)));
        int nameW = cachedWidth(name);
        Theme.uiSmall(ctx, name, x + (w - nameW) / 2,
                Math.round(JayverFx.uiSmallCenterY(footerY, tileFooterH)),
                Ease.lerpColor(Ease.lerpColor(0xFFA9B1C0, Theme.TEXT_PRIMARY, ht), 0xFFFFFFFF, st));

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
        targetScrollY = 0;
        subViewFade = 0.0f;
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
        targetScrollY = 0;
        subViewFade = 0.0f;
        if (searchBox != null) {
            searchBox.setVisible(false);
        }
    }

    // ------------------------------------------------------------------
    // Floating Bottom Category Pill Dock (with sliding indicator)
    // ------------------------------------------------------------------

    private void drawCategoryDock(GuiGraphicsExtractor ctx, int mouseX, int mouseY, double dt) {
        int pad = 3;
        int pillGap = 2;
        boolean compact = viewW < 380;
        int totalW = pad * 2;
        for (int i = 0; i < CAT_LABELS.length; i++) {
            totalW += compact ? 14 + catIconW[i] : 7 + catIconW[i] + 4 + catLabelW[i] + 7;
            if (i + 1 < CAT_LABELS.length) totalW += pillGap;
        }
        dockW = Math.min(viewW, totalW);
        dockX = viewX + (viewW - dockW) / 2;
        dockY = winY + winH - 10 - DOCK_H;

        JayverFx.shadow(ctx, dockX, dockY, dockW, DOCK_H, 7.0f, 8.0f, 0x60000000);
        JayverFx.hudGlassCustom(ctx, dockX, dockY, dockW, DOCK_H, 7.0f,
                0xF211141B, 0x28FFFFFF, 0x10FFFFFF);
        JayverFx.topSpecular(ctx, dockX, dockY, dockW, 7.0f, 0x1CFFFFFF);

        int ph = DOCK_H - pad * 2;
        int py = dockY + pad;

        // First locate target indicator bounds.
        int scanX = dockX + pad;
        float targetX = scanX;
        float targetW = 0;
        for (int i = 0; i < CAT_LABELS.length; i++) {
            int pw = compact ? 14 + catIconW[i] : 7 + catIconW[i] + 4 + catLabelW[i] + 7;
            if (filterCategory == CAT_VALUES[i]) {
                targetX = scanX;
                targetW = pw;
            }
            scanX += pw + pillGap;
        }
        if (!dockIndicatorInit) {
            dockIndicatorInit = true;
            dockIndicatorX = targetX;
            dockIndicatorW = targetW;
        } else {
            dockIndicatorX = approach(dockIndicatorX, targetX, dt, SLIDE_TAU_SEC);
            dockIndicatorW = approach(dockIndicatorW, targetW, dt, SLIDE_TAU_SEC);
        }
        if (dockIndicatorW > 2.0f) {
            JayverFx.hudGlassCustom(ctx, dockIndicatorX, py, dockIndicatorW, ph, 4.5f,
                    0xFF232936, 0x2EFFFFFF, 0x10FFFFFF);
        }

        int px = dockX + pad;
        for (int i = 0; i < CAT_LABELS.length; i++) {
            ModuleCategory cat = CAT_VALUES[i];
            int pw = compact ? 14 + catIconW[i] : 7 + catIconW[i] + 4 + catLabelW[i] + 7;
            if (px + pw > dockX + dockW - pad) {
                break;
            }
            boolean active = filterCategory == cat;
            boolean hover = inside(mouseX, mouseY, px, py, pw, ph);
            catHover[i] = approach(catHover[i], (hover && !active) ? 1.0f : 0.0f, dt, HOVER_TAU_SEC);
            if (!active && catHover[i] > 0.02f) {
                JayverFx.roundedFill(ctx, px, py, pw, ph, 4.5f, scaleAlpha(0xFF191D26, catHover[i]));
            }

            int fg = active ? 0xFFFFFFFF : Ease.lerpColor(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, catHover[i]);
            int ix = compact ? px + (pw - catIconW[i]) / 2 : px + 7;
            JayverFx.icon(ctx, CAT_ICONS[i], ix, Math.round(JayverFx.iconCenterY(py, ph)), fg);
            if (!compact) {
                Theme.uiSmall(ctx, CAT_LABELS[i], px + 7 + catIconW[i] + 4,
                        Math.round(JayverFx.uiSmallCenterY(py, ph)), fg);
            }

            final ModuleCategory target = cat;
            addHit(px, py, pw, ph, false, c -> {
                filterCategory = target;
                scrollY = 0;
                targetScrollY = 0;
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
        float slideY = (1.0f - Ease.easeOutCubic(subViewFade)) * 6.0f;
        var m = ctx.pose();
        m.pushMatrix();
        m.translate(0.0f, slideY);

        int barH = 28;
        int backW = 10 + wiBack + 5 + wBackMods + 10;
        boolean bHover = inside(mouseX, mouseY, viewX, viewY, backW, barH);
        float bt = stepHover("opt:back", bHover, dt);
        JayverFx.hudGlassCustom(ctx, viewX, viewY, backW, barH, 6.0f,
                Ease.lerpColor(Theme.SURFACE_BG, Theme.SURFACE_HOVER, bt),
                Ease.lerpColor(Theme.BORDER_IDLE, Theme.BORDER_HOVER, bt),
                Ease.lerpColor(0x0EFFFFFF, 0x1EFFFFFF, bt));
        JayverFx.icon(ctx, IC_BACK, viewX + 9, Math.round(JayverFx.iconCenterY(viewY, barH)),
                Ease.lerpColor(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, bt));
        Theme.ui(ctx, LBL_BACK_MODS, viewX + 9 + wiBack + 5,
                Math.round(JayverFx.uiCenterY(viewY, barH)), Theme.TEXT_PRIMARY);
        addHit(viewX, viewY, backW, barH, false, c -> {
            activeModule = null;
            scrollY = 0;
            targetScrollY = 0;
            subViewFade = 0.0f;
            capturingBindId = null;
            if (searchBox != null) {
                searchBox.setVisible(section == Section.MODS);
            }
        });

        boolean locked = state.fairPlay().isLocked(mod.id());
        boolean enabled = mod.isEnabled() && !locked;
        int toggleW = 38;
        int toggleH = 18;
        int tx = viewX + viewW - toggleW;
        int ty = viewY + (barH - toggleH) / 2;
        boolean swHover = inside(mouseX, mouseY, tx - 3, viewY, toggleW + 6, barH);
        float swHt = stepHover("opt:sw", swHover, dt);
        float st = stepTarget(switchAnimMap, mod.id(), enabled ? 1.0f : 0.0f, dt, SWITCH_TAU_SEC);
        JayverFx.toggleSwitch(ctx, tx, ty, toggleW, toggleH, st, swHt, locked);
        addHit(tx - 3, viewY, toggleW + 6, barH, false, c -> {
            if (!locked) {
                mod.toggle();
                state.save();
            }
        });

        String bindId = KeybindManager.moduleBindId(mod.id());
        Keybind bind = state.keybinds().get(bindId);
        boolean capturing = bindId.equals(capturingBindId);
        Component bindComp = cachedSmall(capturing ? "Press Key\u2026" : bind.displayName());
        int bw = Math.max(58, cachedWidth(bindComp) + 18);
        int chipH = 20;
        int chipY = viewY + (barH - chipH) / 2;
        int bx = tx - 8 - bw;
        boolean kHover = inside(mouseX, mouseY, bx, chipY, bw, chipH);
        float kt = stepHover("opt:key", kHover, dt);
        JayverFx.hudGlassCustom(ctx, bx, chipY, bw, chipH, 5.5f,
                capturing ? 0x44FBBF24 : Ease.lerpColor(Theme.SURFACE_BG, Theme.SURFACE_HOVER, kt),
                capturing ? 0xAAFBBF24 : Ease.lerpColor(Theme.BORDER_IDLE, Theme.BORDER_HOVER, kt),
                capturing ? 0x55FBBF24 : 0x0EFFFFFF);
        Theme.uiSmall(ctx, bindComp, bx + (bw - cachedWidth(bindComp)) / 2,
                Math.round(JayverFx.uiSmallCenterY(chipY, chipH)),
                capturing ? Theme.WARN : Theme.TEXT_PRIMARY);
        addHit(bx, chipY, bw, chipH, false, c -> {
            setSearchFocused(false);
            capturingBindId = capturing ? null : bindId;
        });

        Component modeComp = cachedSmall(bind.mode().name());
        int mw = cachedWidth(modeComp) + 14;
        int mx = bx - 6 - mw;
        boolean mHover = inside(mouseX, mouseY, mx, chipY, mw, chipH);
        float mt = stepHover("opt:mode", mHover, dt);
        JayverFx.hudGlassCustom(ctx, mx, chipY, mw, chipH, 5.5f,
                bind.mode() == BindMode.HOLD
                        ? Ease.lerpColor(0xFF1F2733, 0xFF283242, mt)
                        : Ease.lerpColor(Theme.SURFACE_BG, Theme.SURFACE_HOVER, mt),
                Ease.lerpColor(Theme.BORDER_IDLE, Theme.BORDER_HOVER, mt), 0x0EFFFFFF);
        Theme.uiSmall(ctx, modeComp, mx + 7, Math.round(JayverFx.uiSmallCenterY(chipY, chipH)),
                bind.mode() == BindMode.HOLD ? Theme.TEXT_PRIMARY : Theme.TEXT_SECONDARY);
        addHit(mx, chipY, mw, chipH, false, c -> {
            BindMode next = bind.mode() == BindMode.TOGGLE ? BindMode.HOLD : BindMode.TOGGLE;
            state.keybinds().setMode(bindId, next);
            JayverKeybinds.syncFromManager(state.keybinds());
            state.save();
        });

        int listY = viewY + barH + 10;
        int listH = Math.max(40, viewY + viewH - listY);
        JayverDisplaySpace.clip(ctx, viewX - 2, listY - 2, viewW + 4, listH + 4);

        int y = listY - (int) Math.round(scrollY);
        int totalH = 0;

        Theme.uiSmall(ctx, cachedSmall(mod.description()), viewX + 2, y + 2, Theme.TEXT_MUTED);
        y += 18;
        totalH += 18;

        if (mod.settings().descriptors().isEmpty()) {
            Theme.uiSmall(ctx, LBL_NO_SETTINGS, viewX + 2, y + 6, Theme.TEXT_MUTED);
            totalH += 24;
        } else {
            for (ModuleSettings.Descriptor desc : mod.settings().descriptors().values()) {
                if (y + SETTING_ROW_H >= listY - 8 && y <= listY + listH + 8) {
                    drawSettingRow(ctx, state, mod, desc, viewX, y, viewW, SETTING_ROW_H, mouseX, mouseY, dt);
                }
                y += SETTING_ROW_H + 6;
                totalH += SETTING_ROW_H + 6;
            }
        }

        maxScroll = Math.max(0, totalH - listH);
        targetScrollY = Math.max(0, Math.min(targetScrollY, maxScroll));
        if (scrollY > 2.0) {
            JayverFx.scrollFadeTop(ctx, viewX - 2, listY - 2, viewW + 4, 12, WINDOW_BG_RGB,
                    (float) Math.min(0.85, scrollY / 20.0));
        }
        if (maxScroll - scrollY > 2.0) {
            JayverFx.scrollFadeBottom(ctx, viewX - 2, listY + listH - 12, viewW + 4, 14, WINDOW_BG_RGB,
                    (float) Math.min(0.85, (maxScroll - scrollY) / 20.0));
        }
        JayverDisplaySpace.unclip(ctx);
        drawThinScrollbar(ctx, viewX + viewW + 4, listY, listH);

        m.popMatrix();
    }

    private void drawHudOptionsView(GuiGraphicsExtractor ctx, HudWidget widget,
                                    int mouseX, int mouseY, double dt) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        float slideY = (1.0f - Ease.easeOutCubic(subViewFade)) * 6.0f;
        var m = ctx.pose();
        m.pushMatrix();
        m.translate(0.0f, slideY);

        int barH = 28;
        int backW = 10 + wiBack + 5 + wBackHud + 10;
        boolean bHover = inside(mouseX, mouseY, viewX, viewY, backW, barH);
        float bt = stepHover("hudopt:back", bHover, dt);
        JayverFx.hudGlassCustom(ctx, viewX, viewY, backW, barH, 6.0f,
                Ease.lerpColor(Theme.SURFACE_BG, Theme.SURFACE_HOVER, bt),
                Ease.lerpColor(Theme.BORDER_IDLE, Theme.BORDER_HOVER, bt), 0x0EFFFFFF);
        JayverFx.icon(ctx, IC_BACK, viewX + 9, Math.round(JayverFx.iconCenterY(viewY, barH)),
                Ease.lerpColor(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, bt));
        Theme.ui(ctx, LBL_BACK_HUD, viewX + 9 + wiBack + 5,
                Math.round(JayverFx.uiCenterY(viewY, barH)), Theme.TEXT_PRIMARY);
        addHit(viewX, viewY, backW, barH, false, c -> {
            activeHudWidget = null;
            draggingHudScale = false;
            scrollY = 0;
            targetScrollY = 0;
            subViewFade = 0.0f;
            if (searchBox != null) {
                searchBox.setVisible(section == Section.MODS);
            }
        });

        boolean visible = widget.isVisible();
        int toggleW = 38;
        int toggleH = 18;
        int tx = viewX + viewW - toggleW;
        int ty = viewY + (barH - toggleH) / 2;
        boolean swHover = inside(mouseX, mouseY, tx - 3, viewY, toggleW + 6, barH);
        float swHt = stepHover("hudopt:sw", swHover, dt);
        float st = stepTarget(hudSwitchAnimMap, widget.id(), visible ? 1.0f : 0.0f, dt, SWITCH_TAU_SEC);
        JayverFx.toggleSwitch(ctx, tx, ty, toggleW, toggleH, st, swHt, false);
        addHit(tx - 3, viewY, toggleW + 6, barH, false, c -> {
            widget.setVisible(!widget.isVisible());
            state.save();
        });

        int y = viewY + barH + 10;

        int infoH = 52;
        JayverFx.hudGlassCustom(ctx, viewX, y, viewW, infoH, 7.0f, Theme.SURFACE_BG, Theme.BORDER_IDLE, 0x0EFFFFFF);
        int iconBox = 36;
        JayverFx.roundedFill(ctx, viewX + 8, y + (infoH - iconBox) / 2, iconBox, iconBox, 6.0f, Theme.SURFACE_RECESSED);
        int iconColor = scaleAlpha(0xFFFFFFFF, Ease.lerp(0.50f, 1.0f, st));
        if (!JayverFx.drawCustomIcon(ctx, widget.id(), viewX + 8, y + (infoH - iconBox) / 2, iconBox, iconBox, 26, iconColor)) {
            Component fallback = hudIcon(widget.id());
            JayverFx.iconLgCentered(ctx, fallback, cachedWidth(fallback),
                    viewX + 8, y + (infoH - iconBox) / 2, iconBox, iconBox, iconColor);
        }
        Theme.ui(ctx, cachedUi(widget.label()), viewX + 54, y + 13, Theme.TEXT_PRIMARY);
        Theme.uiSmall(ctx, cachedSmall("Anchor: " + widget.anchor().name()), viewX + 54, y + 29, Theme.TEXT_MUTED);
        y += infoH + 8;

        int rowH = SETTING_ROW_H;
        boolean sHover = inside(mouseX, mouseY, viewX, y, viewW, rowH);
        float sh = stepHover("hudopt:scale", sHover || draggingHudScale, dt);
        JayverFx.hudGlassCustom(ctx, viewX, y, viewW, rowH, 7.0f,
                Ease.lerpColor(Theme.SURFACE_BG, Theme.SURFACE_HOVER, sh * 0.5f),
                Ease.lerpColor(Theme.BORDER_IDLE, Theme.BORDER_HOVER, sh), 0x0EFFFFFF);
        Theme.ui(ctx, cachedUi("Scale"), viewX + 12, Math.round(JayverFx.uiCenterY(y, rowH)), Theme.TEXT_PRIMARY);
        double frac = Math.max(0.0, Math.min(1.0,
                (widget.scale() - HudWidget.MIN_SCALE) / (HudWidget.MAX_SCALE - HudWidget.MIN_SCALE)));
        Component valComp = cachedSmall(String.format(Locale.ROOT, "%.2fx", widget.scale()));
        int vw = cachedWidth(valComp);
        int pillW = vw + 12;
        int trackW = Math.min(160, Math.max(70, viewW / 3));
        int trackX = viewX + viewW - pillW - 18 - trackW;
        int trackY = y + rowH / 2 - 2;
        hudScaleTrackX = trackX;
        hudScaleTrackW = trackW;
        JayverFx.roundedFill(ctx, trackX, trackY, trackW, 4, 2.0f, 0x26FFFFFF);
        JayverFx.roundedFill(ctx, trackX, trackY, Math.max(4, Math.round(trackW * (float) frac)), 4, 2.0f, ACTIVE_ACCENT);
        float knobSz = 8.0f + sh * 2.0f;
        float knobX = trackX + (trackW - knobSz) * (float) frac;
        JayverFx.roundedFill(ctx, knobX, y + (rowH - knobSz) * 0.5f, knobSz, knobSz, knobSz * 0.5f, 0xFFFFFFFF);
        JayverFx.roundedFill(ctx, viewX + viewW - pillW - 10, y + (rowH - 16) / 2, pillW, 16, 4.5f, Theme.SURFACE_RECESSED);
        Theme.uiSmall(ctx, valComp, viewX + viewW - pillW - 4,
                Math.round(JayverFx.uiSmallCenterY(y, rowH)), Theme.TEXT_SECONDARY);
        addHit(trackX - 8, y, trackW + 16, rowH, false, c -> {
            draggingHudScale = true;
            applyHudScaleAt(widget, JayverDisplaySpace.mouseXNormalized(c.x()));
        });
        y += rowH + 8;

        int btnGap = 8;
        int btnW = (viewW - btnGap) / 2;
        int btnH = 28;
        boolean rstHover = inside(mouseX, mouseY, viewX, y, btnW, btnH);
        float rt = stepHover("hudopt:rst", rstHover, dt);
        JayverFx.hudGlassCustom(ctx, viewX, y, btnW, btnH, 6.0f,
                Ease.lerpColor(Theme.SURFACE_BG, Theme.SURFACE_HOVER, rt),
                Ease.lerpColor(Theme.BORDER_IDLE, Theme.BORDER_HOVER, rt), 0x0EFFFFFF);
        Theme.ui(ctx, LBL_RESET_WIDGET, viewX + (btnW - wResetWidget) / 2,
                Math.round(JayverFx.uiCenterY(y, btnH)),
                Ease.lerpColor(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, rt));
        addHit(viewX, y, btnW, btnH, false, c -> {
            widget.resetToDefaults();
            state.save();
        });

        int edX = viewX + btnW + btnGap;
        boolean edHover = inside(mouseX, mouseY, edX, y, btnW, btnH);
        float et = stepHover("hudopt:ed", edHover, dt);
        JayverFx.hudGlassCustom(ctx, edX, y, btnW, btnH, 6.0f,
                Ease.lerpColor(ACTIVE_FOOTER, ACTIVE_FOOTER_HOVER, et),
                Ease.lerpColor(ACTIVE_BORDER, ACTIVE_BORDER_HOVER, et), 0x2034D399);
        Theme.ui(ctx, LBL_HUD_EDITOR, edX + (btnW - wHudEditor) / 2,
                Math.round(JayverFx.uiCenterY(y, btnH)), Theme.TEXT_PRIMARY);
        addHit(edX, y, btnW, btnH, false, c -> {
            setSearchFocused(false);
            minecraft.gui.setScreen(new JayverHudEditorScreen(this));
        });

        m.popMatrix();
    }

    private void applyHudScaleAt(HudWidget widget, double mouseX) {
        double frac = hudScaleTrackW <= 0 ? 0.0 : (mouseX - hudScaleTrackX) / hudScaleTrackW;
        frac = Math.max(0.0, Math.min(1.0, frac));
        widget.setScale(HudWidget.MIN_SCALE + frac * (HudWidget.MAX_SCALE - HudWidget.MIN_SCALE));
    }

    private void drawSettingRow(GuiGraphicsExtractor ctx, JayverClientState state, ClientModule module,
                                ModuleSettings.Descriptor desc, int x, int y, int w, int h,
                                int mouseX, int mouseY, double dt) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        Map<String, Float> hMap = settingHoverAnim.computeIfAbsent(module.id(), k -> new HashMap<>());
        float ht = stepHover(hMap, desc.key(), hover, dt);
        JayverFx.hudGlassCustom(ctx, x, y, w, h, 7.0f,
                Ease.lerpColor(Theme.SURFACE_BG, Theme.SURFACE_HOVER, ht * 0.65f),
                Ease.lerpColor(Theme.BORDER_IDLE, Theme.BORDER_HOVER, ht), 0x0EFFFFFF);
        Theme.ui(ctx, cachedUi(prettyKey(desc.key())), x + 12,
                Math.round(JayverFx.uiCenterY(y, h)), Theme.TEXT_PRIMARY);

        switch (desc.kind()) {
            case BOOLEAN -> {
                boolean val = module.settings().getBoolean(desc.key());
                Map<String, Float> sMap = settingSwitchAnim.computeIfAbsent(module.id(), k -> new HashMap<>());
                float st = stepTarget(sMap, desc.key(), val ? 1.0f : 0.0f, dt, SWITCH_TAU_SEC);
                int sw = 34;
                int sh = 16;
                JayverFx.toggleSwitch(ctx, x + w - sw - 10, y + (h - sh) / 2, sw, sh, st, ht, false);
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
                int pillW = vw + 12;
                int trackW = Math.min(140, Math.max(60, w / 3));
                int trackX = x + w - pillW - 18 - trackW;
                int trackY = y + h / 2 - 2;
                boolean isActive = sliderDragging && sliderModule == module && desc.key().equals(sliderKey);
                float activeHt = isActive ? 1.0f : ht;

                JayverFx.roundedFill(ctx, trackX, trackY, trackW, 4, 2.0f, 0x26FFFFFF);
                JayverFx.roundedFill(ctx, trackX, trackY, Math.max(4, Math.round(trackW * (float) frac)), 4, 2.0f, ACTIVE_ACCENT);
                float knobSz = 8.0f + activeHt * 2.0f;
                float knobX = trackX + (trackW - knobSz) * (float) frac;
                JayverFx.roundedFill(ctx, knobX, y + (h - knobSz) * 0.5f, knobSz, knobSz, knobSz * 0.5f, 0xFFFFFFFF);
                JayverFx.roundedFill(ctx, x + w - pillW - 10, y + (h - 16) / 2, pillW, 16, 4.5f, Theme.SURFACE_RECESSED);
                Theme.uiSmall(ctx, valComp, x + w - pillW - 4,
                        Math.round(JayverFx.uiSmallCenterY(y, h)), Theme.TEXT_SECONDARY);

                // Reuse single mutable slider state (zero per-frame SliderDrag allocations).
                addHit(trackX - 8, y, trackW + 16, h, true, c -> {
                    sliderDragging = true;
                    sliderModule = module;
                    sliderKey = desc.key();
                    sliderTrackX = trackX;
                    sliderTrackW = trackW;
                    sliderMin = min;
                    sliderMax = max;
                    applyActiveSliderAt(JayverDisplaySpace.mouseXNormalized(c.x()));
                });
            }
            case COLOR -> {
                int current = module.settings().getColor(desc.key());
                int sw = 14;
                int sx = x + w - COLOR_SWATCHES.length * (sw + 5) - 6;
                for (int swatch : COLOR_SWATCHES) {
                    int sy = y + (h - sw) / 2;
                    boolean active = (swatch & 0x00FFFFFF) == (current & 0x00FFFFFF);
                    boolean sHover = inside(mouseX, mouseY, sx - 2, sy - 2, sw + 4, sw + 4);
                    if (active) {
                        JayverFx.drawRoundedOutline(ctx, sx - 2, sy - 2, sw + 4, sw + 4, 5.0f, 0xFFFFFFFF);
                    } else if (sHover) {
                        JayverFx.drawRoundedOutline(ctx, sx - 2, sy - 2, sw + 4, sw + 4, 5.0f, 0x77FFFFFF);
                    }
                    JayverFx.roundedFill(ctx, sx, sy, sw, sw, 4.0f, swatch);
                    final int pick = swatch;
                    addHit(sx - 2, sy - 2, sw + 4, sw + 4, true, c -> {
                        module.settings().set(desc.key(), pick);
                        state.save();
                    });
                    sx += sw + 5;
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
                        boolean ch = inside(mouseX, mouseY, px, y + 6, cw, h - 12);
                        JayverFx.hudGlassCustom(ctx, px, y + 6, cw, h - 12, 5.0f,
                                active ? ACTIVE_FOOTER_HOVER : (ch ? Theme.SURFACE_HOVER : Theme.SURFACE_RECESSED),
                                active ? ACTIVE_BORDER_HOVER : (ch ? Theme.BORDER_HOVER : 0x16FFFFFF), 0x0EFFFFFF);
                        Theme.uiSmall(ctx, cc, px + 7, Math.round(JayverFx.uiSmallCenterY(y, h)),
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
        int y = listY - (int) Math.round(scrollY);
        int totalH = 0;
        Set<String> conflicts = state.keybinds().conflicts();

        Theme.uiSmall(ctx, LBL_GLOBAL, viewX + 2, y + 2, Theme.TEXT_MUTED);
        y += 14;
        totalH += 14;
        for (String[] row : GLOBAL_BINDS) {
            if (y + KEYBIND_ROW_H >= listY - 12 && y <= listY + listH + 12) {
                drawBindRow(ctx, state, row[0], row[1], viewX, y, viewW, KEYBIND_ROW_H,
                        conflicts.contains(row[0]), mouseX, mouseY, dt);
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
                        conflicts.contains(id), mouseX, mouseY, dt);
            }
            y += KEYBIND_ROW_STEP;
            totalH += KEYBIND_ROW_STEP;
        }

        maxScroll = Math.max(0, totalH - listH);
        targetScrollY = Math.max(0, Math.min(targetScrollY, maxScroll));
        if (scrollY > 2.0) {
            JayverFx.scrollFadeTop(ctx, viewX - 2, listY - 2, viewW + 4, 12, WINDOW_BG_RGB,
                    (float) Math.min(0.85, scrollY / 20.0));
        }
        if (maxScroll - scrollY > 2.0) {
            JayverFx.scrollFadeBottom(ctx, viewX - 2, listY + listH - 12, viewW + 4, 14, WINDOW_BG_RGB,
                    (float) Math.min(0.85, (maxScroll - scrollY) / 20.0));
        }
        JayverDisplaySpace.unclip(ctx);
        drawThinScrollbar(ctx, viewX + viewW + 4, listY, listH);
    }

    private void drawBindRow(GuiGraphicsExtractor ctx, JayverClientState state, String bindId, String label,
                             int x, int y, int w, int h, boolean conflict,
                             int mouseX, int mouseY, double dt) {
        boolean capturing = bindId.equals(capturingBindId);
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        float ht = stepHover(bindId, hover, dt);
        JayverFx.hudGlassCustom(ctx, x, y, w, h, 6.0f,
                Ease.lerpColor(0xFF11141B, 0xFF181D27, ht),
                capturing ? 0xAAFBBF24 : (conflict ? 0x66FBBF24 : Ease.lerpColor(0x16FFFFFF, 0x30FFFFFF, ht)),
                0x0EFFFFFF);

        Keybind bind = state.keybinds().get(bindId);
        int unbindW = bind.isBound() && !capturing ? 18 : 0;
        int unbindGap = unbindW > 0 ? 4 : 0;
        int keyW = 82;
        int modeW = 52;
        int unbindX = x + w - unbindW - 6;
        int keyX = (unbindW > 0 ? unbindX - unbindGap : x + w - 6) - keyW;
        int modeX = keyX - modeW - 6;
        int rightEdge = (conflict && !capturing) ? (modeX - wConflict - 18) : (modeX - 12);
        int maxLabelW = Math.max(48, rightEdge - (x + 12));
        Theme.ui(ctx, cachedUi(trimUi(label, maxLabelW)), x + 12,
                Math.round(JayverFx.uiCenterY(y, h)), Theme.TEXT_PRIMARY);

        if (conflict && !capturing) {
            int cw = wConflict + 10;
            int cx = modeX - cw - 6;
            int cy = y + (h - 15) / 2;
            JayverFx.roundedFill(ctx, cx, cy, cw, 15, 4.0f, 0x26FBBF24);
            Theme.uiSmall(ctx, LBL_CONFLICT, cx + 5, Math.round(JayverFx.uiSmallCenterY(cy, 15)), Theme.WARN);
        }

        int pillH = h - 8;
        int pillY = y + 4;
        Component modeComp = cachedSmall(bind.mode().name());
        JayverFx.hudGlassCustom(ctx, modeX, pillY, modeW, pillH, 4.5f,
                bind.mode() == BindMode.HOLD ? Theme.SURFACE_ACTIVE : Theme.SURFACE_RECESSED,
                bind.mode() == BindMode.HOLD ? 0x34FFFFFF : 0x16FFFFFF, 0x0CFFFFFF);
        Theme.uiSmall(ctx, modeComp, modeX + (modeW - cachedWidth(modeComp)) / 2,
                Math.round(JayverFx.uiSmallCenterY(pillY, pillH)), Theme.TEXT_SECONDARY);
        addHit(modeX, pillY, modeW, pillH, true, c -> {
            BindMode next = bind.mode() == BindMode.TOGGLE ? BindMode.HOLD : BindMode.TOGGLE;
            state.keybinds().setMode(bindId, next);
            JayverKeybinds.syncFromManager(state.keybinds());
            state.save();
        });

        String keyTxt = capturing ? "Press Key\u2026" : bind.displayName();
        Component keyComp = cachedSmall(keyTxt);
        JayverFx.hudGlassCustom(ctx, keyX, pillY, keyW, pillH, 4.5f,
                capturing ? 0x44FBBF24 : Theme.SURFACE_RECESSED,
                capturing ? 0xAAFBBF24 : (conflict ? 0x70FBBF24 : 0x22FFFFFF), 0x0EFFFFFF);
        Theme.uiSmall(ctx, keyComp, keyX + (keyW - cachedWidth(keyComp)) / 2,
                Math.round(JayverFx.uiSmallCenterY(pillY, pillH)),
                capturing || conflict ? Theme.WARN : Theme.TEXT_PRIMARY);
        addHit(keyX, pillY, keyW, pillH, true, c -> {
            setSearchFocused(false);
            capturingBindId = capturing ? null : bindId;
        });

        if (unbindW > 0) {
            boolean uHover = inside(mouseX, mouseY, unbindX, pillY, unbindW, pillH);
            JayverFx.roundedFill(ctx, unbindX, pillY, unbindW, pillH, 4.5f,
                    uHover ? 0x38EF4444 : 0x14FFFFFF);
            JayverFx.iconCentered(ctx, IC_CLOSE, wiClose, unbindX, pillY, unbindW, pillH,
                    uHover ? Theme.DANGER : Theme.TEXT_MUTED);
            addHit(unbindX, pillY, unbindW, pillH, true, c -> {
                state.keybinds().unbind(bindId);
                JayverKeybinds.syncFromManager(state.keybinds());
                state.save();
            });
        }
    }

    // ------------------------------------------------------------------
    // Client Settings View (grouped + animated switches + safe Reset)
    // ------------------------------------------------------------------

    private void drawSettingsView(GuiGraphicsExtractor ctx, int mouseX, int mouseY, double dt) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        var c = state.config().client;
        if (!clientAnimInit) {
            clientAnimInit = true;
            for (int i = 0; i < SETTINGS_LABELS.length; i++) {
                clientSwitchAnim[i] = getClientSetting(c, i) ? 1.0f : 0.0f;
            }
        }

        JayverDisplaySpace.clip(ctx, viewX - 2, viewY - 2, viewW + 4, viewH + 4);
        int y = viewY - (int) Math.round(scrollY);
        int totalH = 0;
        int rowH = SETTING_ROW_H;

        // Display & Appearance
        Theme.uiSmall(ctx, LBL_SEC_DISPLAY, viewX + 2, y + 2, Theme.TEXT_MUTED);
        y += 14;
        totalH += 14;

        if (y + rowH >= viewY - 12 && y <= viewY + viewH + 12) {
            boolean hover = inside(mouseX, mouseY, viewX, y, viewW, rowH);
            float ht = stepHover("set:bg", hover, dt);
            JayverFx.hudGlassCustom(ctx, viewX, y, viewW, rowH, 7.0f,
                    Ease.lerpColor(Theme.SURFACE_BG, Theme.SURFACE_HOVER, ht * 0.7f),
                    Ease.lerpColor(Theme.BORDER_IDLE, Theme.BORDER_HOVER, ht), 0x0EFFFFFF);
            Theme.ui(ctx, LBL_BG_LABEL, viewX + 12, Math.round(JayverFx.uiCenterY(y, rowH)), Theme.TEXT_PRIMARY);
            Component bgComp = cachedSmall(BackgroundPool.displayName(c.backgroundMode));
            int bw = cachedWidth(bgComp) + 16;
            int bh = 18;
            int by = y + (rowH - bh) / 2;
            JayverFx.hudGlassCustom(ctx, viewX + viewW - bw - 10, by, bw, bh, 5.0f,
                    ACTIVE_BADGE_BG, ACTIVE_BORDER, 0x2034D399);
            Theme.uiSmall(ctx, bgComp, viewX + viewW - bw - 2,
                    Math.round(JayverFx.uiSmallCenterY(by, bh)), Theme.TEXT_PRIMARY);
            addHit(viewX, y, viewW, rowH, true, click -> JayverBackgrounds.cycleMode(minecraft));
        }
        y += rowH + 5;
        totalH += rowH + 5;

        int[] groupStarts = {3, 10, 14};
        Component[] groupHeaders = {LBL_SEC_HUD, LBL_SEC_PERF, LBL_SEC_PVP_ITEMS};
        for (int i = 0; i < SETTINGS_LABELS.length; i++) {
            for (int g = 0; g < groupStarts.length; g++) {
                if (i == groupStarts[g]) {
                    y += 8;
                    totalH += 8;
                    Theme.uiSmall(ctx, groupHeaders[g], viewX + 2, y + 2, Theme.TEXT_MUTED);
                    y += 14;
                    totalH += 14;
                }
            }
            boolean on = getClientSetting(c, i);
            boolean hover = y + rowH >= viewY && y <= viewY + viewH && inside(mouseX, mouseY, viewX, y, viewW, rowH);
            clientRowHover[i] = approach(clientRowHover[i], hover ? 1.0f : 0.0f, dt, HOVER_TAU_SEC);
            clientSwitchAnim[i] = approach(clientSwitchAnim[i], on ? 1.0f : 0.0f, dt, SWITCH_TAU_SEC);

            if (y + rowH >= viewY - 12 && y <= viewY + viewH + 12) {
                float ht = clientRowHover[i];
                JayverFx.hudGlassCustom(ctx, viewX, y, viewW, rowH, 7.0f,
                        Ease.lerpColor(Theme.SURFACE_BG, Theme.SURFACE_HOVER, ht * 0.7f),
                        Ease.lerpColor(Theme.BORDER_IDLE, Theme.BORDER_HOVER, ht), 0x0EFFFFFF);
                Theme.ui(ctx, cachedUi(SETTINGS_LABELS[i]), viewX + 12,
                        Math.round(JayverFx.uiCenterY(y, rowH)), Theme.TEXT_PRIMARY);
                JayverFx.toggleSwitch(ctx, viewX + viewW - 44, y + (rowH - 16) / 2, 34, 16,
                        clientSwitchAnim[i], ht, false);
                final int idx = i;
                addHit(viewX, y, viewW, rowH, true, click -> {
                    toggleClientSetting(c, idx);
                    state.save();
                });
            }
            y += rowH + 5;
            totalH += rowH + 5;
        }

        // Safe two-click Reset All Defaults button (far away from header Close button).
        y += 8;
        totalH += 8;
        int rstH = 28;
        if (y + rstH >= viewY - 12 && y <= viewY + viewH + 12) {
            boolean rHover = inside(mouseX, mouseY, viewX, y, viewW, rstH);
            float rt = stepHover("set:reset", rHover, dt);
            JayverFx.hudGlassCustom(ctx, viewX, y, viewW, rstH, 6.5f,
                    resetConfirmArmed ? 0x44EF4444 : Ease.lerpColor(0xFF14171F, 0xFF20181C, rt),
                    resetConfirmArmed ? 0xAAF87171 : Ease.lerpColor(0x20FFFFFF, 0x55F87171, rt), 0x10FFFFFF);
            Component lbl = resetConfirmArmed ? LBL_CONFIRM_RESET : LBL_RESET_ALL;
            int lw = resetConfirmArmed ? wConfirmReset : wResetAll;
            int contentW = wiRefresh + 6 + lw;
            int sx = viewX + (viewW - contentW) / 2;
            int fg = resetConfirmArmed ? 0xFFFFFFFF : Ease.lerpColor(Theme.TEXT_SECONDARY, Theme.DANGER, rt);
            JayverFx.icon(ctx, IC_REFRESH, sx, Math.round(JayverFx.iconCenterY(y, rstH)), fg);
            Theme.ui(ctx, lbl, sx + wiRefresh + 6, Math.round(JayverFx.uiCenterY(y, rstH)), fg);
            addHit(viewX, y, viewW, rstH, true, click -> handleResetAllClick(state));
        }
        totalH += rstH + 8;

        maxScroll = Math.max(0, totalH - viewH);
        targetScrollY = Math.max(0, Math.min(targetScrollY, maxScroll));
        if (scrollY > 2.0) {
            JayverFx.scrollFadeTop(ctx, viewX - 2, viewY - 2, viewW + 4, 12, WINDOW_BG_RGB,
                    (float) Math.min(0.85, scrollY / 20.0));
        }
        if (maxScroll - scrollY > 2.0) {
            JayverFx.scrollFadeBottom(ctx, viewX - 2, viewY + viewH - 12, viewW + 4, 14, WINDOW_BG_RGB,
                    (float) Math.min(0.85, (maxScroll - scrollY) / 20.0));
        }
        JayverDisplaySpace.unclip(ctx);
        drawThinScrollbar(ctx, viewX + viewW + 4, viewY, viewH);
    }

    private void handleResetAllClick(JayverClientState state) {
        if (!resetConfirmArmed) {
            resetConfirmArmed = true;
            resetArmUntilMs = System.currentTimeMillis() + 3500L;
            return;
        }
        resetConfirmArmed = false;
        state.keybinds().resetDefaults();
        JayverKeybinds.syncFromManager(state.keybinds());
        for (ClientModule m : state.registry().all()) {
            m.settings().loadFrom(m.settings().defaults());
            m.setEnabled(false);
        }
        state.hud().resetToDefaults();
        state.save();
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

    private void drawThinScrollbar(GuiGraphicsExtractor ctx, int x, int y, int h) {
        if (maxScroll <= 0 || h <= 16) {
            return;
        }
        int thumbH = Math.max(18, Math.round((float) (h * h / (h + maxScroll))));
        int thumbY = y + Math.round((float) ((scrollY / maxScroll) * (h - thumbH)));
        JayverFx.roundedFill(ctx, x, thumbY, 3, thumbH, 1.5f, 0x38FFFFFF);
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

        if (isSearchVisible() && searchBox != null) {
            if (!searchQuery.isEmpty() && inside(mx, my, headerX + headerW - 24, headerY + 4, 22, HEADER_H - 8)) {
                JayverFx.playClick();
                searchBox.setValue("");
                searchBox.moveCursorToEnd(false);
                targetScrollY = 0;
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
                ? (viewY + viewH - DOCK_H - 10)
                : (viewY + viewH);
        boolean overView = inside(mx, my, viewX, viewY, viewW, Math.max(0, viewBottom - viewY));
        for (int i = hitCount - 1; i >= 0; i--) {
            HitSlot hit = hitPool.get(i);
            if (hit.inView && !overView) {
                continue;
            }
            if (hit.contains(mx, my)) {
                JayverFx.playClick();
                hit.action.accept(event);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (sliderDragging && sliderModule != null) {
            applyActiveSliderAt(JayverDisplaySpace.mouseXNormalized(event.x()));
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
        if (sliderDragging || draggingHudScale) {
            sliderDragging = false;
            sliderModule = null;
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
            targetScrollY = Math.max(0.0, Math.min(targetScrollY - amountY * 32.0, maxScroll));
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
                JayverFx.playClick();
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

        if (event.key() == InputConstants.KEY_TAB && activeModule == null && activeHudWidget == null) {
            JayverFx.playClick();
            Section next = switch (section) {
                case MODS -> Section.KEYBINDS;
                case KEYBINDS -> Section.SETTINGS;
                case SETTINGS -> Section.MODS;
            };
            switchSection(next);
            return true;
        }

        if (event.isEscape()) {
            JayverFx.playClick();
            if (activeModule != null || activeHudWidget != null) {
                activeModule = null;
                activeHudWidget = null;
                draggingHudScale = false;
                sliderDragging = false;
                scrollY = 0;
                targetScrollY = 0;
                subViewFade = 0.0f;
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

    private void drawPerfDiagnosticsPill(GuiGraphicsExtractor ctx, JayverClientState state,
                                         int x, int y, int w, int h) {
        long nowMs = System.currentTimeMillis();
        var perf = state.perf();
        String preset = state.fpsBoostModule().isEnabled() ? state.fpsBoostModule().preset() : "Off";
        boolean stab = perf.fpsStabilizerActive;
        boolean presetChanged = !preset.equals(lastPerfPreset);
        if (lastPerfLabelMs == 0L || presetChanged || nowMs - lastPerfLabelMs >= 250L) {
            lastPerfLabelMs = nowMs;
            if (presetChanged
                    || perf.culledEntitiesLastFrame != lastCulledE
                    || perf.culledBlockEntitiesLastFrame != lastCulledBe
                    || perf.culledParticlesLastSecond != lastCulledP
                    || stab != lastPerfStab) {
                lastPerfPreset = preset;
                lastCulledE = perf.culledEntitiesLastFrame;
                lastCulledBe = perf.culledBlockEntitiesLastFrame;
                lastCulledP = perf.culledParticlesLastSecond;
                lastPerfStab = stab;
                String txt = "Preset: " + preset
                        + "   \u00b7   Culled " + lastCulledE + "E / " + lastCulledBe + "BE / " + lastCulledP + "P/s"
                        + (lastPerfStab ? "   \u00b7   Stabilizer Active" : "");
                perfBadgeComp = Theme.uiSmall(txt);
                perfBadgeW = Theme.textRenderer().width(perfBadgeComp);
            }
        }
        JayverFx.hudGlassCustom(ctx, x, y, w, h, 5.0f, 0xCC0E1419, 0x3634D399, 0x14FFFFFF);
        Theme.uiSmall(ctx, perfBadgeComp, x + (w - perfBadgeW) / 2,
                Math.round(JayverFx.uiSmallCenterY(y, h)),
                state.fpsBoostModule().isEnabled() ? Theme.EMERALD : Theme.TEXT_SECONDARY);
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
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------
    // Fallback icon mapping & cached helpers
    // ------------------------------------------------------------------

    private static Component moduleIcon(String id) {
        return switch (id) {
            case "fullbright", "visual_clarity", "particle_multiplier" -> LG_SPARKLES;
            case "time_changer" -> LG_REPLAY;
            case "weather_changer" -> LG_EYE;
            case "smooth_zoom" -> LG_SEARCH;
            case "toggle_sprint", "toggle_sneak" -> LG_SPRINT;
            case "snaplook", "freelook", "custom_crosshair", "custom_hitboxes" -> LG_ORBIT;
            case "hit_color", "viewmodel_tweak" -> LG_GAMEPAD;
            case "no_hurt_cam", "low_fire" -> LG_SHIELD;
            case "dynamic_fov" -> LG_SPEED;
            case "chat_tab_qol", "auto_gg", "quick_chat_macros" -> LG_CHAT;
            case "fps_boost", "fps_stabilizer" -> LG_SPEED;
            case "entity_culling", "render_optimizer" -> LG_MONITOR;
            case "block_overlay", "bow_indicator" -> LG_GAMEPAD;
            case "damage_vignette", "clean_screen" -> LG_SHIELD;
            case "motion_blur", "chunk_overlay" -> LG_EYE;
            case "waypoints" -> LG_ORBIT;
            case "screenshot_plus" -> LG_MONITOR;
            default -> LG_LAYERS;
        };
    }

    private static Component hudIcon(String id) {
        return switch (id) {
            case "fps", "ping" -> LG_SPEED;
            case "frame_time" -> LG_MONITOR;
            case "coords", "direction", "target_hud" -> LG_ORBIT;
            case "clock" -> LG_REPLAY;
            case "armor", "pvp_items" -> LG_SHIELD;
            case "cps", "combo", "reach" -> LG_GAMEPAD;
            default -> LG_CHART;
        };
    }

    private void ensureIconWidths() {
        if (iconWidthsReady) {
            return;
        }
        iconWidthsReady = true;
        Font f = Theme.textRenderer();
        wiGrid = f.width(IC_GRID);
        wiLayout = f.width(IC_LAYOUT);
        wiSettings = f.width(IC_SETTINGS);
        wiSearch = f.width(IC_SEARCH);
        wiClose = f.width(IC_CLOSE);
        wiBack = f.width(IC_BACK);
        wiRefresh = f.width(IC_REFRESH);
        wBackMods = f.width(LBL_BACK_MODS);
        wBackHud = f.width(LBL_BACK_HUD);
        wEmpty = f.width(LBL_EMPTY);
        wConflict = f.width(LBL_CONFLICT);
        wResetAll = f.width(LBL_RESET_ALL);
        wConfirmReset = f.width(LBL_CONFIRM_RESET);
        wBgLabel = f.width(LBL_BG_LABEL);
        wHudEditor = f.width(LBL_HUD_EDITOR);
        wResetWidget = f.width(LBL_RESET_WIDGET);
        wNoSettings = f.width(LBL_NO_SETTINGS);
        for (int i = 0; i < CAT_LABELS.length; i++) {
            catLabelW[i] = f.width(CAT_LABELS[i]);
            catIconW[i] = f.width(CAT_ICONS[i]);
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
        float next = approach(cur, hovered ? 1.0f : 0.0f, dt, HOVER_TAU_SEC);
        if (curObj == null || next != cur) {
            map.put(key, next);
        }
        return next;
    }

    private float stepTarget(Map<String, Float> map, String key, float target, double dt, double tau) {
        Float curObj = map.get(key);
        if (curObj == null) {
            map.put(key, target);
            return target;
        }
        float cur = curObj;
        float next = approach(cur, target, dt, tau);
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

    private void applyActiveSliderAt(double mouseX) {
        if (sliderModule == null || sliderKey == null) {
            return;
        }
        double frac = sliderTrackW <= 0 ? 0.0 : (mouseX - sliderTrackX) / sliderTrackW;
        frac = Math.max(0.0, Math.min(1.0, frac));
        double val = sliderMin + frac * (sliderMax - sliderMin);
        ModuleSettings.Descriptor desc = sliderModule.settings().descriptors().get(sliderKey);
        if (desc == null) {
            return;
        }
        if (desc.kind() == ModuleSettings.Kind.INT) {
            sliderModule.settings().set(sliderKey, (int) Math.round(val));
        } else {
            sliderModule.settings().set(sliderKey, val);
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
