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
import dev.jayver.client.fabric26.ui.JayverLogoCache;
import dev.jayver.client.fabric26.ui.JayverText;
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
 *   <li>Crisp 1:1 physical-pixel FreeType typography &amp; Material Symbols via
 *       {@link JayverText}, paired with Lanczos-3 downsampled {@link JayverLogoCache}.</li>
 *   <li>Horizontal left navigation rail with framed logo mark, bespoke keyboard
 *       icon, sliding active pill indicator, and muted bottom version footer.</li>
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

    private static final int RAIL_W = 116;
    private static final int RAIL_ROW_H = 26;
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

    // Logical font heights in 960x540 normalized space (rasterized 1:1 in physical pixels by JayverText).
    private static final float BRAND_SIZE = 10.5f;
    private static final float UI_SIZE = 8.5f;
    private static final float DESC_SIZE = 8.0f;
    private static final float SMALL_SIZE = 7.5f;
    private static final float MICRO_SIZE = 7.0f;
    private static final float ICON_SIZE = 11.25f;
    private static final float ICON_SM_SIZE = 10.0f;
    private static final float ICON_LG_SIZE = 19.0f;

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

    // Pre-allocated static Strings (zero per-frame Component/Style allocations via JayverText).
    private static final Component SEARCH_TITLE = Component.literal("Search modules");
    private static final String BRAND_MICRO = "JAYVER";
    private static final String VERSION_TEXT =
            "v" + JayverClientState.CLIENT_VERSION + " \u00b7 " + JayverClientState.MC_VERSION;

    private static final String LBL_MODS_RAIL = "Mods";
    private static final String LBL_KEYBINDS_RAIL = "Keybinds";
    private static final String LBL_EDIT_HUD_RAIL = "HUD Editor";
    private static final String LBL_SETTINGS_RAIL = "Settings";

    private static final String TITLE_MODS = "Mods";
    private static final String TITLE_KEYBINDS = "Keybinds";
    private static final String TITLE_SETTINGS = "Settings";
    private static final String LBL_BACK_MODS = "Back to Mods";
    private static final String LBL_BACK_HUD = "Back to HUD";
    private static final String LBL_HUD_EDITOR = "Open HUD Editor";
    private static final String LBL_RESET_WIDGET = "Reset Position & Scale";
    private static final String LBL_RESET_ALL = "Reset All Defaults";
    private static final String LBL_CONFIRM_RESET = "Click Again to Confirm Reset";
    private static final String LBL_EMPTY = "No modules match your search.";
    private static final String LBL_NO_SETTINGS = "No configurable options for this module.";
    private static final String LBL_GLOBAL = "GLOBAL";
    private static final String LBL_MODULES_HDR = "MODULES";
    private static final String LBL_KEYBIND_HINT =
            "Click a bind to rebind  \u00b7  ESC cancels  \u00b7  Backspace/Del unbinds";
    private static final String LBL_CONFLICT = "Conflict";
    private static final String LBL_BG_LABEL = "Menu & Loading Background";
    private static final String LBL_PRESS_KEY = "Press Key\u2026";
    private static final String LBL_SCALE = "Scale";

    private static final String LBL_SEC_DISPLAY = "DISPLAY & APPEARANCE";
    private static final String LBL_SEC_HUD = "HUD & TELEMETRY";
    private static final String LBL_SEC_PERF = "PERFORMANCE";
    private static final String LBL_SEC_PVP_ITEMS = "PVP ITEM COUNTERS";

    private static final String[] CAT_LABELS = {
            "All", "Performance", "Combat", "Movement", "Visual", "HUD", "QoL"
    };
    private static final String[] CAT_ICONS = {
            JayverFx.ICON_GRID, JayverFx.ICON_SPEED, JayverFx.ICON_GAMEPAD,
            JayverFx.ICON_SPRINT, JayverFx.ICON_SPARKLES, JayverFx.ICON_CHART, JayverFx.ICON_TUNE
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

    private static final class TrimCacheEntry {
        String source;
        float maxW;
        float scale;
        String trimmed;
        float width;
    }

    private final Screen parent;
    private Section section;
    private ModuleCategory filterCategory; // null = All
    private ClientModule activeModule;
    private HudWidget activeHudWidget;
    private EditBox searchBox;
    private String searchQuery = "";
    private String cachedShownQuery = "";
    private float cachedShownQueryMaxW = -1.0f;
    private float cachedShownQueryScale = -1.0f;
    private float cachedShownQueryW;
    private String capturingBindId;
    private boolean resetConfirmArmed;
    private long resetArmUntilMs;

    // Pooled mutable hit slots (zero per-frame Hit allocations).
    private final List<HitSlot> hitPool = new ArrayList<>(80);
    private int hitCount;

    // Reusable buffers & caches.
    private final List<ClientModule> filteredBuf = new ArrayList<>(24);
    private final List<ClientModule> sortedBuf = new ArrayList<>(24);
    private final Map<String, Float> hoverMap = new HashMap<>(32);
    private final Map<String, Float> tileHoverMap = new HashMap<>(32);
    private final Map<String, Float> hudHoverMap = new HashMap<>(16);
    private final Map<String, Float> switchAnimMap = new HashMap<>(32);
    private final Map<String, Float> hudSwitchAnimMap = new HashMap<>(24);
    private final Map<String, Map<String, Float>> settingSwitchAnim = new HashMap<>(24);
    private final Map<String, Map<String, Float>> settingHoverAnim = new HashMap<>(24);
    private final Map<String, String> prettyKeyCache = new HashMap<>(64);
    private final Map<String, String> anchorLabelCache = new HashMap<>(16);
    private final Map<String, TrimCacheEntry> tileNameCache = new HashMap<>(48);
    private final Map<String, TrimCacheEntry> bindLabelCache = new HashMap<>(48);
    private final Map<String, Float> smallWidthCache = new HashMap<>(64);
    private final Map<String, Float> smallMedWidthCache = new HashMap<>(32);
    private final float[] clientSwitchAnim = new float[SETTINGS_LABELS.length];
    private final float[] clientRowHover = new float[SETTINGS_LABELS.length];
    private boolean clientAnimInit;
    private final float[] catHover = new float[7];
    private final float[] railHover = new float[4];

    // Cached dynamic formatting strings to prevent per-frame String.format allocations.
    private int lastHudScaleHundredths = Integer.MIN_VALUE;
    private String cachedHudScaleStr = "1.00x";
    private final Map<String, String> sliderValueCache = new HashMap<>(32);
    private final Map<String, Double> sliderLastVal = new HashMap<>(32);

    // Live 4 Hz zero-allocation FPS Boost diagnostics pill.
    private long lastPerfLabelMs;
    private int lastCulledE = -1, lastCulledBe = -1, lastCulledP = -1;
    private boolean lastPerfStab;
    private String lastPerfPreset = "";
    private String perfBadgeStr = "Competitive";
    private float perfBadgeW;
    private float perfBadgeScale = -1.0f;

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
    private String modCountBadge = "0";
    private float modCountBadgeW;
    private String searchHintText = "Search mods\u2026";
    private Component searchHintComp = Component.literal("Search mods\u2026");

    // Scale-aware cached widths.
    private float cachedMetricsScale = -1.0f;
    private float wiSearch, wiBack, wiRefresh;
    private float wTitleMods, wTitleKeybinds, wTitleSettings;
    private float wBackMods, wBackHud, wEmpty, wConflict, wResetAll, wConfirmReset;
    private float wHudEditor, wResetWidget;
    private final float[] catLabelW = new float[7];
    private final float[] catIconW = new float[7];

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
            modCountBadge = Integer.toString(modCount);
            if (cachedMetricsScale > 0.01f) {
                modCountBadgeW = JayverText.width(JayverText.SEMIBOLD, modCountBadge, MICRO_SIZE, cachedMetricsScale);
            }
            searchHintText = "Search " + modCount + " mods\u2026";
            searchHintComp = Component.literal(searchHintText);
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
            cachedShownQueryMaxW = -1.0f;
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
        float normScale = JayverDisplaySpace.normalizedScale();

        JayverDisplaySpace.beginNormalized(ctx);
        JayverText.beginScale(normScale);
        try {
            ensureIconWidths(normScale);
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
            JayverText.endScale();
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

        // Brand lockup header: clean transparent mark framed in a subtle obsidian badge + bold JAYVER.
        int brandY = winY + 12;
        int badgeSz = 22;
        JayverFx.hudGlassCustom(ctx, winX + 10, brandY, badgeSz, badgeSz, 6.0f,
                0xFF141821, 0x28FFFFFF, 0x0EFFFFFF);
        JayverLogoCache.drawMark(ctx, winX + 14, brandY + 4, 14.0f, 0xFFF4F5F7);
        JayverText.drawVCentered(ctx, JayverText.BOLD, BRAND_MICRO, BRAND_SIZE,
                winX + 38, brandY, badgeSz, Theme.TEXT_PRIMARY);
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

        drawRailRow(ctx, 0, rowX, yMods, rowW, RAIL_ROW_H, JayverFx.ICON_GRID, false, LBL_MODS_RAIL,
                section == Section.MODS, true, mouseX, mouseY, dt, c -> switchSection(Section.MODS));
        drawRailRow(ctx, 1, rowX, yKeys, rowW, RAIL_ROW_H, null, true, LBL_KEYBINDS_RAIL,
                section == Section.KEYBINDS, false, mouseX, mouseY, dt, c -> switchSection(Section.KEYBINDS));

        ctx.fill(winX + 10, divY, winX + RAIL_W - 10, divY + 1, Theme.DIVIDER);

        drawRailRow(ctx, 2, rowX, yHud, rowW, RAIL_ROW_H, JayverFx.ICON_LAYOUT, false, LBL_EDIT_HUD_RAIL,
                false, false, mouseX, mouseY, dt, c -> {
                    setSearchFocused(false);
                    minecraft.gui.setScreen(new JayverHudEditorScreen(this));
                });
        drawRailRow(ctx, 3, rowX, ySet, rowW, RAIL_ROW_H, JayverFx.ICON_SETTINGS, false, LBL_SETTINGS_RAIL,
                section == Section.SETTINGS, false, mouseX, mouseY, dt, c -> switchSection(Section.SETTINGS));

        // Clean muted centered version footer (no heavy boxed pill).
        int footH = 16;
        int footY = winY + winH - 12 - footH;
        JayverText.drawCentered(ctx, JayverText.MEDIUM, VERSION_TEXT, MICRO_SIZE,
                rowX, footY, rowW, footH, 0xFF7B8392);
    }

    private void drawRailRow(GuiGraphicsExtractor ctx, int idx, int x, int y, int w, int h,
                             String icon, boolean useKeyboardPng, String label,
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
            JayverFx.drawKeyboardIcon(ctx, iconBoxX, y, iconBoxW, h, 12, icColor);
        } else {
            JayverText.iconCentered(ctx, icon, ICON_SIZE, iconBoxX, y, iconBoxW, h, icColor);
        }
        JayverText.drawVCentered(ctx, active ? JayverText.SEMIBOLD : JayverText.MEDIUM,
                label, UI_SIZE, x + 26, y, h, txColor);

        if (showCountBadge && cachedModuleCount > 0) {
            int bw = Math.round(modCountBadgeW) + 8;
            int bh = 13;
            int bx = x + w - bw - 4;
            int by = y + (h - bh) / 2;
            JayverFx.roundedFill(ctx, bx, by, bw, bh, 4.0f, active ? 0x26FFFFFF : 0x16FFFFFF);
            JayverText.drawCentered(ctx, JayverText.SEMIBOLD, modCountBadge, MICRO_SIZE,
                    bx, by, bw, bh, active ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);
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

        String titleStr;
        float titleW;
        if (section == Section.MODS) {
            titleStr = TITLE_MODS;
            titleW = wTitleMods;
        } else if (section == Section.KEYBINDS) {
            titleStr = TITLE_KEYBINDS;
            titleW = wTitleKeybinds;
        } else {
            titleStr = TITLE_SETTINGS;
            titleW = wTitleSettings;
        }
        JayverText.drawVCentered(ctx, JayverText.SEMIBOLD, titleStr, UI_SIZE,
                headerX + 10, headerY, HEADER_H, Theme.TEXT_PRIMARY);

        if (isSearchVisible()) {
            int sepX = headerX + 10 + Math.round(titleW) + 8;
            ctx.fill(sepX, headerY + 7, sepX + 1, headerY + HEADER_H - 7, Theme.DIVIDER);
            int iconX = sepX + 7;
            JayverText.icon(ctx, JayverFx.ICON_SEARCH, iconX,
                    JayverText.iconCenterBaselineY(ICON_SM_SIZE, headerY, HEADER_H),
                    ICON_SM_SIZE, focused ? Theme.TEXT_SECONDARY : Theme.TEXT_MUTED);

            searchBoxX = iconX + Math.round(wiSearch) + 6;
            searchBoxY = headerY;
            searchBoxW = Math.max(24, (headerX + headerW) - searchBoxX - (searchQuery.isEmpty() ? 10 : 24));
            if (searchBox != null) {
                searchBox.setVisible(true);
                searchBox.setX(-1000);
                searchBox.setY(-1000);
                searchBox.setWidth(searchBoxW);
            }
            if (searchQuery.isEmpty()) {
                JayverText.drawVCentered(ctx, JayverText.MEDIUM, searchHintText, UI_SIZE,
                        searchBoxX, headerY, HEADER_H, Theme.TEXT_MUTED);
            } else {
                float maxW = Math.max(20.0f, searchBoxW - 6.0f);
                if (Math.abs(maxW - cachedShownQueryMaxW) > 0.5f
                        || Math.abs(cachedMetricsScale - cachedShownQueryScale) > 0.002f) {
                    cachedShownQueryMaxW = maxW;
                    cachedShownQueryScale = cachedMetricsScale;
                    cachedShownQuery = JayverText.trim(JayverText.MEDIUM, searchQuery, UI_SIZE, maxW);
                    cachedShownQueryW = JayverText.width(JayverText.MEDIUM, cachedShownQuery, UI_SIZE, cachedMetricsScale);
                }
                JayverText.drawVCentered(ctx, JayverText.MEDIUM, cachedShownQuery, UI_SIZE,
                        searchBoxX, headerY, HEADER_H, Theme.TEXT_PRIMARY);
            }
            if (focused && ((System.currentTimeMillis() / 520L) & 1L) == 0L) {
                int caretX = searchBoxX + Math.round(searchQuery.isEmpty() ? 0.0f : cachedShownQueryW) + 1;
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
                JayverText.iconCentered(ctx, JayverFx.ICON_CLOSE, ICON_SM_SIZE, bx, by, 18, 18,
                        Ease.lerpColor(Theme.TEXT_MUTED, Theme.TEXT_PRIMARY, ct));
            }
        } else if (activeModule != null) {
            int sepX = headerX + 10 + Math.round(titleW) + 8;
            ctx.fill(sepX, headerY + 7, sepX + 1, headerY + HEADER_H - 7, Theme.DIVIDER);
            JayverText.drawVCentered(ctx, JayverText.MEDIUM, activeModule.name(), UI_SIZE,
                    sepX + 8, headerY, HEADER_H, Theme.TEXT_SECONDARY);
        } else if (activeHudWidget != null) {
            int sepX = headerX + 10 + Math.round(titleW) + 8;
            ctx.fill(sepX, headerY + 7, sepX + 1, headerY + HEADER_H - 7, Theme.DIVIDER);
            JayverText.drawVCentered(ctx, JayverText.MEDIUM, activeHudWidget.label(), UI_SIZE,
                    sepX + 8, headerY, HEADER_H, Theme.TEXT_SECONDARY);
        }

        // Clean standalone Close button (dangerous Reset moved safely inside Settings tab).
        int closeX = headerX + headerW + headerControlGap;
        boolean cHover = inside(mouseX, mouseY, closeX, headerY, headerCloseW, HEADER_H);
        float ct = stepHover("hdr:close", cHover, dt);
        JayverFx.hudGlassCustom(ctx, closeX, headerY, headerCloseW, HEADER_H, 6.0f,
                Ease.lerpColor(Theme.SURFACE_BG, Theme.SURFACE_HOVER, ct),
                Ease.lerpColor(0x22FFFFFF, 0x44FFFFFF, ct),
                Ease.lerpColor(0x10FFFFFF, 0x1EFFFFFF, ct));
        JayverText.iconCentered(ctx, JayverFx.ICON_CLOSE, ICON_SIZE, closeX, headerY, headerCloseW, HEADER_H,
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
                JayverText.drawVCentered(ctx, JayverText.MEDIUM, LBL_EMPTY, UI_SIZE,
                        viewX + (viewW - wEmpty) * 0.5f, viewY + 24, 18, Theme.TEXT_MUTED);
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
        JayverText.iconCentered(ctx, JayverFx.ICON_SETTINGS, ICON_SM_SIZE, gx, gy, 16, 16,
                Ease.lerpColor(0xFF7D8696, Theme.TEXT_PRIMARY, gHt));

        // Upper showcase zone: pixel-snapped bespoke monochrome duotone PNG icon.
        int zoneY = y + 18;
        int zoneH = Math.max(24, h - tileFooterH - 18);
        int iconSize = Math.max(28, Math.min(32, zoneH - 6));
        int iconColor = locked
                ? scaleAlpha(Theme.WARN, 0.85f)
                : scaleAlpha(0xFFFFFFFF, Ease.lerp(0.45f + ht * 0.28f, 1.0f, st));
        if (!JayverFx.drawCustomIcon(ctx, mod.id(), x, zoneY, w, zoneH, iconSize, iconColor)) {
            JayverText.iconCentered(ctx, moduleIcon(mod.id()), ICON_LG_SIZE, x, zoneY, w, zoneH, iconColor);
        }

        // Optically dead-center footer title (zero steady-state allocations).
        int footerY = y + h - tileFooterH;
        TrimCacheEntry entry = cachedTrimmed(tileNameCache, mod.id(), mod.name(),
                Math.max(24.0f, w - 14.0f), SMALL_SIZE, JayverText.SEMIBOLD);
        int nameColor = locked
                ? Theme.WARN
                : Ease.lerpColor(Ease.lerpColor(0xFFA9B1C0, Theme.TEXT_PRIMARY, ht), 0xFFFFFFFF, st);
        JayverText.drawVCentered(ctx, JayverText.SEMIBOLD, entry.trimmed, SMALL_SIZE,
                x + (w - entry.width) * 0.5f, footerY, tileFooterH, nameColor);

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
        JayverText.iconCentered(ctx, JayverFx.ICON_SETTINGS, ICON_SM_SIZE, gx, gy, 16, 16,
                Ease.lerpColor(0xFF7D8696, Theme.TEXT_PRIMARY, gHt));

        int zoneY = y + 18;
        int zoneH = Math.max(24, h - tileFooterH - 18);
        int iconSize = Math.max(28, Math.min(32, zoneH - 6));
        int iconColor = scaleAlpha(0xFFFFFFFF, Ease.lerp(0.45f + ht * 0.28f, 1.0f, st));
        if (!JayverFx.drawCustomIcon(ctx, widget.id(), x, zoneY, w, zoneH, iconSize, iconColor)) {
            JayverText.iconCentered(ctx, hudIcon(widget.id()), ICON_LG_SIZE, x, zoneY, w, zoneH, iconColor);
        }

        int footerY = y + h - tileFooterH;
        TrimCacheEntry entry = cachedTrimmed(tileNameCache, "hud:" + widget.id(), widget.label(),
                Math.max(24.0f, w - 14.0f), SMALL_SIZE, JayverText.SEMIBOLD);
        JayverText.drawVCentered(ctx, JayverText.SEMIBOLD, entry.trimmed, SMALL_SIZE,
                x + (w - entry.width) * 0.5f, footerY, tileFooterH,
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
        boolean compact = viewW < 420;
        float totalWf = pad * 2.0f;
        for (int i = 0; i < CAT_LABELS.length; i++) {
            totalWf += compact ? (14.0f + catIconW[i]) : (7.0f + catIconW[i] + 4.0f + catLabelW[i] + 7.0f);
            if (i + 1 < CAT_LABELS.length) totalWf += pillGap;
        }
        dockW = Math.min(viewW, Math.round(totalWf));
        dockX = viewX + (viewW - dockW) / 2;
        dockY = winY + winH - 10 - DOCK_H;

        JayverFx.shadow(ctx, dockX, dockY, dockW, DOCK_H, 7.0f, 8.0f, 0x60000000);
        JayverFx.hudGlassCustom(ctx, dockX, dockY, dockW, DOCK_H, 7.0f,
                0xF211141B, 0x28FFFFFF, 0x10FFFFFF);
        JayverFx.topSpecular(ctx, dockX, dockY, dockW, 7.0f, 0x1CFFFFFF);

        int ph = DOCK_H - pad * 2;
        int py = dockY + pad;

        // First locate target indicator bounds.
        float scanX = dockX + pad;
        float targetX = scanX;
        float targetW = 0;
        for (int i = 0; i < CAT_LABELS.length; i++) {
            float pw = compact ? (14.0f + catIconW[i]) : (7.0f + catIconW[i] + 4.0f + catLabelW[i] + 7.0f);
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

        float px = dockX + pad;
        for (int i = 0; i < CAT_LABELS.length; i++) {
            ModuleCategory cat = CAT_VALUES[i];
            int pw = Math.round(compact ? (14.0f + catIconW[i]) : (7.0f + catIconW[i] + 4.0f + catLabelW[i] + 7.0f));
            int pxi = Math.round(px);
            if (pxi + pw > dockX + dockW - pad + 1) {
                break;
            }
            boolean active = filterCategory == cat;
            boolean hover = inside(mouseX, mouseY, pxi, py, pw, ph);
            catHover[i] = approach(catHover[i], (hover && !active) ? 1.0f : 0.0f, dt, HOVER_TAU_SEC);
            if (!active && catHover[i] > 0.02f) {
                JayverFx.roundedFill(ctx, pxi, py, pw, ph, 4.5f, scaleAlpha(0xFF191D26, catHover[i]));
            }

            int fg = active ? 0xFFFFFFFF : Ease.lerpColor(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, catHover[i]);
            float ix = compact ? (px + (pw - catIconW[i]) * 0.5f) : (px + 7.0f);
            JayverText.icon(ctx, CAT_ICONS[i], ix,
                    JayverText.iconCenterBaselineY(ICON_SM_SIZE, py, ph), ICON_SM_SIZE, fg);
            if (!compact) {
                JayverText.drawVCentered(ctx, active ? JayverText.SEMIBOLD : JayverText.MEDIUM,
                        CAT_LABELS[i], SMALL_SIZE, px + 7.0f + catIconW[i] + 4.0f, py, ph, fg);
            }

            final ModuleCategory target = cat;
            addHit(pxi, py, pw, ph, false, c -> {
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
        int backW = 10 + Math.round(wiBack) + 5 + Math.round(wBackMods) + 10;
        boolean bHover = inside(mouseX, mouseY, viewX, viewY, backW, barH);
        float bt = stepHover("opt:back", bHover, dt);
        JayverFx.hudGlassCustom(ctx, viewX, viewY, backW, barH, 6.0f,
                Ease.lerpColor(Theme.SURFACE_BG, Theme.SURFACE_HOVER, bt),
                Ease.lerpColor(Theme.BORDER_IDLE, Theme.BORDER_HOVER, bt),
                Ease.lerpColor(0x0EFFFFFF, 0x1EFFFFFF, bt));
        JayverText.icon(ctx, JayverFx.ICON_BACK, viewX + 9,
                JayverText.iconCenterBaselineY(ICON_SM_SIZE, viewY, barH),
                ICON_SM_SIZE, Ease.lerpColor(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, bt));
        JayverText.drawVCentered(ctx, JayverText.SEMIBOLD, LBL_BACK_MODS, UI_SIZE,
                viewX + 9 + wiBack + 5, viewY, barH, Theme.TEXT_PRIMARY);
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
        String bindTxt = capturing ? LBL_PRESS_KEY : bind.displayName();
        float bindW = cachedSmallWidth(bindTxt, JayverText.SEMIBOLD);
        int bw = Math.max(58, Math.round(bindW) + 18);
        int chipH = 20;
        int chipY = viewY + (barH - chipH) / 2;
        int bx = tx - 8 - bw;
        boolean kHover = inside(mouseX, mouseY, bx, chipY, bw, chipH);
        float kt = stepHover("opt:key", kHover, dt);
        JayverFx.hudGlassCustom(ctx, bx, chipY, bw, chipH, 5.5f,
                capturing ? 0x44FBBF24 : Ease.lerpColor(Theme.SURFACE_BG, Theme.SURFACE_HOVER, kt),
                capturing ? 0xAAFBBF24 : Ease.lerpColor(Theme.BORDER_IDLE, Theme.BORDER_HOVER, kt),
                capturing ? 0x55FBBF24 : 0x0EFFFFFF);
        JayverText.drawVCentered(ctx, JayverText.SEMIBOLD, bindTxt, SMALL_SIZE,
                bx + (bw - bindW) * 0.5f, chipY, chipH, capturing ? Theme.WARN : Theme.TEXT_PRIMARY);
        addHit(bx, chipY, bw, chipH, false, c -> {
            setSearchFocused(false);
            capturingBindId = capturing ? null : bindId;
        });

        String modeTxt = bind.mode().name();
        float modeTxtW = cachedSmallWidth(modeTxt, JayverText.SEMIBOLD);
        int mw = Math.round(modeTxtW) + 14;
        int mx = bx - 6 - mw;
        boolean mHover = inside(mouseX, mouseY, mx, chipY, mw, chipH);
        float mt = stepHover("opt:mode", mHover, dt);
        JayverFx.hudGlassCustom(ctx, mx, chipY, mw, chipH, 5.5f,
                bind.mode() == BindMode.HOLD
                        ? Ease.lerpColor(0xFF1F2733, 0xFF283242, mt)
                        : Ease.lerpColor(Theme.SURFACE_BG, Theme.SURFACE_HOVER, mt),
                Ease.lerpColor(Theme.BORDER_IDLE, Theme.BORDER_HOVER, mt), 0x0EFFFFFF);
        JayverText.drawVCentered(ctx, JayverText.SEMIBOLD, modeTxt, SMALL_SIZE,
                mx + 7.0f, chipY, chipH,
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

        // Crisp readable Inter Medium module description.
        JayverText.drawVCentered(ctx, JayverText.MEDIUM, mod.description(), DESC_SIZE,
                viewX + 2, y, 16, 0xFF9CA3B2);
        y += 20;
        totalH += 20;

        if (mod.settings().descriptors().isEmpty()) {
            JayverText.drawVCentered(ctx, JayverText.MEDIUM, LBL_NO_SETTINGS, DESC_SIZE,
                    viewX + 2, y + 4, 16, Theme.TEXT_MUTED);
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
        int backW = 10 + Math.round(wiBack) + 5 + Math.round(wBackHud) + 10;
        boolean bHover = inside(mouseX, mouseY, viewX, viewY, backW, barH);
        float bt = stepHover("hudopt:back", bHover, dt);
        JayverFx.hudGlassCustom(ctx, viewX, viewY, backW, barH, 6.0f,
                Ease.lerpColor(Theme.SURFACE_BG, Theme.SURFACE_HOVER, bt),
                Ease.lerpColor(Theme.BORDER_IDLE, Theme.BORDER_HOVER, bt), 0x0EFFFFFF);
        JayverText.icon(ctx, JayverFx.ICON_BACK, viewX + 9,
                JayverText.iconCenterBaselineY(ICON_SM_SIZE, viewY, barH),
                ICON_SM_SIZE, Ease.lerpColor(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, bt));
        JayverText.drawVCentered(ctx, JayverText.SEMIBOLD, LBL_BACK_HUD, UI_SIZE,
                viewX + 9 + wiBack + 5, viewY, barH, Theme.TEXT_PRIMARY);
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
            JayverText.iconCentered(ctx, hudIcon(widget.id()), ICON_LG_SIZE,
                    viewX + 8, y + (infoH - iconBox) / 2, iconBox, iconBox, iconColor);
        }
        JayverText.drawVCentered(ctx, JayverText.SEMIBOLD, widget.label(), UI_SIZE,
                viewX + 54, y + 10, 16, Theme.TEXT_PRIMARY);
        String anchorName = widget.anchor().name();
        String anchorLabel = anchorLabelCache.computeIfAbsent(anchorName, k -> "Anchor: " + k);
        JayverText.drawVCentered(ctx, JayverText.MEDIUM, anchorLabel, SMALL_SIZE,
                viewX + 54, y + 26, 14, Theme.TEXT_MUTED);
        y += infoH + 8;

        int rowH = SETTING_ROW_H;
        boolean sHover = inside(mouseX, mouseY, viewX, y, viewW, rowH);
        float sh = stepHover("hudopt:scale", sHover || draggingHudScale, dt);
        JayverFx.hudGlassCustom(ctx, viewX, y, viewW, rowH, 7.0f,
                Ease.lerpColor(Theme.SURFACE_BG, Theme.SURFACE_HOVER, sh * 0.5f),
                Ease.lerpColor(Theme.BORDER_IDLE, Theme.BORDER_HOVER, sh), 0x0EFFFFFF);
        JayverText.drawVCentered(ctx, JayverText.MEDIUM, LBL_SCALE, UI_SIZE,
                viewX + 12, y, rowH, Theme.TEXT_PRIMARY);
        double frac = Math.max(0.0, Math.min(1.0,
                (widget.scale() - HudWidget.MIN_SCALE) / (HudWidget.MAX_SCALE - HudWidget.MIN_SCALE)));
        int hundredths = (int) Math.round(widget.scale() * 100.0);
        if (hundredths != lastHudScaleHundredths) {
            lastHudScaleHundredths = hundredths;
            cachedHudScaleStr = String.format(Locale.ROOT, "%.2fx", hundredths / 100.0);
        }
        float vw = cachedSmallWidth(cachedHudScaleStr, JayverText.MEDIUM);
        int pillW = Math.round(vw) + 12;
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
        JayverText.drawCentered(ctx, JayverText.MEDIUM, cachedHudScaleStr, SMALL_SIZE,
                viewX + viewW - pillW - 10, y + (rowH - 16) / 2, pillW, 16, Theme.TEXT_SECONDARY);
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
        JayverText.drawVCentered(ctx, JayverText.SEMIBOLD, LBL_RESET_WIDGET, UI_SIZE,
                viewX + (btnW - wResetWidget) * 0.5f, y, btnH,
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
        JayverText.drawVCentered(ctx, JayverText.SEMIBOLD, LBL_HUD_EDITOR, UI_SIZE,
                edX + (btnW - wHudEditor) * 0.5f, y, btnH, Theme.TEXT_PRIMARY);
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
        String label = prettyKeyCached(desc.key());
        JayverText.drawVCentered(ctx, JayverText.MEDIUM, label, UI_SIZE, x + 12, y, h, Theme.TEXT_PRIMARY);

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
                String cacheKey = module.id() + ":" + desc.key();
                Double lastVal = sliderLastVal.get(cacheKey);
                String shown;
                if (lastVal == null || Math.abs(lastVal - current) > 1.0e-6) {
                    sliderLastVal.put(cacheKey, current);
                    shown = desc.kind() == ModuleSettings.Kind.INT
                            ? Integer.toString((int) Math.round(current))
                            : String.format(Locale.ROOT, "%.2f", current);
                    sliderValueCache.put(cacheKey, shown);
                } else {
                    shown = sliderValueCache.get(cacheKey);
                }
                float vw = cachedSmallWidth(shown, JayverText.MEDIUM);
                int pillW = Math.round(vw) + 12;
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
                JayverText.drawCentered(ctx, JayverText.MEDIUM, shown, SMALL_SIZE,
                        x + w - pillW - 10, y + (h - 16) / 2, pillW, 16, Theme.TEXT_SECONDARY);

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
                        boolean active = choice.equalsIgnoreCase(current);
                        int face = active ? JayverText.SEMIBOLD : JayverText.MEDIUM;
                        float choiceW = cachedSmallWidth(choice, face);
                        int cw = Math.round(choiceW) + 14;
                        px -= cw;
                        boolean ch = inside(mouseX, mouseY, px, y + 6, cw, h - 12);
                        JayverFx.hudGlassCustom(ctx, px, y + 6, cw, h - 12, 5.0f,
                                active ? ACTIVE_FOOTER_HOVER : (ch ? Theme.SURFACE_HOVER : Theme.SURFACE_RECESSED),
                                active ? ACTIVE_BORDER_HOVER : (ch ? Theme.BORDER_HOVER : 0x16FFFFFF), 0x0EFFFFFF);
                        JayverText.drawVCentered(ctx, face, choice, SMALL_SIZE,
                                px + 7.0f, y, h, active ? 0xFFFFFFFF : Theme.TEXT_SECONDARY);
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
        JayverText.drawVCentered(ctx, JayverText.MEDIUM, LBL_KEYBIND_HINT, SMALL_SIZE,
                viewX + 2, viewY, 14, Theme.TEXT_MUTED);
        int listY = viewY + 18;
        int listH = Math.max(40, viewH - 18);

        JayverDisplaySpace.clip(ctx, viewX - 2, listY - 2, viewW + 4, listH + 4);
        int y = listY - (int) Math.round(scrollY);
        int totalH = 0;
        Set<String> conflicts = state.keybinds().conflicts();

        JayverText.drawVCentered(ctx, JayverText.SEMIBOLD, LBL_GLOBAL, MICRO_SIZE,
                viewX + 2, y, 12, Theme.TEXT_MUTED);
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
        JayverText.drawVCentered(ctx, JayverText.SEMIBOLD, LBL_MODULES_HDR, MICRO_SIZE,
                viewX + 2, y, 12, Theme.TEXT_MUTED);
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
        int rightEdge = (conflict && !capturing) ? (modeX - Math.round(wConflict) - 18) : (modeX - 12);
        float maxLabelW = Math.max(48.0f, rightEdge - (x + 12));
        TrimCacheEntry lblEntry = cachedTrimmed(bindLabelCache, bindId, label,
                maxLabelW, UI_SIZE, JayverText.MEDIUM);
        JayverText.drawVCentered(ctx, JayverText.MEDIUM, lblEntry.trimmed, UI_SIZE,
                x + 12, y, h, Theme.TEXT_PRIMARY);

        if (conflict && !capturing) {
            int cw = Math.round(wConflict) + 10;
            int cx = modeX - cw - 6;
            int cy = y + (h - 15) / 2;
            JayverFx.roundedFill(ctx, cx, cy, cw, 15, 4.0f, 0x26FBBF24);
            JayverText.drawCentered(ctx, JayverText.SEMIBOLD, LBL_CONFLICT, MICRO_SIZE,
                    cx, cy, cw, 15, Theme.WARN);
        }

        int pillH = h - 8;
        int pillY = y + 4;
        String modeTxt = bind.mode().name();
        float modeTxtW = cachedSmallWidth(modeTxt, JayverText.SEMIBOLD);
        JayverFx.hudGlassCustom(ctx, modeX, pillY, modeW, pillH, 4.5f,
                bind.mode() == BindMode.HOLD ? Theme.SURFACE_ACTIVE : Theme.SURFACE_RECESSED,
                bind.mode() == BindMode.HOLD ? 0x34FFFFFF : 0x16FFFFFF, 0x0CFFFFFF);
        JayverText.drawVCentered(ctx, JayverText.SEMIBOLD, modeTxt, SMALL_SIZE,
                modeX + (modeW - modeTxtW) * 0.5f, pillY, pillH, Theme.TEXT_SECONDARY);
        addHit(modeX, pillY, modeW, pillH, true, c -> {
            BindMode next = bind.mode() == BindMode.TOGGLE ? BindMode.HOLD : BindMode.TOGGLE;
            state.keybinds().setMode(bindId, next);
            JayverKeybinds.syncFromManager(state.keybinds());
            state.save();
        });

        String keyTxt = capturing ? LBL_PRESS_KEY : bind.displayName();
        float keyTxtW = cachedSmallWidth(keyTxt, JayverText.SEMIBOLD);
        JayverFx.hudGlassCustom(ctx, keyX, pillY, keyW, pillH, 4.5f,
                capturing ? 0x44FBBF24 : Theme.SURFACE_RECESSED,
                capturing ? 0xAAFBBF24 : (conflict ? 0x70FBBF24 : 0x22FFFFFF), 0x0EFFFFFF);
        JayverText.drawVCentered(ctx, JayverText.SEMIBOLD, keyTxt, SMALL_SIZE,
                keyX + (keyW - keyTxtW) * 0.5f, pillY, pillH,
                capturing || conflict ? Theme.WARN : Theme.TEXT_PRIMARY);
        addHit(keyX, pillY, keyW, pillH, true, c -> {
            setSearchFocused(false);
            capturingBindId = capturing ? null : bindId;
        });

        if (unbindW > 0) {
            boolean uHover = inside(mouseX, mouseY, unbindX, pillY, unbindW, pillH);
            JayverFx.roundedFill(ctx, unbindX, pillY, unbindW, pillH, 4.5f,
                    uHover ? 0x38EF4444 : 0x14FFFFFF);
            JayverText.iconCentered(ctx, JayverFx.ICON_CLOSE, ICON_SM_SIZE, unbindX, pillY, unbindW, pillH,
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
        JayverText.drawVCentered(ctx, JayverText.SEMIBOLD, LBL_SEC_DISPLAY, MICRO_SIZE,
                viewX + 2, y, 12, Theme.TEXT_MUTED);
        y += 14;
        totalH += 14;

        if (y + rowH >= viewY - 12 && y <= viewY + viewH + 12) {
            boolean hover = inside(mouseX, mouseY, viewX, y, viewW, rowH);
            float ht = stepHover("set:bg", hover, dt);
            JayverFx.hudGlassCustom(ctx, viewX, y, viewW, rowH, 7.0f,
                    Ease.lerpColor(Theme.SURFACE_BG, Theme.SURFACE_HOVER, ht * 0.7f),
                    Ease.lerpColor(Theme.BORDER_IDLE, Theme.BORDER_HOVER, ht), 0x0EFFFFFF);
            JayverText.drawVCentered(ctx, JayverText.MEDIUM, LBL_BG_LABEL, UI_SIZE,
                    viewX + 12, y, rowH, Theme.TEXT_PRIMARY);
            String bgName = BackgroundPool.displayName(c.backgroundMode);
            float bgW = cachedSmallWidth(bgName, JayverText.SEMIBOLD);
            int bw = Math.round(bgW) + 16;
            int bh = 18;
            int by = y + (rowH - bh) / 2;
            JayverFx.hudGlassCustom(ctx, viewX + viewW - bw - 10, by, bw, bh, 5.0f,
                    ACTIVE_BADGE_BG, ACTIVE_BORDER, 0x2034D399);
            JayverText.drawCentered(ctx, JayverText.SEMIBOLD, bgName, SMALL_SIZE,
                    viewX + viewW - bw - 10, by, bw, bh, Theme.TEXT_PRIMARY);
            addHit(viewX, y, viewW, rowH, true, click -> JayverBackgrounds.cycleMode(minecraft));
        }
        y += rowH + 5;
        totalH += rowH + 5;

        int[] groupStarts = {3, 10, 14};
        String[] groupHeaders = {LBL_SEC_HUD, LBL_SEC_PERF, LBL_SEC_PVP_ITEMS};
        for (int i = 0; i < SETTINGS_LABELS.length; i++) {
            for (int g = 0; g < groupStarts.length; g++) {
                if (i == groupStarts[g]) {
                    y += 8;
                    totalH += 8;
                    JayverText.drawVCentered(ctx, JayverText.SEMIBOLD, groupHeaders[g], MICRO_SIZE,
                            viewX + 2, y, 12, Theme.TEXT_MUTED);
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
                JayverText.drawVCentered(ctx, JayverText.MEDIUM, SETTINGS_LABELS[i], UI_SIZE,
                        viewX + 12, y, rowH, Theme.TEXT_PRIMARY);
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
            String lbl = resetConfirmArmed ? LBL_CONFIRM_RESET : LBL_RESET_ALL;
            float lw = resetConfirmArmed ? wConfirmReset : wResetAll;
            float contentW = wiRefresh + 6.0f + lw;
            float sx = viewX + (viewW - contentW) * 0.5f;
            int fg = resetConfirmArmed ? 0xFFFFFFFF : Ease.lerpColor(Theme.TEXT_SECONDARY, Theme.DANGER, rt);
            JayverText.icon(ctx, JayverFx.ICON_REFRESH, sx,
                    JayverText.iconCenterBaselineY(ICON_SM_SIZE, y, rstH), ICON_SM_SIZE, fg);
            JayverText.drawVCentered(ctx, JayverText.SEMIBOLD, lbl, UI_SIZE,
                    sx + wiRefresh + 6.0f, y, rstH, fg);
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
        boolean scaleChanged = Math.abs(cachedMetricsScale - perfBadgeScale) > 0.002f;
        if (lastPerfLabelMs == 0L || presetChanged || scaleChanged || nowMs - lastPerfLabelMs >= 250L) {
            lastPerfLabelMs = nowMs;
            boolean textChanged = presetChanged
                    || perf.culledEntitiesLastFrame != lastCulledE
                    || perf.culledBlockEntitiesLastFrame != lastCulledBe
                    || perf.culledParticlesLastSecond != lastCulledP
                    || stab != lastPerfStab;
            if (textChanged) {
                lastPerfPreset = preset;
                lastCulledE = perf.culledEntitiesLastFrame;
                lastCulledBe = perf.culledBlockEntitiesLastFrame;
                lastCulledP = perf.culledParticlesLastSecond;
                lastPerfStab = stab;
                perfBadgeStr = "Preset: " + preset
                        + "   \u00b7   Culled " + lastCulledE + "E / " + lastCulledBe + "BE / " + lastCulledP + "P/s"
                        + (lastPerfStab ? "   \u00b7   Stabilizer Active" : "");
            }
            if (textChanged || scaleChanged) {
                perfBadgeScale = cachedMetricsScale;
                perfBadgeW = JayverText.width(JayverText.SEMIBOLD, perfBadgeStr, SMALL_SIZE, cachedMetricsScale);
            }
        }
        JayverFx.hudGlassCustom(ctx, x, y, w, h, 5.0f, 0xCC0E1419, 0x3634D399, 0x14FFFFFF);
        JayverText.drawVCentered(ctx, JayverText.SEMIBOLD, perfBadgeStr, SMALL_SIZE,
                x + (w - perfBadgeW) * 0.5f, y, h,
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

    private static String moduleIcon(String id) {
        return switch (id) {
            case "fullbright", "visual_clarity", "particle_multiplier" -> JayverFx.ICON_SPARKLES;
            case "time_changer" -> JayverFx.ICON_REPLAY;
            case "weather_changer" -> JayverFx.ICON_VISIBILITY;
            case "smooth_zoom" -> JayverFx.ICON_SEARCH;
            case "toggle_sprint", "toggle_sneak" -> JayverFx.ICON_SPRINT;
            case "snaplook", "freelook", "custom_crosshair", "custom_hitboxes" -> JayverFx.ICON_ORBIT;
            case "hit_color", "viewmodel_tweak" -> JayverFx.ICON_GAMEPAD;
            case "no_hurt_cam", "low_fire" -> JayverFx.ICON_SHIELD;
            case "dynamic_fov" -> JayverFx.ICON_SPEED;
            case "chat_tab_qol", "auto_gg", "quick_chat_macros" -> JayverFx.ICON_CHAT;
            case "fps_boost", "fps_stabilizer" -> JayverFx.ICON_SPEED;
            case "entity_culling", "render_optimizer" -> JayverFx.ICON_MONITOR;
            case "block_overlay", "bow_indicator" -> JayverFx.ICON_GAMEPAD;
            case "damage_vignette", "clean_screen" -> JayverFx.ICON_SHIELD;
            case "motion_blur", "chunk_overlay" -> JayverFx.ICON_VISIBILITY;
            case "waypoints" -> JayverFx.ICON_ORBIT;
            case "screenshot_plus" -> JayverFx.ICON_MONITOR;
            case "jayver_nametags" -> JayverFx.ICON_PERSON;
            default -> JayverFx.ICON_LAYERS;
        };
    }

    private static String hudIcon(String id) {
        return switch (id) {
            case "fps", "ping" -> JayverFx.ICON_SPEED;
            case "frame_time" -> JayverFx.ICON_MONITOR;
            case "coords", "direction", "target_hud" -> JayverFx.ICON_ORBIT;
            case "clock" -> JayverFx.ICON_REPLAY;
            case "armor", "pvp_items" -> JayverFx.ICON_SHIELD;
            case "cps", "combo", "reach" -> JayverFx.ICON_GAMEPAD;
            default -> JayverFx.ICON_CHART;
        };
    }

    private void ensureIconWidths(float scale) {
        if (Math.abs(scale - cachedMetricsScale) < 0.002f) {
            return;
        }
        cachedMetricsScale = scale;
        smallWidthCache.clear();
        smallMedWidthCache.clear();
        cachedShownQueryMaxW = -1.0f;
        perfBadgeScale = -1.0f;

        wiSearch = JayverText.width(JayverText.ICONS, JayverFx.ICON_SEARCH, ICON_SM_SIZE, scale);
        wiBack = JayverText.width(JayverText.ICONS, JayverFx.ICON_BACK, ICON_SM_SIZE, scale);
        wiRefresh = JayverText.width(JayverText.ICONS, JayverFx.ICON_REFRESH, ICON_SM_SIZE, scale);
        wTitleMods = JayverText.width(JayverText.SEMIBOLD, TITLE_MODS, UI_SIZE, scale);
        wTitleKeybinds = JayverText.width(JayverText.SEMIBOLD, TITLE_KEYBINDS, UI_SIZE, scale);
        wTitleSettings = JayverText.width(JayverText.SEMIBOLD, TITLE_SETTINGS, UI_SIZE, scale);
        wBackMods = JayverText.width(JayverText.SEMIBOLD, LBL_BACK_MODS, UI_SIZE, scale);
        wBackHud = JayverText.width(JayverText.SEMIBOLD, LBL_BACK_HUD, UI_SIZE, scale);
        wEmpty = JayverText.width(JayverText.MEDIUM, LBL_EMPTY, UI_SIZE, scale);
        wConflict = JayverText.width(JayverText.SEMIBOLD, LBL_CONFLICT, MICRO_SIZE, scale);
        wResetAll = JayverText.width(JayverText.SEMIBOLD, LBL_RESET_ALL, UI_SIZE, scale);
        wConfirmReset = JayverText.width(JayverText.SEMIBOLD, LBL_CONFIRM_RESET, UI_SIZE, scale);
        wHudEditor = JayverText.width(JayverText.SEMIBOLD, LBL_HUD_EDITOR, UI_SIZE, scale);
        wResetWidget = JayverText.width(JayverText.SEMIBOLD, LBL_RESET_WIDGET, UI_SIZE, scale);
        modCountBadgeW = JayverText.width(JayverText.SEMIBOLD, modCountBadge, MICRO_SIZE, scale);
        for (int i = 0; i < CAT_LABELS.length; i++) {
            catLabelW[i] = JayverText.width(JayverText.SEMIBOLD, CAT_LABELS[i], SMALL_SIZE, scale);
            catIconW[i] = JayverText.width(JayverText.ICONS, CAT_ICONS[i], ICON_SM_SIZE, scale);
        }
    }

    private float cachedSmallWidth(String text, int face) {
        if (text == null || text.isEmpty()) {
            return 0.0f;
        }
        Map<String, Float> cache = (face == JayverText.SEMIBOLD) ? smallWidthCache : smallMedWidthCache;
        Float w = cache.get(text);
        if (w == null) {
            w = JayverText.width(face, text, SMALL_SIZE, cachedMetricsScale);
            cache.put(text, w);
        }
        return w;
    }

    private TrimCacheEntry cachedTrimmed(Map<String, TrimCacheEntry> cache, String key,
                                         String source, float maxW, float size, int face) {
        TrimCacheEntry entry = cache.get(key);
        String src = source == null ? "" : source;
        if (entry == null) {
            entry = new TrimCacheEntry();
            cache.put(key, entry);
        }
        if (!src.equals(entry.source) || Math.abs(maxW - entry.maxW) > 0.5f
                || Math.abs(cachedMetricsScale - entry.scale) > 0.002f) {
            entry.source = src;
            entry.maxW = maxW;
            entry.scale = cachedMetricsScale;
            entry.trimmed = JayverText.trim(face, src, size, maxW);
            entry.width = JayverText.width(face, entry.trimmed, size, cachedMetricsScale);
        }
        return entry;
    }

    private String prettyKeyCached(String key) {
        if (key == null || key.isEmpty()) {
            return "";
        }
        String cached = prettyKeyCache.get(key);
        if (cached == null) {
            cached = prettyKey(key);
            prettyKeyCache.put(key, cached);
        }
        return cached;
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

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
