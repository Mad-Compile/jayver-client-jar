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
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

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

    // Verified Material Symbols Rounded codepoints bundled in material-symbols-rounded.ttf.
    public static final String ICON_SETTINGS = "\uE8B8";
    public static final String ICON_SEARCH = "\uE8B6";
    public static final String ICON_CLOSE = "\uE5CD";
    public static final String ICON_BACK = "\uE5C4";
    public static final String ICON_GRID = "\uE9B0";
    public static final String ICON_EDIT = "\uE3C9";
    public static final String ICON_LOGOUT = "\uE9BA";
    public static final String ICON_GROUP = "\uE7EF";
    public static final String ICON_VISIBILITY = "\uE8F4";
    public static final String ICON_SPEED = "\uE9E4";
    public static final String ICON_COMPASS = "\uE87A";
    public static final String ICON_CLOCK = "\uE8B5";
    public static final String ICON_CHAT = "\uE0B7";
    public static final String ICON_KEYBOARD = "\uE312";
    public static final String ICON_GAMEPAD = "\uEA28";
    public static final String ICON_TUNE = "\uE429";
    public static final String ICON_FOLDER = "\uE2C7";
    public static final String ICON_CHART = "\uE26B";
    public static final String ICON_TROPHY = "\uEA23";
    public static final String ICON_SPRINT = "\uE566";
    public static final String ICON_SHIELD = "\uE9E0";
    public static final String ICON_CROSSHAIR = "\uE55C";
    public static final String ICON_SUN = "\uE430";
    public static final String ICON_ZOOM = "\uE8FF";
    public static final String ICON_CPU = "\uE322";
    public static final String ICON_WIFI = "\uE63E";
    public static final String ICON_LAYERS = "\uE53B";
    public static final String ICON_REFRESH = "\uE5D5";

    // Compatibility aliases used by existing Title Screen / Settings Screen.
    public static final String ICON_PERSON = "\uF0D3";
    public static final String ICON_PUBLIC = "\uE80B";
    public static final String ICON_DASHBOARD = ICON_GRID;
    public static final String ICON_POWER = "\uF8C7";
    public static final String ICON_CROWN = "\uE7AF";
    public static final String ICON_IMAGE = "\uE3F4";
    public static final String ICON_CHEVRON_RIGHT = "\uE5CC";
    public static final String ICON_EXPAND_MORE = "\uE5CF";
    public static final String ICON_WARNING = "\uF083";
    public static final String ICON_CHECK = "\uE668";
    public static final String ICON_RESTART = ICON_REFRESH;
    public static final String ICON_PALETTE = "\uE40A";

    private static final float BUTTON_SHADOW_SPREAD_LOGICAL = 4.0f;
    private static final float PANEL_SHADOW_SPREAD_LOGICAL = 8.0f;
    private static final float HUD_GLASS_RADIUS_LOGICAL = 4.0f;

    private static final Map<Long, Identifier> FILL_CACHE = new HashMap<>();
    private static final Map<Long, Identifier> RING_CACHE = new HashMap<>();
    private static final Map<Long, Identifier> SHADOW_CACHE = new HashMap<>();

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
        float scale = guiScale();
        int rx = px(x, scale);
        int ry = px(y, scale);
        int rw = Math.max(2, px(w, scale));
        int rh = Math.max(2, px(h, scale));
        int r = Math.max(1, Math.min(px(radiusLogical, scale), Math.min(rw / 2, rh / 2)));
        int stroke = scale >= 3.0f ? 2 : 1;
        var m = ctx.pose();
        m.pushMatrix();
        m.scale(1.0f / scale, 1.0f / scale);
        drawGradientRingPhysical(ctx, rx, ry, rw, rh, r, Math.min(stroke, r), argb, argb);
        m.popMatrix();
    }

    /** Convenience helper for a rounded smoked-obsidian surface with hairline outline and optional bottom footer strip. */
    public static void card(GuiGraphicsExtractor ctx, float x, float y, float w, float h,
                            float radiusLogical, int fillArgb, int borderArgb) {
        hudGlassCustom(ctx, x, y, w, h, radiusLogical, fillArgb, borderArgb, borderArgb);
    }

    /** Draws a pre-cached large (20px) Material Symbols icon centered inside a logical box. */
    public static void iconLgCentered(GuiGraphicsExtractor ctx, Component cachedGlyph, int cachedWidth,
                                      int boxX, int boxY, int boxW, int boxH, int color) {
        if (cachedGlyph == null) {
            return;
        }
        ctx.text(Minecraft.getInstance().font, cachedGlyph,
                boxX + (boxW - cachedWidth) / 2, boxY + (boxH - 18) / 2, color, false);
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

    private static int px(float logical, float scale) {
        return Math.round(logical * scale);
    }

    /** Soft 9-slice drop shadow rendered in exact physical pixels. */
    public static void shadow(GuiGraphicsExtractor ctx, float x, float y, float w, float h,
                              float radiusLogical, float spreadLogical, int argb) {
        if ((argb >>> 24) == 0 || w <= 0 || h <= 0) {
            return;
        }
        float scale = guiScale();
        int sp = Math.max(1, px(spreadLogical, scale));
        int r = Math.max(1, px(radiusLogical, scale));
        int sx = px(x, scale) - sp;
        int sy = px(y, scale) - sp;
        int sw = px(w, scale) + sp * 2;
        int sh = px(h, scale) + sp * 2;
        int corner = Math.min(r + sp, Math.min(sw / 2, sh / 2));
        Identifier tex = shadowTex(r, sp);
        int texSize = (r + sp) * 2 + 2;
        var m = ctx.pose();
        m.pushMatrix();
        m.scale(1.0f / scale, 1.0f / scale);
        blit9Slice(ctx, tex, texSize, r + sp, corner, sx, sy, sw, sh, argb);
        m.popMatrix();
    }

    /** Anti-aliased rounded fill rendered in exact physical pixels. */
    public static void roundedFill(GuiGraphicsExtractor ctx, float x, float y, float w, float h,
                                   float radiusLogical, int argb) {
        if ((argb >>> 24) == 0 || w <= 0 || h <= 0) {
            return;
        }
        float scale = guiScale();
        int rx = px(x, scale);
        int ry = px(y, scale);
        int rw = Math.max(1, px(w, scale));
        int rh = Math.max(1, px(h, scale));
        int r = Math.max(0, Math.min(px(radiusLogical, scale), Math.min(rw / 2, rh / 2)));
        var m = ctx.pose();
        m.pushMatrix();
        m.scale(1.0f / scale, 1.0f / scale);
        drawFilledPhysical(ctx, rx, ry, rw, rh, r, argb);
        m.popMatrix();
    }

    /** Anti-aliased rounded border with top-to-bottom vertical gradient in exact physical pixels. */
    public static void roundedGradientBorder(GuiGraphicsExtractor ctx, float x, float y, float w, float h,
                                             float radiusLogical, int strokePx, int topArgb, int bottomArgb) {
        if (strokePx <= 0 || w <= 0 || h <= 0) {
            return;
        }
        float scale = guiScale();
        int rx = px(x, scale);
        int ry = px(y, scale);
        int rw = Math.max(2, px(w, scale));
        int rh = Math.max(2, px(h, scale));
        int r = Math.max(1, Math.min(px(radiusLogical, scale), Math.min(rw / 2, rh / 2)));
        int st = Math.max(1, Math.min(strokePx, r));
        var m = ctx.pose();
        m.pushMatrix();
        m.scale(1.0f / scale, 1.0f / scale);
        drawGradientRingPhysical(ctx, rx, ry, rw, rh, r, st, topArgb, bottomArgb);
        m.popMatrix();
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
        float scale = guiScale();
        int rx = px(x, scale);
        int ry = px(y, scale);
        int rw = Math.max(2, px(w, scale));
        int rh = Math.max(2, px(h, scale));
        int r = Math.max(1, Math.min(px(radiusLogical, scale), Math.min(rw / 2, rh / 2)));
        int stroke = scale >= 3.0f ? 2 : 1;
        var m = ctx.pose();
        m.pushMatrix();
        m.scale(1.0f / scale, 1.0f / scale);
        if ((fillArgb >>> 24) != 0) {
            drawFilledPhysical(ctx, rx, ry, rw, rh, r, fillArgb);
        }
        if ((topBorderArgb >>> 24) != 0 || (botBorderArgb >>> 24) != 0) {
            drawGradientRingPhysical(ctx, rx, ry, rw, rh, r, stroke, topBorderArgb, botBorderArgb);
        }
        m.popMatrix();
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

    /** {@link #tactileButton} with overall {@code alphaMul} for screen open fade-in. */
    public static void tactileButton(GuiGraphicsExtractor ctx, float x, float y, float w, float h,
                                     float radiusLogical, float hoverT, float pressT, float alphaMul) {
        float am = Math.max(0.0f, Math.min(1.0f, alphaMul));
        if (am <= 0.004f) {
            return;
        }
        float scale = guiScale();
        int rx = px(x, scale);
        int ry = px(y, scale);
        int rw = Math.max(4, px(w, scale));
        int rh = Math.max(4, px(h, scale));
        int r = Math.max(2, Math.min(px(radiusLogical, scale), Math.min(rw / 2, rh / 2)));
        int stroke = scale >= 3.0f ? 2 : 1;

        float ht = Math.max(0.0f, Math.min(1.0f, hoverT));
        float pt = Math.max(0.0f, Math.min(1.0f, pressT));

        int shadowAlpha = Math.round((78 + ht * 32 - pt * 28) * am);
        // Fixed spread per radius/GUI-scale: zero mid-click NativeImage uploads.
        int sp = Math.max(2, px(BUTTON_SHADOW_SPREAD_LOGICAL, scale));
        int fill = Ease.lerpColor(0xBC0C0F15, 0xD8171E2A, ht);
        fill = Ease.lerpColor(fill, 0xE810151E, pt);
        fill = scaleAlpha(fill, am);

        int topBorder = Ease.lerpColor(0x30FFFFFF, 0x62FFFFFF, ht);
        topBorder = Ease.lerpColor(topBorder, 0x3AFFFFFF, pt);
        topBorder = scaleAlpha(topBorder, am);
        int botBorder = Ease.lerpColor(0x10FFFFFF, 0x24FFFFFF, ht);
        botBorder = Ease.lerpColor(botBorder, 0x10FFFFFF, pt);
        botBorder = scaleAlpha(botBorder, am);

        var m = ctx.pose();
        m.pushMatrix();
        m.scale(1.0f / scale, 1.0f / scale);

        // 1. Soft 9-slice drop shadow (animate alpha + 1px Y-offset only).
        int syOff = Math.max(0, Math.round(scale - pt * Math.min(1.0f, scale)));
        if (shadowAlpha > 0) {
            blit9Slice(ctx, shadowTex(r, sp), (r + sp) * 2 + 2, r + sp,
                    Math.min(r + sp, Math.min((rw + sp * 2) / 2, (rh + sp * 2) / 2)),
                    rx - sp, ry - sp + syOff, rw + sp * 2, rh + sp * 2, shadowAlpha << 24);
        }

        // 2. Anti-aliased rounded fill (consolidated 3-rect interior + 4 corners).
        drawFilledPhysical(ctx, rx, ry, rw, rh, r, fill);

        // 3. Subtle top-to-bottom gradient hairline border + top inner specular sheen.
        int sheenAlpha = Math.round((14 + ht * 16 - pt * 8) * am);
        drawGradientRingPhysical(ctx, rx, ry, rw, rh, r, stroke, topBorder, botBorder);
        int sheenW = rw - r * 2;
        if (sheenW > 2 && sheenAlpha > 0) {
            ctx.fill(rx + r, ry + stroke, rx + r + sheenW, ry + stroke + 1, (sheenAlpha << 24) | 0x00FFFFFF);
        }

        m.popMatrix();
    }

    /** Elevated matte obsidian rounded panel with fixed-spread soft drop shadow and gradient hairline border. */
    public static void tactilePanel(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float radiusLogical) {
        float scale = guiScale();
        int rx = px(x, scale);
        int ry = px(y, scale);
        int rw = Math.max(6, px(w, scale));
        int rh = Math.max(6, px(h, scale));
        int r = Math.max(3, Math.min(px(radiusLogical, scale), Math.min(rw / 2, rh / 2)));
        int sp = Math.max(4, px(PANEL_SHADOW_SPREAD_LOGICAL, scale));
        int stroke = scale >= 3.0f ? 2 : 1;

        var m = ctx.pose();
        m.pushMatrix();
        m.scale(1.0f / scale, 1.0f / scale);
        blit9Slice(ctx, shadowTex(r, sp), (r + sp) * 2 + 2, r + sp,
                Math.min(r + sp, Math.min((rw + sp * 2) / 2, (rh + sp * 2) / 2)),
                rx - sp, ry - sp + Math.round(scale * 2), rw + sp * 2, rh + sp * 2, 0x6E000000);
        drawFilledPhysical(ctx, rx, ry, rw, rh, r, 0xEA0C0E13);
        drawGradientRingPhysical(ctx, rx, ry, rw, rh, r, stroke, 0x33FFFFFF, 0x12FFFFFF);
        m.popMatrix();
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
                boxX + (boxW - cachedWidth) / 2, boxY + (boxH - 8) / 2, color, false);
    }

    /** Draws a Material Symbols Rounded icon centered inside a logical square of {@code size}. */
    public static void iconCentered(GuiGraphicsExtractor ctx, String glyph, int boxX, int boxY, int boxW, int boxH, int color) {
        Font font = Minecraft.getInstance().font;
        Component comp = Component.literal(glyph).withStyle(ICONS_STYLE);
        int gw = font.width(comp);
        ctx.text(font, comp, boxX + (boxW - gw) / 2, boxY + (boxH - 8) / 2, color, false);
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
