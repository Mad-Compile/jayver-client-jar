package dev.jayver.client.fabric26;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;

/**
 * Jayver brand palette and smoked-glass drawing primitives.
 *
 * <ul>
 *   <li>obsidian canvas {@code #090a0c}</li>
 *   <li>smoked-glass panels {@code rgba(18,20,24,0.78)}</li>
 *   <li>primary {@code #f5f5f5} / muted {@code #8e94a0} text</li>
 *   <li>live accent {@code #34d399}</li>
 * </ul>
 *
 * <p>Rounded surfaces are drawn from anti-aliased 9-slice PNGs
 * ({@code assets/jayver/textures/ui/}) — deep matte smoked obsidian
 * {@code #0C0E12} at ~84% opacity with an ultra-subtle
 * {@code rgba(255,255,255,0.07)} hairline — never sharp {@code fill()}
 * boxes.</p>
 */
public final class Theme {

    public static final int OBSIDIAN = 0xFF090A0C;
    public static final int GLASS_PANEL = 0xC7121418;      // rgba(18,20,24,0.78)
    public static final int GLASS_PANEL_HOVER = 0xDB1C1F26;
    public static final int GLASS_BORDER = 0x1AFFFFFF;
    public static final int GLASS_SPECULAR = 0x29FFFFFF;   // 1px top specular edge
    public static final int TEXT_PRIMARY = 0xFFF5F5F5;
    public static final int TEXT_MUTED = 0xFF8E94A0;
    public static final int ACCENT_LIVE = 0xFF34D399;
    public static final int SNAP_LINE = 0x50FFFFFF;
    public static final int PILL_KNOB = 0xFFF5F5F5;
    public static final int PILL_TRACK = 0x33FFFFFF;

    // 9-slice rounded-rect textures (assets/jayver/textures/ui/).
    private static final Identifier PILL_8 = Identifier.fromNamespaceAndPath("jayver", "textures/ui/pill_8.png");
    private static final Identifier PILL_8_HOVER = Identifier.fromNamespaceAndPath("jayver", "textures/ui/pill_8_hover.png");
    private static final Identifier CARD_10 = Identifier.fromNamespaceAndPath("jayver", "textures/ui/card_10.png");
    private static final Identifier CARD_10_HOVER = Identifier.fromNamespaceAndPath("jayver", "textures/ui/card_10_hover.png");
    private static final Identifier HUD_PILL_6 = Identifier.fromNamespaceAndPath("jayver", "textures/ui/hud_pill_6.png");

    private static final int PILL_TEX = 128;
    private static final int PILL_TEX_R = 32;
    private static final int PILL_R = 8;
    private static final int CARD_TEX = 128;
    private static final int CARD_TEX_R = 40;
    private static final int CARD_R = 10;
    private static final int HUD_TEX = 96;
    private static final int HUD_TEX_R = 24;
    private static final int HUD_R = 6;

    private Theme() {
    }

    /**
     * Draws a 9-slice rounded rectangle from {@code tex} (a
     * {@code texSize}×{@code texSize} texture with {@code r}px corners)
     * into {@code [x, x+w) × [y, y+h)}. Corners shrink gracefully when the
     * target is smaller than {@code 2r}.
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
     * {@code texSize}×{@code texSize} with {@code texR}-texel corners,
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
        // Shrink source corner proportionally when the destination is smaller than 2*dstR.
        int sc = (c < dstR) ? Math.max(1, Math.round((float) texR * c / dstR)) : texR;
        int e = texSize - 2 * sc; // source edge length
        if (e <= 0) {
            context.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0F, 0F, w, h,
                    texSize, texSize, texSize, texSize, argb);
            return;
        }
        int ex = w - 2 * c;       // dest horizontal edge length
        int ey = h - 2 * c;       // dest vertical edge length
        // Corners: (sc, sc).
        blit(context, tex, x, y, 0, 0, c, c, sc, sc, texSize, argb);
        blit(context, tex, x + w - c, y, texSize - sc, 0, c, c, sc, sc, texSize, argb);
        blit(context, tex, x, y + h - c, 0, texSize - sc, c, c, sc, sc, texSize, argb);
        blit(context, tex, x + w - c, y + h - c, texSize - sc, texSize - sc, c, c, sc, sc, texSize, argb);
        // Top / bottom edges: (e, sc).
        if (ex > 0) {
            blit(context, tex, x + c, y, sc, 0, ex, c, e, sc, texSize, argb);
            blit(context, tex, x + c, y + h - c, sc, texSize - sc, ex, c, e, sc, texSize, argb);
        }
        // Left / right edges: (sc, e).
        if (ey > 0) {
            blit(context, tex, x, y + c, 0, sc, c, ey, sc, e, texSize, argb);
            blit(context, tex, x + w - c, y + c, texSize - sc, sc, c, ey, sc, e, texSize, argb);
        }
        // Centre: (e, e).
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

    /** Draws a smoked-glass pill (8px corners, 9-slice). */
    public static void pill(GuiGraphicsExtractor context, int x, int y, int width, int height, boolean hover) {
        rounded(context, hover ? PILL_8_HOVER : PILL_8, PILL_TEX, PILL_TEX_R, PILL_R, x, y, width, height, 0xFFFFFFFF);
    }

    /**
     * Draws a pill cross-fading between idle and hover surfaces by
     * {@code t} (0 = idle, 1 = hover) — the HoverEase-driven variant.
     */
    public static void pillEased(GuiGraphicsExtractor context, int x, int y, int width, int height, float t) {
        rounded(context, PILL_8, PILL_TEX, PILL_TEX_R, PILL_R, x, y, width, height, 0xFFFFFFFF);
        if (t > 0.004F) {
            rounded(context, PILL_8_HOVER, PILL_TEX, PILL_TEX_R, PILL_R, x, y, width, height,
                    withAlpha(0xFFFFFFFF, Math.round(t * 255.0F)));
        }
    }

    /** Draws a larger card surface (10px corners, 9-slice) for panels. */
    public static void card(GuiGraphicsExtractor context, int x, int y, int width, int height, boolean hover) {
        rounded(context, hover ? CARD_10_HOVER : CARD_10, CARD_TEX, CARD_TEX_R, CARD_R, x, y, width, height, 0xFFFFFFFF);
    }

    /** Cross-fading card surface (see {@link #pillEased}). */
    public static void cardEased(GuiGraphicsExtractor context, int x, int y, int width, int height, float t) {
        rounded(context, CARD_10, CARD_TEX, CARD_TEX_R, CARD_R, x, y, width, height, 0xFFFFFFFF);
        if (t > 0.004F) {
            rounded(context, CARD_10_HOVER, CARD_TEX, CARD_TEX_R, CARD_R, x, y, width, height,
                    withAlpha(0xFFFFFFFF, Math.round(t * 255.0F)));
        }
    }

    /** Draws a compact HUD pill (6px corners, 9-slice). */
    public static void hudPill(GuiGraphicsExtractor context, int x, int y, int width, int height) {
        rounded(context, HUD_PILL_6, HUD_TEX, HUD_TEX_R, HUD_R, x, y, width, height, 0xFFFFFFFF);
    }

    /** Solid obsidian backdrop. */
    public static void canvas(GuiGraphicsExtractor context, int width, int height, int alpha) {
        context.fill(0, 0, width, height, withAlpha(OBSIDIAN, alpha));
    }

    public static int withAlpha(int argb, int alpha) {
        return (argb & 0x00FFFFFF) | (clamp(alpha) << 24);
    }

    public static int withAlphaScale(int argb, float scale) {
        return withAlpha(argb, Math.round(scale * 255.0f));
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
    // Jayver UI font (assets/jayver/font/ui.json — Outfit Medium geometric
    // sans with a minecraft:default fallback for glyphs it lacks).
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
