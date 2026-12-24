package dev.jayver.client.fabric26;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;

/**
 * Jayver brand palette and matte obsidian drawing primitives (MC 26.3).
 *
 * <ul>
 *   <li>obsidian canvas {@code #090a0c}</li>
 *   <li>matte obsidian surfaces {@code #101216} (idle) / {@code #1a1e25} (hover)</li>
 *   <li>primary {@code #f5f5f5} / muted {@code #8e94a0} text</li>
 *   <li>live accent {@code #34d399}</li>
 * </ul>
 *
 * <p>Rounded surfaces are drawn from runtime-generated, 4x-supersampled SDF
 * 9-slice textures ({@link JayverSurfaces}) — dense matte obsidian with a
 * crisp 1px hairline border and zero artificial glass glare.</p>
 */
public final class Theme {

    public static final int OBSIDIAN = 0xFF090A0C;
    public static final int GLASS_PANEL = 0xDE101216;
    public static final int GLASS_PANEL_HOVER = 0xF01A1E25;
    public static final int GLASS_BORDER = 0x1AFFFFFF;
    public static final int GLASS_SPECULAR = 0x12FFFFFF;
    public static final int TEXT_PRIMARY = 0xFFF5F5F5;
    public static final int TEXT_MUTED = 0xFF8E94A0;
    public static final int ACCENT_LIVE = 0xFF34D399;
    public static final int SNAP_LINE = 0x50FFFFFF;
    public static final int PILL_KNOB = 0xFFF5F5F5;
    public static final int PILL_TRACK = 0x26FFFFFF;

    private Theme() {
    }

    /**
     * Draws a 9-slice rounded rectangle from {@code tex} (a
     * {@code texSize}x{@code texSize} texture with {@code r}px corners)
     * into {@code [x, x+w) x [y, y+h)}.
     */
    public static void rounded(GuiGraphicsExtractor context, Identifier tex, int texSize, int r,
                               int x, int y, int w, int h) {
        rounded(context, tex, texSize, r, x, y, w, h, 0xFFFFFFFF);
    }

    /** As {@link #rounded} but tinted by {@code argb} (alpha cross-fades). */
    public static void rounded(GuiGraphicsExtractor context, Identifier tex, int texSize, int r,
                               int x, int y, int w, int h, int argb) {
        rounded(context, tex, texSize, r, r, x, y, w, h, argb);
    }

    /**
     * Draws a supersampled 9-slice rounded rectangle: {@code tex} is
     * {@code texSize}x{@code texSize} with {@code texR}-texel corners,
     * rendered on screen with {@code dstR}-pixel corners.
     */
    public static void rounded(GuiGraphicsExtractor context, Identifier tex, int texSize,
                               int texR, int dstR, int x, int y, int w, int h, int argb) {
        if (w <= 0 || h <= 0 || texSize <= 0) {
            return;
        }
        int c = Math.min(dstR, Math.min(w / 2, h / 2));
        if (c <= 0 || texR <= 0 || dstR <= 0) {
            context.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0F, 0F, w, h,
                    texSize, texSize, texSize, texSize, argb);
            return;
        }
        int sc = (c < dstR) ? Math.max(1, Math.round((float) texR * c / dstR)) : texR;
        int e = texSize - 2 * sc;
        if (e <= 0) {
            context.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0F, 0F, w, h,
                    texSize, texSize, texSize, texSize, argb);
            return;
        }
        int ex = w - 2 * c;
        int ey = h - 2 * c;
        // Corners.
        blit(context, tex, x, y, 0, 0, c, c, sc, sc, texSize, argb);
        blit(context, tex, x + w - c, y, texSize - sc, 0, c, c, sc, sc, texSize, argb);
        blit(context, tex, x, y + h - c, 0, texSize - sc, c, c, sc, sc, texSize, argb);
        blit(context, tex, x + w - c, y + h - c, texSize - sc, texSize - sc, c, c, sc, sc, texSize, argb);
        // Top / bottom edges.
        if (ex > 0) {
            blit(context, tex, x + c, y, sc, 0, ex, c, e, sc, texSize, argb);
            blit(context, tex, x + c, y + h - c, sc, texSize - sc, ex, c, e, sc, texSize, argb);
        }
        // Left / right edges.
        if (ey > 0) {
            blit(context, tex, x, y + c, 0, sc, c, ey, sc, e, texSize, argb);
            blit(context, tex, x + w - c, y + c, texSize - sc, sc, c, ey, sc, e, texSize, argb);
        }
        // Centre.
        if (ex > 0 && ey > 0) {
            blit(context, tex, x + c, y + c, sc, sc, ex, ey, e, e, texSize, argb);
        }
    }

    private static void blit(GuiGraphicsExtractor context, Identifier tex,
                             int x, int y, int u, int v, int w, int h,
                             int regionW, int regionH, int texSize, int argb) {
        context.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, (float) u, (float) v,
                w, h, regionW, regionH, texSize, texSize, argb);
    }

    /** Draws a matte obsidian pill (9-slice SDF surface). */
    public static void pill(GuiGraphicsExtractor context, int x, int y, int width, int height, boolean hover) {
        rounded(context, hover ? JayverSurfaces.pillHover() : JayverSurfaces.pillIdle(),
                JayverSurfaces.PILL_TEX, JayverSurfaces.PILL_TEX_R, JayverSurfaces.PILL_R,
                x, y, width, height, 0xFFFFFFFF);
    }

    /**
     * Draws a matte obsidian pill cross-fading between idle and hover surfaces
     * by {@code t} (0 = idle, 1 = hover) — the HoverEase-driven variant.
     */
    public static void pillEased(GuiGraphicsExtractor context, int x, int y, int width, int height, float t) {
        rounded(context, JayverSurfaces.pillIdle(),
                JayverSurfaces.PILL_TEX, JayverSurfaces.PILL_TEX_R, JayverSurfaces.PILL_R,
                x, y, width, height, 0xFFFFFFFF);
        if (t > 0.004F) {
            rounded(context, JayverSurfaces.pillHover(),
                    JayverSurfaces.PILL_TEX, JayverSurfaces.PILL_TEX_R, JayverSurfaces.PILL_R,
                    x, y, width, height, withAlpha(0xFFFFFFFF, Math.round(t * 255.0F)));
        }
    }

    /** Draws a larger matte obsidian card surface for modals and panels. */
    public static void card(GuiGraphicsExtractor context, int x, int y, int width, int height, boolean hover) {
        rounded(context, hover ? JayverSurfaces.cardHover() : JayverSurfaces.cardIdle(),
                JayverSurfaces.CARD_TEX, JayverSurfaces.CARD_TEX_R, JayverSurfaces.CARD_R,
                x, y, width, height, 0xFFFFFFFF);
    }

    /** Cross-fading matte obsidian card surface (see {@link #pillEased}). */
    public static void cardEased(GuiGraphicsExtractor context, int x, int y, int width, int height, float t) {
        rounded(context, JayverSurfaces.cardIdle(),
                JayverSurfaces.CARD_TEX, JayverSurfaces.CARD_TEX_R, JayverSurfaces.CARD_R,
                x, y, width, height, 0xFFFFFFFF);
        if (t > 0.004F) {
            rounded(context, JayverSurfaces.cardHover(),
                    JayverSurfaces.CARD_TEX, JayverSurfaces.CARD_TEX_R, JayverSurfaces.CARD_R,
                    x, y, width, height, withAlpha(0xFFFFFFFF, Math.round(t * 255.0F)));
        }
    }

    /** Draws a compact matte obsidian HUD pill. */
    public static void hudPill(GuiGraphicsExtractor context, int x, int y, int width, int height) {
        rounded(context, JayverSurfaces.hudPill(),
                JayverSurfaces.HUD_TEX, JayverSurfaces.HUD_TEX_R, JayverSurfaces.HUD_R,
                x, y, width, height, 0xFFFFFFFF);
    }

    /** Solid obsidian backdrop. */
    public static void canvas(GuiGraphicsExtractor context, int width, int height, int alpha) {
        context.fill(0, 0, width, height, withAlpha(OBSIDIAN, alpha));
    }

    public static int withAlpha(int argb, int alpha) {
        return (argb & 0x00FFFFFF) | (clamp(alpha) << 24);
    }

    public static int withAlphaScale(int argb, float scale) {
        return withAlpha(argb, Math.round(scale * 255.0F));
    }

    private static int clamp(int alpha) {
        return Math.max(0, Math.min(255, alpha));
    }

    public static Font textRenderer() {
        return Minecraft.getInstance().font;
    }

    public static void text(GuiGraphicsExtractor context, String value, int x, int y, int color) {
        context.text(textRenderer(), value, x, y, color, false);
    }

    // ------------------------------------------------------------------
    // Jayver UI font (assets/jayver/font/ui.json — Inter Medium with
    // minecraft:default fallback for glyphs it lacks).
    // ------------------------------------------------------------------

    public static final Identifier UI_FONT = Identifier.fromNamespaceAndPath("jayver", "ui");

    /** Wraps a literal in the Jayver UI font. */
    public static Component ui(String value) {
        return Component.literal(value)
                .withStyle(style -> style.withFont(new FontDescription.Resource(UI_FONT)));
    }

    /** Draws {@code value} in the Jayver UI font. */
    public static void ui(GuiGraphicsExtractor context, String value, int x, int y, int color) {
        context.text(textRenderer(), ui(value), x, y, color, false);
    }

    /** Width of {@code value} when drawn in the Jayver UI font. */
    public static int uiWidth(String value) {
        return textRenderer().width(ui(value));
    }

    public static final Identifier SEMI_FONT = Identifier.fromNamespaceAndPath("jayver", "jayver-semibold");

    /** Wraps a literal in the Jayver SemiBold UI font (button labels). */
    public static Component uiSemi(String value) {
        return Component.literal(value)
                .withStyle(style -> style.withFont(new FontDescription.Resource(SEMI_FONT)));
    }

    /** Draws {@code value} in the Jayver SemiBold UI font. */
    public static void uiSemi(GuiGraphicsExtractor context, String value, int x, int y, int color) {
        context.text(textRenderer(), uiSemi(value), x, y, color, false);
    }

    /** Width of {@code value} when drawn in the Jayver SemiBold UI font. */
    public static int uiSemiWidth(String value) {
        return textRenderer().width(uiSemi(value));
    }

    /** Draws {@code primary} followed by {@code secondary} on the same line. */
    public static void textSplit(GuiGraphicsExtractor context, String primary, String secondary, int x, int y) {
        Font fonts = textRenderer();
        context.text(fonts, primary, x, y, TEXT_PRIMARY, false);
        if (secondary != null && !secondary.isEmpty()) {
            int offset = fonts.width(primary);
            context.text(fonts, secondary, x + offset, y, TEXT_MUTED, false);
        }
    }

    /** Centered text within [0, width). Returns the drawn x position. */
    public static int centeredText(GuiGraphicsExtractor context, String value, int width, int y, int color) {
        Font fonts = textRenderer();
        int x = (width - fonts.width(value)) / 2;
        context.text(fonts, value, x, y, color, false);
        return x;
    }
}
