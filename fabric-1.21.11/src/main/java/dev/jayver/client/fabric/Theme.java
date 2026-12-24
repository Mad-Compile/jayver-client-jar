package dev.jayver.client.fabric;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * Jayver brand palette and matte obsidian drawing primitives.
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
    public static void rounded(DrawContext context, Identifier tex, int texSize, int r,
                               int x, int y, int w, int h) {
        rounded(context, tex, texSize, r, x, y, w, h, 0xFFFFFFFF);
    }

    /** As {@link #rounded} but tinted by {@code argb} (alpha cross-fades). */
    public static void rounded(DrawContext context, Identifier tex, int texSize, int r,
                               int x, int y, int w, int h, int argb) {
        rounded(context, tex, texSize, r, r, x, y, w, h, argb);
    }

    /**
     * Draws a supersampled 9-slice rounded rectangle: {@code tex} is
     * {@code texSize}x{@code texSize} with {@code texR}-texel corners,
     * rendered on screen with {@code dstR}-pixel corners.
     */
    public static void rounded(DrawContext context, Identifier tex, int texSize,
                               int texR, int dstR, int x, int y, int w, int h, int argb) {
        if (w <= 0 || h <= 0 || texSize <= 0) {
            return;
        }
        int c = Math.min(dstR, Math.min(w / 2, h / 2));
        if (c <= 0 || texR <= 0 || dstR <= 0) {
            context.drawTexture(RenderPipelines.GUI_TEXTURED, tex, x, y, 0F, 0F, w, h,
                    texSize, texSize, texSize, texSize, argb);
            return;
        }
        int sc = (c < dstR) ? Math.max(1, Math.round((float) texR * c / dstR)) : texR;
        int e = texSize - 2 * sc;
        if (e <= 0) {
            context.drawTexture(RenderPipelines.GUI_TEXTURED, tex, x, y, 0F, 0F, w, h,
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

    private static void blit(DrawContext context, Identifier tex,
                             int x, int y, int u, int v, int w, int h,
                             int regionW, int regionH, int texSize, int argb) {
        context.drawTexture(RenderPipelines.GUI_TEXTURED, tex, x, y, (float) u, (float) v,
                w, h, regionW, regionH, texSize, texSize, argb);
    }

    /** Draws a matte obsidian pill (9-slice SDF surface). */
    public static void pill(DrawContext context, int x, int y, int width, int height, boolean hover) {
        rounded(context, hover ? JayverSurfaces.pillHover() : JayverSurfaces.pillIdle(),
                JayverSurfaces.PILL_TEX, JayverSurfaces.PILL_TEX_R, JayverSurfaces.PILL_R,
                x, y, width, height, 0xFFFFFFFF);
    }

    /**
     * Draws a matte obsidian pill cross-fading between idle and hover surfaces
     * by {@code t} (0 = idle, 1 = hover) — the HoverEase-driven variant.
     */
    public static void pillEased(DrawContext context, int x, int y, int width, int height, float t) {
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
    public static void card(DrawContext context, int x, int y, int width, int height, boolean hover) {
        rounded(context, hover ? JayverSurfaces.cardHover() : JayverSurfaces.cardIdle(),
                JayverSurfaces.CARD_TEX, JayverSurfaces.CARD_TEX_R, JayverSurfaces.CARD_R,
                x, y, width, height, 0xFFFFFFFF);
    }

    /** Cross-fading matte obsidian card surface (see {@link #pillEased}). */
    public static void cardEased(DrawContext context, int x, int y, int width, int height, float t) {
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
    public static void hudPill(DrawContext context, int x, int y, int width, int height) {
        rounded(context, JayverSurfaces.hudPill(),
                JayverSurfaces.HUD_TEX, JayverSurfaces.HUD_TEX_R, JayverSurfaces.HUD_R,
                x, y, width, height, 0xFFFFFFFF);
    }

    /** Solid obsidian backdrop. */
    public static void canvas(DrawContext context, int width, int height, int alpha) {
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

    public static TextRenderer textRenderer() {
        return MinecraftClient.getInstance().textRenderer;
    }

    public static void text(DrawContext context, String value, int x, int y, int color) {
        context.drawText(textRenderer(), value, x, y, color, false);
    }

    // ------------------------------------------------------------------
    // Jayver UI font (assets/jayver/font/ui.json — Inter Medium with
    // minecraft:default fallback for glyphs it lacks).
    // ------------------------------------------------------------------

    public static final Identifier UI_FONT = Identifier.of("jayver", "ui");

    /** Wraps a literal in the Jayver UI font. */
    public static Text ui(String value) {
        return Text.literal(value)
                .styled(style -> style.withFont(new StyleSpriteSource.Font(UI_FONT)));
    }

    /** Draws {@code value} in the Jayver UI font. */
    public static void ui(DrawContext context, String value, int x, int y, int color) {
        context.drawText(textRenderer(), ui(value), x, y, color, false);
    }

    /** Width of {@code value} when drawn in the Jayver UI font. */
    public static int uiWidth(String value) {
        return textRenderer().getWidth(ui(value));
    }

    public static final Identifier SEMI_FONT = Identifier.of("jayver", "jayver-semibold");

    /** Wraps a literal in the Jayver SemiBold UI font (button labels). */
    public static Text uiSemi(String value) {
        return Text.literal(value)
                .styled(style -> style.withFont(new StyleSpriteSource.Font(SEMI_FONT)));
    }

    /** Draws {@code value} in the Jayver SemiBold UI font. */
    public static void uiSemi(DrawContext context, String value, int x, int y, int color) {
        context.drawText(textRenderer(), uiSemi(value), x, y, color, false);
    }

    /** Width of {@code value} when drawn in the Jayver SemiBold UI font. */
    public static int uiSemiWidth(String value) {
        return textRenderer().getWidth(uiSemi(value));
    }

    /** Draws {@code primary} followed by {@code secondary} on the same line. */
    public static void textSplit(DrawContext context, String primary, String secondary, int x, int y) {
        TextRenderer fonts = textRenderer();
        context.drawText(fonts, primary, x, y, TEXT_PRIMARY, false);
        if (secondary != null && !secondary.isEmpty()) {
            int offset = fonts.getWidth(primary);
            context.drawText(fonts, secondary, x + offset, y, TEXT_MUTED, false);
        }
    }

    /** Centered text within [0, width). Returns the drawn x position. */
    public static int centeredText(DrawContext context, String value, int width, int y, int color) {
        TextRenderer fonts = textRenderer();
        int x = (width - fonts.getWidth(value)) / 2;
        context.drawText(fonts, value, x, y, color, false);
        return x;
    }

    // ------------------------------------------------------------------
    // Authentic Dark Minecraft-Native palette & beveled primitives
    // ------------------------------------------------------------------

    public static final int MC_OUTER_BORDER = 0xFF0B0C10;
    public static final int MC_HIGHLIGHT = 0xFF3A3F4B;
    public static final int MC_SHADOW = 0xFF14171E;
    public static final int MC_BODY = 0xFF171A21;
    public static final int MC_WELL = 0xFF101217;
    public static final int MC_SLOT = 0xFF1E222B;
    public static final int MC_SLOT_HOVER = 0xFF282E3B;
    public static final int MC_SLOT_ACTIVE = 0xFF2B3548;
    public static final int MC_ACCENT = 0xFF4ADE80;
    public static final int MC_WARN = 0xFFFBBF24;
    public static final int MC_DANGER = 0xFFF87171;
    public static final int MC_TEXT = 0xFFFFFFFF;
    public static final int MC_TEXT_LORE = 0xFFA8B0BF;
    public static final int MC_TEXT_SUBTLE = 0xFF7C8596;

    /** Crisp pixel-aligned beveled dark-MC frame (outer #0B0C10, inner highlight/shadow). */
    public static void bevelPanel(DrawContext ctx, int x, int y, int w, int h, int fill) {
        ctx.fill(x, y, x + w, y + h, MC_OUTER_BORDER);
        ctx.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        ctx.fill(x + 1, y + 1, x + w - 1, y + 2, MC_HIGHLIGHT);
        ctx.fill(x + 1, y + 1, x + 2, y + h - 1, MC_HIGHLIGHT);
        ctx.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, MC_SHADOW);
        ctx.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, MC_SHADOW);
    }

    /** Recessed dark-MC list well / input box (inverted bevel). */
    public static void bevelWell(DrawContext ctx, int x, int y, int w, int h, boolean focused) {
        ctx.fill(x, y, x + w, y + h, focused ? MC_ACCENT : MC_OUTER_BORDER);
        ctx.fill(x + 1, y + 1, x + w - 1, y + h - 1, MC_WELL);
        ctx.fill(x + 1, y + 1, x + w - 1, y + 2, 0xFF07080B);
        ctx.fill(x + 1, y + 1, x + 2, y + h - 1, 0xFF07080B);
        ctx.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0xFF232732);
        ctx.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, 0xFF232732);
    }

    /** Dark-MC slot/card/button with crisp bevel and optional active 2px accent bar. */
    public static void bevelSlot(DrawContext ctx, int x, int y, int w, int h, boolean hover, boolean active) {
        int fill = active ? MC_SLOT_ACTIVE : (hover ? MC_SLOT_HOVER : MC_SLOT);
        bevelPanel(ctx, x, y, w, h, fill);
        if (active) {
            ctx.fill(x + 1, y + 2, x + 3, y + h - 2, MC_ACCENT);
        }
    }

    /** Crisp native MC text with drop shadow. */
    public static void mcText(DrawContext ctx, String value, int x, int y, int color) {
        ctx.drawText(textRenderer(), value, x, y, color, true);
    }

    public static int mcWidth(String value) {
        return textRenderer().getWidth(value);
    }
}
