package dev.jayver.client.fabric26.ui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import dev.jayver.client.core.ui.Ease;
import dev.jayver.client.fabric26.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.sounds.SoundEvents;

import java.util.HashMap;
import java.util.Map;

/**
 * Clean-room high-DPI UI rendering engine (MC 26.3).
 *
 * <p>Operates in exact physical framebuffer pixels ({@code scale(1/guiScale)})
 * using runtime-generated white alpha-masked {@link NativeImage} +
 * {@link DynamicTexture} SDF primitives ({@code blur=false, clamp=true}),
 * tinted at draw time with any ARGB color for razor-sharp {@code 1px}/{@code 2px}
 * hairlines, top-to-bottom gradient borders, and soft 9-slice drop shadows.</p>
 */
public final class JayverFx {

    // Material Symbols Rounded icon fonts (cached in Theme.java — zero allocs).
    public static final Identifier ICONS_FONT = Theme.ICON_FONT;
    public static final Style ICONS_STYLE = Theme.ICON_STYLE;
    public static final Style ICONS_LG_STYLE = Theme.ICON_LG_STYLE;

    // Verified DISTINCT non-empty Material Symbols Rounded codepoints (audited from 101-glyph TTF subset).
    public static final Identifier ICON_KEYBOARD_TEX =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/icon_keyboard.png");
    public static final int ICON_KEYBOARD_TEX_PX = 120;

    public static final String ICON_SETTINGS = "\uE8B8";     // gear
    public static final String ICON_SEARCH = "\uE8B6";       // magnifying glass
    public static final String ICON_CLOSE = "\uE5CD";        // X
    public static final String ICON_BACK = "\uE5C4";         // left arrow
    public static final String ICON_GRID = "\uE9B0";         // 4-square grid
    public static final String ICON_DASHBOARD = "\uE871";    // bento dashboard
    public static final String ICON_LAYOUT = "\uE66B";       // split layout / HUD editor
    public static final String ICON_EDIT = "\uE3C9";         // pencil
    public static final String ICON_LOGOUT = "\uE9BA";       // logout door
    public static final String ICON_GROUP = "\uE7EF";        // multiplayer users
    public static final String ICON_VISIBILITY = "\uE8F4";   // eye
    public static final String ICON_SPEED = "\uE9E4";        // speedometer gauge
    public static final String ICON_REPLAY = "\uE042";       // circular replay arrow
    public static final String ICON_CHAT = "\uE0BF";         // chat bubbles
    public static final String ICON_GAMEPAD = "\uEA28";      // controller / combat
    public static final String ICON_TUNE = "\uE429";         // sliders / tune
    public static final String ICON_FOLDER = "\uE2C8";       // folder
    public static final String ICON_CHART = "\uE26B";        // bar chart / HUD
    public static final String ICON_TROPHY = "\uEA23";       // trophy / advancements
    public static final String ICON_SPRINT = "\uE566";       // runner / movement
    public static final String ICON_SHIELD = "\uE9E0";       // shield / armor
    public static final String ICON_ORBIT = "\uE577";        // 360 orbit arrow
    public static final String ICON_MONITOR = "\uE30C";      // display monitor
    public static final String ICON_SPARKLES = "\uE65F";     // sparkles / visual
    public static final String ICON_LAYERS = "\uE53B";       // layers
    public static final String ICON_REFRESH = "\uF053";      // circular reset arrow
    public static final String ICON_TRASH = "\uE872";        // trash / delete
    public static final String ICON_TOOLS = "\uF10B";        // crossed wrench + hammer
    public static final String ICON_PERSON = "\uE7FD";       // person silhouette
    public static final String ICON_PUBLIC = "\uE80B";       // globe
    public static final String ICON_POWER = "\uE8AC";        // power
    public static final String ICON_CROWN = "\uECB3";        // crown / realms
    public static final String ICON_CHECK = "\uE5CA";        // checkmark
    public static final String ICON_WARNING = "\uE002";      // warning triangle
    public static final String ICON_PLUS = "\uE145";         // plus
    public static final String ICON_MINUS = "\uE15B";        // minus
    public static final String ICON_CHEVRON_RIGHT = "\uE5CC";
    public static final String ICON_CHEVRON_LEFT = "\uE5CB";
    public static final String ICON_EXTERNAL = "\uF8CE";

    // Compatibility aliases mapped strictly to verified non-empty glyphs.
    public static final String ICON_KEYBOARD = ICON_TOOLS;   // prefer drawKeyboardIcon() for crisp keyboard PNG
    public static final String ICON_COMPASS = ICON_ORBIT;
    public static final String ICON_CROSSHAIR = ICON_ORBIT;
    public static final String ICON_CLOCK = ICON_REPLAY;
    public static final String ICON_SUN = ICON_SPARKLES;
    public static final String ICON_ZOOM = ICON_SEARCH;
    public static final String ICON_CPU = ICON_MONITOR;
    public static final String ICON_WIFI = ICON_SPEED;
    public static final String ICON_IMAGE = ICON_MONITOR;
    public static final String ICON_EXPAND_MORE = ICON_CHEVRON_RIGHT;
    public static final String ICON_RESTART = ICON_REFRESH;
    public static final String ICON_PALETTE = ICON_SPARKLES;

    // Single mathematically calibrated vertical optical baselines (derived from TTF outlines + MC 7.0 baseline):
    //   icons.json (11px, center=0.500): drawY = boxY + (boxH - 3.0f) * 0.5f
    //   icons_lg.json (20px, center=0.500): drawY = boxY + (boxH + 6.0f) * 0.5f
    //   ui.json (9px, cap-center=0.364): drawY = boxY + (boxH - 7.5f) * 0.5f
    //   ui_small.json (7.5px, cap-center=0.364): drawY = boxY + (boxH - 8.5f) * 0.5f
    private static final float ICON_H_SPAN = 3.0f;
    private static final float ICON_LG_H_SPAN = -6.0f;
    private static final float UI_H_SPAN = 7.5f;
    private static final float UI_SMALL_H_SPAN = 8.5f;

    private static final float BUTTON_SHADOW_SPREAD_LOGICAL = 4.0f;
    private static final float PANEL_SHADOW_SPREAD_LOGICAL = 8.0f;
    private static final float HUD_GLASS_RADIUS_LOGICAL = 4.0f;

    private static final Map<Long, Identifier> FILL_CACHE = new HashMap<>();
    private static final Map<Long, Identifier> RING_CACHE = new HashMap<>();
    private static final Map<Long, Identifier> SHADOW_CACHE = new HashMap<>();

    private static final int ICON_HI_PX = 120;
    private static final int ICON_LO_PX = 60;
    private static final Map<String, IconEntry> ICON_TEX_CACHE = new HashMap<>(48);
    private static ResourceManager lastIconRm;

    private record IconEntry(Identifier hiId, Identifier loId, boolean hasHi, boolean hasLo) {
    }

    private JayverFx() {
    }

    /** Creates a cached 11px Material Symbols Rounded icon {@link Component}. */
    public static Component iconComponent(String glyph) {
        return Component.literal(glyph).withStyle(ICONS_STYLE);
    }

    /** Creates a cached 20px Material Symbols Rounded icon {@link Component}. */
    public static Component iconLgComponent(String glyph) {
        return Component.literal(glyph).withStyle(ICONS_LG_STYLE);
    }

    /** Allocation-free rounded solid fill in exact physical pixels. */
    public static void fillRoundedRect(GuiGraphicsExtractor ctx, float x, float y, float w, float h,
                                       float radiusLogical, int argb) {
        roundedFill(ctx, x, y, w, h, radiusLogical, argb);
    }

    /** Allocation-free 1px logical (or crisp physical) rounded hairline outline. */
    public static void drawRoundedOutline(GuiGraphicsExtractor ctx, float x, float y, float w, float h,
                                          float radiusLogical, int argb) {
        if ((argb >>> 24) == 0 || w <= 0 || h <= 0) {
            return;
        }
        float gui = guiScale();
        float s = activeScale(ctx, gui);
        float tx = activeTx(ctx, gui);
        float ty = activeTy(ctx, gui);
        int rx = pxAt(x, tx, s);
        int ry = pxAt(y, ty, s);
        int rw = Math.max(2, pxAt(x + w, tx, s) - rx);
        int rh = Math.max(2, pxAt(y + h, ty, s) - ry);
        int r = Math.max(1, Math.min(px(radiusLogical, s), Math.min(rw / 2, rh / 2)));
        int stroke = hairStroke(s);
        enterPhysical(ctx, gui);
        drawGradientRingPhysical(ctx, rx, ry, rw, rh, r, Math.min(stroke, r), argb, argb);
        ctx.pose().popMatrix();
    }

    /** Convenience helper for a rounded smoked-obsidian surface with hairline outline and optional bottom footer strip. */
    public static void card(GuiGraphicsExtractor ctx, float x, float y, float w, float h,
                            float radiusLogical, int fillArgb, int borderArgb) {
        hudGlassCustom(ctx, x, y, w, h, radiusLogical, fillArgb, borderArgb, borderArgb);
    }

    // ------------------------------------------------------------------
    // Calibrated optical vertical centering helpers (zero magic offsets)
    // ------------------------------------------------------------------

    public static float iconCenterY(float boxY, float boxH) {
        return boxY + (boxH - ICON_H_SPAN) * 0.5f;
    }

    public static float iconCenterY(float boxY, float boxH, float scale) {
        return boxY + (boxH - ICON_H_SPAN * scale) * 0.5f;
    }

    public static float iconLgCenterY(float boxY, float boxH) {
        return boxY + (boxH - ICON_LG_H_SPAN) * 0.5f;
    }

    public static float uiCenterY(float boxY, float boxH) {
        return boxY + (boxH - UI_H_SPAN) * 0.5f;
    }

    public static float uiCenterY(float boxY, float boxH, float scale) {
        return boxY + (boxH - UI_H_SPAN * scale) * 0.5f;
    }

    public static float uiSmallCenterY(float boxY, float boxH) {
        return boxY + (boxH - UI_SMALL_H_SPAN) * 0.5f;
    }

    /** Draws a pre-cached large (20px) Material Symbols icon optically centered inside a logical box. */
    public static void iconLgCentered(GuiGraphicsExtractor ctx, Component cachedGlyph, int cachedWidth,
                                      int boxX, int boxY, int boxW, int boxH, int color) {
        if (cachedGlyph == null) {
            return;
        }
        ctx.text(Minecraft.getInstance().font, cachedGlyph,
                boxX + (boxW - cachedWidth) / 2, Math.round(iconLgCenterY(boxY, boxH)), color, false);
    }

    /** Draws the bespoke crisp monochrome keyboard icon downsampled 1:1 in physical pixels. */
    public static void drawKeyboardIcon(GuiGraphicsExtractor ctx, int boxX, int boxY, int boxW, int boxH,
                                        int size, int argb) {
        if ((argb >>> 24) == 0 || size <= 0) {
            return;
        }
        if (JayverLogoCache.drawCentered(ctx, ICON_KEYBOARD_TEX, boxX, boxY, boxW, boxH, size, argb)) {
            return;
        }
        int ix = boxX + (boxW - size) / 2;
        int iy = boxY + (boxH - size) / 2;
        ctx.blit(RenderPipelines.GUI_TEXTURED, ICON_KEYBOARD_TEX, ix, iy, 0F, 0F,
                size, size, ICON_KEYBOARD_TEX_PX, ICON_KEYBOARD_TEX_PX,
                ICON_KEYBOARD_TEX_PX, ICON_KEYBOARD_TEX_PX, argb);
    }

    /** Subtle top gradient fade mask inside a scrolling obsidian viewport. */
    public static void scrollFadeTop(GuiGraphicsExtractor ctx, int x, int y, int w, int h, int baseRgb, float alpha) {
        int a = Math.round(Math.max(0.0f, Math.min(1.0f, alpha)) * 255.0f);
        if (a <= 2 || h <= 0 || w <= 0) {
            return;
        }
        ctx.fillGradient(x, y, x + w, y + h, (a << 24) | (baseRgb & 0x00FFFFFF), baseRgb & 0x00FFFFFF);
    }

    /** Subtle bottom gradient fade mask inside a scrolling obsidian viewport. */
    public static void scrollFadeBottom(GuiGraphicsExtractor ctx, int x, int y, int w, int h, int baseRgb, float alpha) {
        int a = Math.round(Math.max(0.0f, Math.min(1.0f, alpha)) * 255.0f);
        if (a <= 2 || h <= 0 || w <= 0) {
            return;
        }
        ctx.fillGradient(x, y, x + w, y + h, baseRgb & 0x00FFFFFF, (a << 24) | (baseRgb & 0x00FFFFFF));
    }

    /**
     * High-contrast animated pill toggle switch built with {@link #roundedFill}
     * and {@link #roundedGradientBorder} so corners stay razor-sharp in physical pixels.
     *
     * <p>OFF state uses a recessed obsidian track with muted knob; ON state uses
     * a crisp luminous emerald track with a bright white knob and soft drop shadow.</p>
     *
     * @param progress animated knob position in {@code [0, 1]} ({@code 0} = OFF, {@code 1} = ON)
     * @param hoverT   hover interpolation in {@code [0, 1]}
     * @param locked   true when restricted by FairPlay server rules
     */
    public static void toggleSwitch(GuiGraphicsExtractor ctx, float x, float y, float w, float h,
                                    float progress, float hoverT, boolean locked) {
        if (w <= 2.0f || h <= 2.0f) {
            return;
        }
        float t = Math.max(0.0f, Math.min(1.0f, progress));
        float ht = Math.max(0.0f, Math.min(1.0f, hoverT));
        float radius = h * 0.5f;

        int trackFill;
        int topBorder;
        int botBorder;
        int knobColor;
        if (locked) {
            trackFill = 0x38FBBF24;
            topBorder = 0x8AFBBF24;
            botBorder = 0x44FBBF24;
            knobColor = 0xFFFBBF24;
        } else {
            int offTrack = Ease.lerpColor(0xFF141820, 0xFF1F2531, ht);
            int onTrack = Ease.lerpColor(0xFF28B37C, 0xFF34D399, ht);
            trackFill = Ease.lerpColor(offTrack, onTrack, t);

            int offTop = Ease.lerpColor(0x2AFFFFFF, 0x46FFFFFF, ht);
            int onTop = Ease.lerpColor(0x5CE0FFF2, 0x88FFFFFF, ht);
            topBorder = Ease.lerpColor(offTop, onTop, t);

            int offBot = Ease.lerpColor(0x10FFFFFF, 0x20FFFFFF, ht);
            int onBot = Ease.lerpColor(0x30106044, 0x40106044, t);
            botBorder = Ease.lerpColor(offBot, onBot, t);

            int offKnob = Ease.lerpColor(0xFF838C9C, 0xFFB5BECC, ht);
            int onKnob = Ease.lerpColor(0xFFF6F9FB, 0xFFFFFFFF, ht);
            knobColor = Ease.lerpColor(offKnob, onKnob, t);
        }

        roundedFill(ctx, x, y, w, h, radius, trackFill);
        roundedGradientBorder(ctx, x, y, w, h, radius, 1, topBorder, botBorder);

        float knob = Math.max(3.0f, h - 4.0f);
        float knobX = x + 2.0f + (w - knob - 4.0f) * t;
        float knobY = y + 2.0f;
        // Soft subtle drop shadow beneath knob for crisp tactile depth.
        roundedFill(ctx, knobX, knobY + 0.75f, knob, knob, knob * 0.5f, 0x48000000);
        roundedFill(ctx, knobX, knobY, knob, knob, knob * 0.5f, knobColor);
        roundedGradientBorder(ctx, knobX, knobY, knob, knob, knob * 0.5f, 1, 0x55FFFFFF, 0x0CFFFFFF);
    }

    /** Clears the cached resource-presence map for custom PNG icons (call on reload / screen open). */
    public static void clearIconCache() {
        ICON_TEX_CACHE.clear();
        lastIconRm = null;
    }

    /**
     * Renders a bespoke monochrome duotone icon PNG centered in the given box.
     * Selects {@code <id>.png} (120×120) when active scale &gt; 1.25, or
     * {@code <id>_1x.png} (60×60) on smaller scales, falling back to whichever
     * resolution exists. Returns {@code false} when no PNG is present so callers
     * can draw a glyph fallback.
     */
    public static boolean drawCustomIcon(GuiGraphicsExtractor ctx, String iconId,
                                         int boxX, int boxY, int boxW, int boxH,
                                         int size, int argb) {
        if (iconId == null || iconId.isEmpty() || size <= 0 || (argb >>> 24) == 0) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) {
            return false;
        }
        ResourceManager rm = mc.getResourceManager();
        if (rm == null) {
            return false;
        }
        if (rm != lastIconRm) {
            ICON_TEX_CACHE.clear();
            lastIconRm = rm;
        }
        IconEntry entry = ICON_TEX_CACHE.get(iconId);
        if (entry == null) {
            Identifier hiId = Identifier.fromNamespaceAndPath("jayver", "textures/gui/icons/" + iconId + ".png");
            Identifier loId = Identifier.fromNamespaceAndPath("jayver", "textures/gui/icons/" + iconId + "_1x.png");
            boolean hasHi = rm.getResource(hiId).isPresent();
            boolean hasLo = rm.getResource(loId).isPresent();
            entry = new IconEntry(hiId, loId, hasHi, hasLo);
            ICON_TEX_CACHE.put(iconId, entry);
        }
        if (!entry.hasHi && !entry.hasLo) {
            return false;
        }
        boolean preferHi = activeScale(ctx, guiScale()) > 1.25f;
        boolean useHi = (preferHi && entry.hasHi) || !entry.hasLo;
        Identifier tex = useHi ? entry.hiId : entry.loId;
        if (JayverLogoCache.drawCentered(ctx, entry.hasHi ? entry.hiId : tex, boxX, boxY, boxW, boxH, size, argb)) {
            return true;
        }
        int texDim = useHi ? ICON_HI_PX : ICON_LO_PX;
        int ix = boxX + (boxW - size) / 2;
        int iy = boxY + (boxH - size) / 2;
        ctx.blit(RenderPipelines.GUI_TEXTURED, tex, ix, iy, 0F, 0F,
                size, size, texDim, texDim, texDim, texDim, argb);
        return true;
    }

    public static float guiScale() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null) {
            return 1.0f;
        }
        return (float) Math.max(1.0, mc.getWindow().getGuiScale());
    }

    /** Executes drawing inside exact physical framebuffer pixel coordinates. */
    public static void pixelSpace(GuiGraphicsExtractor ctx, Runnable draw) {
        float scale = guiScale();
        var m = ctx.pose();
        m.pushMatrix();
        m.scale(1.0f / scale, 1.0f / scale);
        try {
            draw.run();
        } finally {
            m.popMatrix();
        }
    }

    static float activeScale(GuiGraphicsExtractor ctx, float gui) {
        return Math.max(0.01f, ctx.pose().m00() * gui);
    }

    static float activeTx(GuiGraphicsExtractor ctx, float gui) {
        return ctx.pose().m20() * gui;
    }

    static float activeTy(GuiGraphicsExtractor ctx, float gui) {
        return ctx.pose().m21() * gui;
    }

    private static int px(float logical, float scale) {
        return Math.round(logical * scale);
    }

    private static int pxAt(float logical, float originPx, float scale) {
        return Math.round(originPx + logical * scale);
    }

    private static int hairStroke(float scale) {
        return scale >= 1.85f ? 2 : 1;
    }

    static void enterPhysical(GuiGraphicsExtractor ctx, float gui) {
        var m = ctx.pose();
        m.pushMatrix();
        m.identity();
        m.scale(1.0f / gui, 1.0f / gui);
    }

    /** Soft 9-slice drop shadow rendered in exact physical pixels. */
    public static void shadow(GuiGraphicsExtractor ctx, float x, float y, float w, float h,
                              float radiusLogical, float spreadLogical, int argb) {
        if ((argb >>> 24) == 0 || w <= 0 || h <= 0) {
            return;
        }
        float gui = guiScale();
        float s = activeScale(ctx, gui);
        float tx = activeTx(ctx, gui);
        float ty = activeTy(ctx, gui);
        int sp = Math.max(1, px(spreadLogical, s));
        int r = Math.max(1, px(radiusLogical, s));
        int bx = pxAt(x, tx, s);
        int by = pxAt(y, ty, s);
        int bw = Math.max(2, pxAt(x + w, tx, s) - bx);
        int bh = Math.max(2, pxAt(y + h, ty, s) - by);
        int sx = bx - sp;
        int sy = by - sp;
        int sw = bw + sp * 2;
        int sh = bh + sp * 2;
        int corner = Math.min(r + sp, Math.min(sw / 2, sh / 2));
        Identifier tex = shadowTex(r, sp);
        int texSize = (r + sp) * 2 + 2;
        enterPhysical(ctx, gui);
        blit9Slice(ctx, tex, texSize, r + sp, corner, sx, sy, sw, sh, argb);
        ctx.pose().popMatrix();
    }

    /** Anti-aliased rounded fill rendered in exact physical pixels. */
    public static void roundedFill(GuiGraphicsExtractor ctx, float x, float y, float w, float h,
                                   float radiusLogical, int argb) {
        if ((argb >>> 24) == 0 || w <= 0 || h <= 0) {
            return;
        }
        float gui = guiScale();
        float s = activeScale(ctx, gui);
        float tx = activeTx(ctx, gui);
        float ty = activeTy(ctx, gui);
        int rx = pxAt(x, tx, s);
        int ry = pxAt(y, ty, s);
        int rw = Math.max(1, pxAt(x + w, tx, s) - rx);
        int rh = Math.max(1, pxAt(y + h, ty, s) - ry);
        int r = Math.max(0, Math.min(px(radiusLogical, s), Math.min(rw / 2, rh / 2)));
        enterPhysical(ctx, gui);
        drawFilledPhysical(ctx, rx, ry, rw, rh, r, argb);
        ctx.pose().popMatrix();
    }

    /** Anti-aliased rounded border with top-to-bottom vertical gradient in exact physical pixels. */
    public static void roundedGradientBorder(GuiGraphicsExtractor ctx, float x, float y, float w, float h,
                                             float radiusLogical, int strokePx, int topArgb, int bottomArgb) {
        if (strokePx <= 0 || w <= 0 || h <= 0) {
            return;
        }
        float gui = guiScale();
        float s = activeScale(ctx, gui);
        float tx = activeTx(ctx, gui);
        float ty = activeTy(ctx, gui);
        int rx = pxAt(x, tx, s);
        int ry = pxAt(y, ty, s);
        int rw = Math.max(2, pxAt(x + w, tx, s) - rx);
        int rh = Math.max(2, pxAt(y + h, ty, s) - ry);
        int r = Math.max(1, Math.min(px(radiusLogical, s), Math.min(rw / 2, rh / 2)));
        int st = Math.max(1, Math.min(strokePx, r));
        enterPhysical(ctx, gui);
        drawGradientRingPhysical(ctx, rx, ry, rw, rh, r, st, topArgb, bottomArgb);
        ctx.pose().popMatrix();
    }

    /**
     * Unified modern smoked-glass HUD surface shared across all HUD widgets in
     * {@code PILL} mode (consistent radius, subtle hairline border, configurable opacity).
     */
    public static void hudGlass(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float opacity) {
        float clamped = Math.max(0.10f, Math.min(0.95f, opacity));
        int fillA = Math.round(clamped * 255.0f);
        int topBorderA = Math.round(Math.min(0.32f, clamped * 0.30f) * 255.0f);
        int botBorderA = Math.round(Math.min(0.14f, clamped * 0.12f) * 255.0f);
        hudGlassCustom(ctx, x, y, w, h, HUD_GLASS_RADIUS_LOGICAL,
                (fillA << 24) | 0x0C0F15,
                (topBorderA << 24) | 0xFFFFFF,
                (botBorderA << 24) | 0xFFFFFF);
    }

    /** Custom-tinted rounded smoked-glass surface rendered in exact physical pixels. */
    public static void hudGlassCustom(GuiGraphicsExtractor ctx, float x, float y, float w, float h,
                                      float radiusLogical, int fillArgb, int topBorderArgb, int botBorderArgb) {
        if (w <= 0 || h <= 0) {
            return;
        }
        float gui = guiScale();
        float s = activeScale(ctx, gui);
        float tx = activeTx(ctx, gui);
        float ty = activeTy(ctx, gui);
        int rx = pxAt(x, tx, s);
        int ry = pxAt(y, ty, s);
        int rw = Math.max(2, pxAt(x + w, tx, s) - rx);
        int rh = Math.max(2, pxAt(y + h, ty, s) - ry);
        int r = Math.max(1, Math.min(px(radiusLogical, s), Math.min(rw / 2, rh / 2)));
        int stroke = hairStroke(s);
        enterPhysical(ctx, gui);
        if ((fillArgb >>> 24) != 0) {
            drawFilledPhysical(ctx, rx, ry, rw, rh, r, fillArgb);
        }
        if ((topBorderArgb >>> 24) != 0 || (botBorderArgb >>> 24) != 0) {
            drawGradientRingPhysical(ctx, rx, ry, rw, rh, r, stroke, topBorderArgb, botBorderArgb);
        }
        ctx.pose().popMatrix();
    }

    /**
     * Layered tactile quiet-luxury button using a <b>fixed</b> shadow spread per
     * radius/GUI-scale (animates only shadow alpha and 1px Y-offset so clicks
     * never rasterize or upload textures on the render thread).
     */
    public static void tactileButton(GuiGraphicsExtractor ctx, float x, float y, float w, float h,
                                     float radiusLogical, float hoverT, float pressT) {
        tactileButton(ctx, x, y, w, h, radiusLogical, hoverT, pressT, 1.0f);
    }

    public static final float BUTTON_HOVER_SCALE_DELTA = 0.014f; // 1.0 -> 1.014 subtle hover bloom
    public static final float BUTTON_PRESS_SCALE_DELTA = 0.028f; // 1.0 -> 0.972
    public static final float BUTTON_PRESS_Y_LOGICAL = 1.25f;

    /** Plays vanilla UI button click audio safely across all Jayver screens. */
    public static void playClick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.getSoundManager() != null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        }
    }

    /**
     * Applies matching physical inward scale ({@code 1.0 -> 0.972}) and subtle
     * Y-depress so button icons and text move in lockstep with {@link #tactileButton}.
     */
    public static void pushPressTransform(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float pressT) {
        float pt = Math.max(0.0f, Math.min(1.0f, pressT));
        var m = ctx.pose();
        m.pushMatrix();
        if (pt > 0.002f) {
            float ps = 1.0f - BUTTON_PRESS_SCALE_DELTA * pt;
            float cx = x + w * 0.5f;
            float cy = y + h * 0.5f;
            m.translate(cx, cy + BUTTON_PRESS_Y_LOGICAL * pt);
            m.scale(ps, ps);
            m.translate(-cx, -cy);
        }
    }

    public static void popPressTransform(GuiGraphicsExtractor ctx) {
        ctx.pose().popMatrix();
    }

    /** {@link #tactileButton} with overall {@code alphaMul} for screen open fade-in. */
    public static void tactileButton(GuiGraphicsExtractor ctx, float x, float y, float w, float h,
                                     float radiusLogical, float hoverT, float pressT, float alphaMul) {
        float am = Math.max(0.0f, Math.min(1.0f, alphaMul));
        if (am <= 0.004f) {
            return;
        }
        float gui = guiScale();
        float scale = activeScale(ctx, gui);
        float tx = activeTx(ctx, gui);
        float ty = activeTy(ctx, gui);
        float ht = Math.max(0.0f, Math.min(1.0f, hoverT));
        float pt = Math.max(0.0f, Math.min(1.0f, pressT));

        int baseRx = pxAt(x, tx, scale);
        int baseRy = pxAt(y, ty, scale);
        int baseRw = Math.max(4, pxAt(x + w, tx, scale) - baseRx);
        int baseRh = Math.max(4, pxAt(y + h, ty, scale) - baseRy);

        // Subtle outward hover bloom + crisp physical press-down (inward scale + Y-depress).
        float hoverScale = 1.0f + BUTTON_HOVER_SCALE_DELTA * ht * (1.0f - pt);
        float activeBtnScale = hoverScale - BUTTON_PRESS_SCALE_DELTA * pt;
        int rw = Math.max(4, Math.round(baseRw * activeBtnScale));
        int rh = Math.max(4, Math.round(baseRh * activeBtnScale));
        int rx = baseRx + (baseRw - rw) / 2;
        int ry = baseRy + (baseRh - rh) / 2 + Math.round(BUTTON_PRESS_Y_LOGICAL * pt * scale);
        int r = Math.max(2, Math.min(px(radiusLogical, scale), Math.min(rw / 2, rh / 2)));
        int stroke = hairStroke(scale);

        int shadowAlpha = Math.round((82 + ht * 48 - pt * 48) * am);
        // Fixed spread per radius/scale: zero mid-hover/click NativeImage uploads.
        int sp = Math.max(2, px(BUTTON_SHADOW_SPREAD_LOGICAL, scale));
        int fill = Ease.lerpColor(0xBC0C0F15, 0xE6222C3E, ht);
        fill = Ease.lerpColor(fill, 0xF2090C12, pt);
        fill = scaleAlpha(fill, am);

        // Crisp Minecraft-style bright white hover outline smoothly interpolated by hoverT.
        int topBorder = Ease.lerpColor(0x32FFFFFF, 0xF4FFFFFF, ht);
        topBorder = Ease.lerpColor(topBorder, 0x4CFFFFFF, pt);
        topBorder = scaleAlpha(topBorder, am);
        int botBorder = Ease.lerpColor(0x14FFFFFF, 0xCCFFFFFF, ht);
        botBorder = Ease.lerpColor(botBorder, 0x2CFFFFFF, pt);
        botBorder = scaleAlpha(botBorder, am);

        enterPhysical(ctx, gui);

        // 1. Soft 9-slice drop shadow (lifts subtly on hover, sinks and dims cleanly on press).
        int syOff = Math.max(0, Math.round((1.5f + ht * 1.15f - pt * 1.75f) * scale));
        if (shadowAlpha > 0) {
            blit9Slice(ctx, shadowTex(r, sp), (r + sp) * 2 + 2, r + sp,
                    Math.min(r + sp, Math.min((rw + sp * 2) / 2, (rh + sp * 2) / 2)),
                    rx - sp, ry - sp + syOff, rw + sp * 2, rh + sp * 2, shadowAlpha << 24);
        }

        // 2. Anti-aliased rounded fill (consolidated 3-rect interior + 4 corners).
        drawFilledPhysical(ctx, rx, ry, rw, rh, r, fill);

        // 3. Outer crisp white hover focus halo (cached ringDisc per radius/stroke).
        if (ht > 0.02f) {
            float haloFactor = ht * (1.0f - 0.65f * pt) * am;
            int haloTopA = Math.round(78.0f * haloFactor);
            int haloBotA = Math.round(48.0f * haloFactor);
            if (haloTopA > 1) {
                drawGradientRingPhysical(ctx, rx - stroke, ry - stroke, rw + stroke * 2, rh + stroke * 2,
                        r + stroke, stroke, (haloTopA << 24) | 0x00FFFFFF, (haloBotA << 24) | 0x00FFFFFF);
            }
        }

        // 4. Crisp gradient border + lit top inner specular sheen (brightens on hover, dims on press).
        int sheenAlpha = Math.round((18 + ht * 74) * (1.0f - 0.72f * pt) * am);
        drawGradientRingPhysical(ctx, rx, ry, rw, rh, r, stroke, topBorder, botBorder);
        int sheenW = rw - r * 2;
        int sheenH = Math.max(1, stroke);
        if (sheenW > 2 && sheenAlpha > 0) {
            ctx.fill(rx + r, ry + stroke, rx + r + sheenW, ry + stroke + sheenH, (sheenAlpha << 24) | 0x00FFFFFF);
        }

        ctx.pose().popMatrix();
    }

    /** Elevated matte obsidian rounded panel with fixed-spread soft drop shadow and gradient hairline border. */
    public static void tactilePanel(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float radiusLogical) {
        float gui = guiScale();
        float scale = activeScale(ctx, gui);
        float tx = activeTx(ctx, gui);
        float ty = activeTy(ctx, gui);
        int rx = pxAt(x, tx, scale);
        int ry = pxAt(y, ty, scale);
        int rw = Math.max(6, pxAt(x + w, tx, scale) - rx);
        int rh = Math.max(6, pxAt(y + h, ty, scale) - ry);
        int r = Math.max(3, Math.min(px(radiusLogical, scale), Math.min(rw / 2, rh / 2)));
        int sp = Math.max(4, px(PANEL_SHADOW_SPREAD_LOGICAL, scale));
        int stroke = hairStroke(scale);

        enterPhysical(ctx, gui);
        blit9Slice(ctx, shadowTex(r, sp), (r + sp) * 2 + 2, r + sp,
                Math.min(r + sp, Math.min((rw + sp * 2) / 2, (rh + sp * 2) / 2)),
                rx - sp, ry - sp + Math.round(scale * 2), rw + sp * 2, rh + sp * 2, 0x6E000000);
        drawFilledPhysical(ctx, rx, ry, rw, rh, r, 0xEA0C0E13);
        drawGradientRingPhysical(ctx, rx, ry, rw, rh, r, stroke, 0x33FFFFFF, 0x12FFFFFF);
        ctx.pose().popMatrix();
    }

    private static int scaleAlpha(int argb, float mul) {
        int a = Math.round(((argb >>> 24) & 0xFF) * mul);
        return (Math.max(0, Math.min(255, a)) << 24) | (argb & 0x00FFFFFF);
    }

    /** Draws a pre-cached Material Symbols Rounded {@link Component} with zero allocations. */
    public static void icon(GuiGraphicsExtractor ctx, Component cachedGlyph, int x, int y, int color) {
        if (cachedGlyph == null) {
            return;
        }
        ctx.text(Minecraft.getInstance().font, cachedGlyph, x, y, color, false);
    }

    /** Draws a crisp Material Symbols Rounded vector icon glyph at logical coordinates. */
    public static void icon(GuiGraphicsExtractor ctx, String glyph, int x, int y, int color) {
        if (glyph == null || glyph.isEmpty()) {
            return;
        }
        ctx.text(Minecraft.getInstance().font, Component.literal(glyph).withStyle(ICONS_STYLE), x, y, color, false);
    }

    /** Draws a pre-cached Material Symbols Rounded icon centered in a logical box (zero allocations). */
    public static void iconCentered(GuiGraphicsExtractor ctx, Component cachedGlyph, int cachedWidth,
                                    int boxX, int boxY, int boxW, int boxH, int color) {
        if (cachedGlyph == null) {
            return;
        }
        ctx.text(Minecraft.getInstance().font, cachedGlyph,
                boxX + (boxW - cachedWidth) / 2, Math.round(iconCenterY(boxY, boxH)), color, false);
    }

    /** Draws a Material Symbols Rounded icon centered inside a logical square of {@code size}. */
    public static void iconCentered(GuiGraphicsExtractor ctx, String glyph, int boxX, int boxY, int boxW, int boxH, int color) {
        Font font = Minecraft.getInstance().font;
        Component comp = Component.literal(glyph).withStyle(ICONS_STYLE);
        int gw = font.width(comp);
        ctx.text(font, comp, boxX + (boxW - gw) / 2, Math.round(iconCenterY(boxY, boxH)), color, false);
    }

    // ------------------------------------------------------------------
    // Jayver V2 DisplaySpace primitives (two-tone cards, specular edges, scaled text)
    // ------------------------------------------------------------------

    public static void twoToneCard(GuiGraphicsExtractor ctx, float x, float y, float w, float h,
                                   float footerH, float radiusLogical,
                                   int topFillArgb, int footerFillArgb,
                                   int borderArgb, int topSpecularArgb) {
        if (w <= 0 || h <= 0) {
            return;
        }
        float gui = guiScale();
        float s = activeScale(ctx, gui);
        float tx = activeTx(ctx, gui);
        float ty = activeTy(ctx, gui);
        int rx = pxAt(x, tx, s);
        int ry = pxAt(y, ty, s);
        int rw = Math.max(4, pxAt(x + w, tx, s) - rx);
        int rh = Math.max(4, pxAt(y + h, ty, s) - ry);
        int r = Math.max(1, Math.min(px(radiusLogical, s), Math.min(rw / 2, rh / 2)));
        int fh = Math.max(r + 1, Math.min(rh - r - 1, px(footerH, s)));
        int splitY = ry + rh - fh;
        int stroke = hairStroke(s);

        enterPhysical(ctx, gui);
        drawFilledPhysical(ctx, rx, ry, rw, rh, r, topFillArgb);

        if ((footerFillArgb >>> 24) != 0) {
            Identifier disc = fillDisc(r);
            int tex = r * 2;
            int topStripH = fh - r;
            if (topStripH > 0) {
                ctx.fill(rx, splitY, rx + rw, splitY + topStripH, footerFillArgb);
            }
            ctx.blit(RenderPipelines.GUI_TEXTURED, disc, rx, ry + rh - r, 0F, (float) r, r, r, r, r, tex, tex, footerFillArgb);
            ctx.blit(RenderPipelines.GUI_TEXTURED, disc, rx + rw - r, ry + rh - r, (float) r, (float) r, r, r, r, r, tex, tex, footerFillArgb);
            if (rw - 2 * r > 0) {
                ctx.fill(rx + r, ry + rh - r, rx + rw - r, ry + rh, footerFillArgb);
            }
        }

        ctx.fill(rx + stroke, splitY, rx + rw - stroke, splitY + 1, 0x12FFFFFF);
        if ((borderArgb >>> 24) != 0) {
            drawGradientRingPhysical(ctx, rx, ry, rw, rh, r, stroke, borderArgb, borderArgb);
        }
        if ((topSpecularArgb >>> 24) != 0 && rw > r * 2 + 2) {
            ctx.fill(rx + r, ry + stroke, rx + rw - r, ry + stroke + 1, topSpecularArgb);
        }
        ctx.pose().popMatrix();
    }

    public static void topSpecular(GuiGraphicsExtractor ctx, float x, float y, float w,
                                   float radiusLogical, int argb) {
        if ((argb >>> 24) == 0 || w <= 0) {
            return;
        }
        float gui = guiScale();
        float s = activeScale(ctx, gui);
        float tx = activeTx(ctx, gui);
        float ty = activeTy(ctx, gui);
        int rx = pxAt(x, tx, s);
        int ry = pxAt(y, ty, s);
        int rw = Math.max(2, pxAt(x + w, tx, s) - rx);
        int r = Math.max(1, Math.min(px(radiusLogical, s), rw / 2));
        int stroke = hairStroke(s);
        if (rw <= r * 2 + 2) {
            return;
        }
        enterPhysical(ctx, gui);
        ctx.fill(rx + r, ry + stroke, rx + rw - r, ry + stroke + 1, argb);
        ctx.pose().popMatrix();
    }

    public static void text(GuiGraphicsExtractor ctx, Font font, Component comp,
                            float x, float y, float textScale, int color) {
        if (comp == null || (color >>> 24) == 0) {
            return;
        }
        var m = ctx.pose();
        m.pushMatrix();
        m.translate(x, y);
        m.scale(textScale, textScale);
        ctx.text(font, comp, 0, 0, color, false);
        m.popMatrix();
    }

    public static void iconScaledCentered(GuiGraphicsExtractor ctx, Component cachedGlyph,
                                          float boxX, float boxY, float boxW, float boxH,
                                          float iconScale, boolean largeFont, int color) {
        if (cachedGlyph == null || (color >>> 24) == 0) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        float gw = font.width(cachedGlyph) * iconScale;
        float gx = boxX + (boxW - gw) * 0.5f;
        float gy = largeFont
                ? (boxY + (boxH + 6.0f * iconScale) * 0.5f)
                : iconCenterY(boxY, boxH, iconScale);
        text(ctx, font, cachedGlyph, gx, gy, iconScale, color);
    }

    // ------------------------------------------------------------------
    // Physical-pixel SDF drawing helpers
    // ------------------------------------------------------------------

    private static void drawFilledPhysical(GuiGraphicsExtractor ctx, int x, int y, int w, int h, int r, int argb) {
        if (r <= 0) {
            ctx.fill(x, y, x + w, y + h, argb);
            return;
        }
        Identifier disc = fillDisc(r);
        int tex = r * 2;
        int innerW = w - 2 * r;
        int innerH = h - 2 * r;
        // 4 exact corner quadrants (zero overlap).
        ctx.blit(RenderPipelines.GUI_TEXTURED, disc, x, y, 0F, 0F, r, r, r, r, tex, tex, argb);
        ctx.blit(RenderPipelines.GUI_TEXTURED, disc, x + w - r, y, (float) r, 0F, r, r, r, r, tex, tex, argb);
        ctx.blit(RenderPipelines.GUI_TEXTURED, disc, x, y + h - r, 0F, (float) r, r, r, r, r, tex, tex, argb);
        ctx.blit(RenderPipelines.GUI_TEXTURED, disc, x + w - r, y + h - r, (float) r, (float) r, r, r, r, r, tex, tex, argb);
        // Consolidated 3 mutually exclusive interior fills (fewer draw calls than 5 separate rects).
        if (innerW > 0) {
            ctx.fill(x + r, y, x + w - r, y + h, argb);
        }
        if (innerH > 0) {
            ctx.fill(x, y + r, x + r, y + h - r, argb);
            ctx.fill(x + w - r, y + r, x + w, y + h - r, argb);
        }
    }

    private static void drawGradientRingPhysical(GuiGraphicsExtractor ctx, int x, int y, int w, int h,
                                                 int r, int stroke, int topArgb, int botArgb) {
        Identifier ring = ringDisc(r, stroke);
        int tex = r * 2;
        int innerW = w - 2 * r;
        int innerH = h - 2 * r;
        // 8 mutually exclusive tiles — zero overlap.
        ctx.blit(RenderPipelines.GUI_TEXTURED, ring, x, y, 0F, 0F, r, r, r, r, tex, tex, topArgb);
        ctx.blit(RenderPipelines.GUI_TEXTURED, ring, x + w - r, y, (float) r, 0F, r, r, r, r, tex, tex, topArgb);
        ctx.blit(RenderPipelines.GUI_TEXTURED, ring, x, y + h - r, 0F, (float) r, r, r, r, r, tex, tex, botArgb);
        ctx.blit(RenderPipelines.GUI_TEXTURED, ring, x + w - r, y + h - r, (float) r, (float) r, r, r, r, r, tex, tex, botArgb);
        if (innerW > 0) {
            ctx.fill(x + r, y, x + w - r, y + stroke, topArgb);
            ctx.fill(x + r, y + h - stroke, x + w - r, y + h, botArgb);
        }
        if (innerH > 0) {
            ctx.fillGradient(x, y + r, x + stroke, y + h - r, topArgb, botArgb);
            ctx.fillGradient(x + w - stroke, y + r, x + w, y + h - r, topArgb, botArgb);
        }
    }

    private static void blit9Slice(GuiGraphicsExtractor ctx, Identifier tex, int texSize, int sc, int c,
                                   int x, int y, int w, int h, int argb) {
        int e = texSize - 2 * sc;
        int ex = w - 2 * c;
        int ey = h - 2 * c;
        ctx.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0F, 0F, c, c, sc, sc, texSize, texSize, argb);
        ctx.blit(RenderPipelines.GUI_TEXTURED, tex, x + w - c, y, (float) (texSize - sc), 0F, c, c, sc, sc, texSize, texSize, argb);
        ctx.blit(RenderPipelines.GUI_TEXTURED, tex, x, y + h - c, 0F, (float) (texSize - sc), c, c, sc, sc, texSize, texSize, argb);
        ctx.blit(RenderPipelines.GUI_TEXTURED, tex, x + w - c, y + h - c, (float) (texSize - sc), (float) (texSize - sc), c, c, sc, sc, texSize, texSize, argb);
        if (e > 0) {
            if (ex > 0) {
                ctx.blit(RenderPipelines.GUI_TEXTURED, tex, x + c, y, (float) sc, 0F, ex, c, e, sc, texSize, texSize, argb);
                ctx.blit(RenderPipelines.GUI_TEXTURED, tex, x + c, y + h - c, (float) sc, (float) (texSize - sc), ex, c, e, sc, texSize, texSize, argb);
            }
            if (ey > 0) {
                ctx.blit(RenderPipelines.GUI_TEXTURED, tex, x, y + c, 0F, (float) sc, c, ey, sc, e, texSize, texSize, argb);
                ctx.blit(RenderPipelines.GUI_TEXTURED, tex, x + w - c, y + c, (float) (texSize - sc), (float) sc, c, ey, sc, e, texSize, texSize, argb);
            }
            if (ex > 0 && ey > 0) {
                ctx.blit(RenderPipelines.GUI_TEXTURED, tex, x + c, y + c, (float) sc, (float) sc, ex, ey, e, e, texSize, texSize, argb);
            }
        }
    }

    // ------------------------------------------------------------------
    // Runtime NativeImage SDF generators (blur=false, clamp=true)
    // ------------------------------------------------------------------

    private static Identifier fillDisc(int r) {
        long key = r;
        Identifier existing = FILL_CACHE.get(key);
        if (existing != null) return existing;
        int size = r * 2;
        NativeImage img = new NativeImage(size, size, false);
        float center = r;
        for (int py = 0; py < size; py++) {
            float dy = (py + 0.5f) - center;
            for (int px = 0; px < size; px++) {
                float dx = (px + 0.5f) - center;
                float dist = (float) Math.hypot(dx, dy);
                float a = Math.max(0.0f, Math.min(1.0f, r + 0.5f - dist));
                img.setPixel(px, py, (Math.round(a * 255.0f) << 24) | 0x00FFFFFF);
            }
        }
        Identifier id = Identifier.fromNamespaceAndPath("jayver", "dynamic/fx_fill_" + r);
        registerNearest(id, "jayver_fx_fill_" + r, img);
        FILL_CACHE.put(key, id);
        return id;
    }

    private static Identifier ringDisc(int r, int stroke) {
        long key = (((long) r) << 16) | (stroke & 0xFFFFL);
        Identifier existing = RING_CACHE.get(key);
        if (existing != null) return existing;
        int size = r * 2;
        NativeImage img = new NativeImage(size, size, false);
        float center = r;
        float innerR = r - stroke;
        for (int py = 0; py < size; py++) {
            float dy = (py + 0.5f) - center;
            for (int px = 0; px < size; px++) {
                float dx = (px + 0.5f) - center;
                float dist = (float) Math.hypot(dx, dy);
                float outer = Math.max(0.0f, Math.min(1.0f, r - dist + 0.5f));
                float inner = Math.max(0.0f, Math.min(1.0f, dist - innerR + 0.5f));
                float a = outer * inner;
                img.setPixel(px, py, (Math.round(a * 255.0f) << 24) | 0x00FFFFFF);
            }
        }
        Identifier id = Identifier.fromNamespaceAndPath("jayver", "dynamic/fx_ring_" + r + "_" + stroke);
        registerNearest(id, "jayver_fx_ring_" + r + "_" + stroke, img);
        RING_CACHE.put(key, id);
        return id;
    }

    private static Identifier shadowTex(int r, int spread) {
        long key = (((long) r) << 16) | (spread & 0xFFFFL);
        Identifier existing = SHADOW_CACHE.get(key);
        if (existing != null) return existing;
        int pad = r + spread;
        int size = pad * 2 + 2;
        NativeImage img = new NativeImage(size, size, false);
        float minCore = pad;
        float maxCore = pad + 2;
        for (int py = 0; py < size; py++) {
            float y = py + 0.5f;
            float cy = Math.max(minCore, Math.min(maxCore, y));
            float dy = y - cy;
            for (int px = 0; px < size; px++) {
                float x = px + 0.5f;
                float cx = Math.max(minCore, Math.min(maxCore, x));
                float dx = x - cx;
                float dist = (float) Math.hypot(dx, dy);
                float outside = Math.max(0.0f, dist - r);
                float t = Math.max(0.0f, Math.min(1.0f, 1.0f - outside / Math.max(1.0f, spread)));
                float a = t * t * (3.0f - 2.0f * t); // smoothstep soft shadow falloff
                img.setPixel(px, py, (Math.round(a * 255.0f) << 24) | 0x00FFFFFF);
            }
        }
        Identifier id = Identifier.fromNamespaceAndPath("jayver", "dynamic/fx_shadow_" + r + "_" + spread);
        registerNearest(id, "jayver_fx_shadow_" + r + "_" + spread, img);
        SHADOW_CACHE.put(key, id);
        return id;
    }

    private static void registerNearest(Identifier id, String label, NativeImage img) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null) {
            mc.getTextureManager().register(id, new NearestClampedTexture(label, img));
        }
    }

    private static final class NearestClampedTexture extends DynamicTexture {
        NearestClampedTexture(String label, NativeImage image) {
            super(() -> label, image);
            this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        }
    }
}
