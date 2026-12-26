package dev.jayver.client.fabric26;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/**
 * Jayver Client smoked-obsidian design system (MC 26.3).
 *
 * <p>Minimal dark obsidian surfaces, subtle hairline borders, soft emerald
 * accent reserved strictly for active/enabled states, bundled Inter &amp;
 * Material Symbols Rounded TrueType fonts, and zero per-frame {@link Style}
 * or {@link FontDescription} allocations.</p>
 */
public final class Theme {

    // Official Jayver Client logo mark (256x256 RGBA PNG).
    public static final Identifier LOGO = Identifier.fromNamespaceAndPath("jayver", "textures/gui/jayver_logo.png");
    public static final int LOGO_SRC = 256;

    // Smoked-obsidian glass palette.
    public static final int OBSIDIAN = 0xFF090A0C;
    public static final int WINDOW_BG = 0xF00B0C0F;
    public static final int SURFACE_BG = 0xE0111318;
    public static final int SURFACE_HOVER = 0xF2232B3A;
    public static final int SURFACE_FOOTER = 0xE8181A20;
    public static final int SURFACE_ACTIVE = 0xFF23262F;
    public static final int SURFACE_RECESSED = 0xFF0F1116;
    public static final int SURFACE_FROST = 0x1FFFFFFF;
    public static final int BORDER_IDLE = 0x14FFFFFF;
    public static final int BORDER_HOVER = 0xB8FFFFFF;
    public static final int BORDER_ENABLED = 0x6634D399;
    public static final int BORDER_ENABLED_HOVER = 0xD434D399;
    public static final int DIVIDER = 0x12FFFFFF;
    public static final int ENABLED_FOOTER = 0xE816241F;
    public static final int ENABLED_BADGE_BG = 0x2434D399;

    public static final int TEXT_PRIMARY = 0xFFF4F6FA;
    public static final int TEXT_SECONDARY = 0xFF949BA6;
    public static final int TEXT_MUTED = 0xFF636A75;
    public static final int ACCENT_LIVE = 0xFF34D399;
    public static final int EMERALD = 0xFF34D399;
    public static final int WARN = 0xFFFBBF24;
    public static final int DANGER = 0xFFF87171;

    // Compatibility aliases for existing screens/HUD.
    public static final int GLASS_PANEL = SURFACE_BG;
    public static final int GLASS_PANEL_HOVER = SURFACE_HOVER;
    public static final int GLASS_BORDER = BORDER_IDLE;
    public static final int GLASS_SPECULAR = 0x12FFFFFF;
    public static final int SNAP_LINE = 0x50FFFFFF;
    public static final int PILL_KNOB = TEXT_PRIMARY;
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
    // Cached TrueType font descriptors & styles (zero per-frame allocs)
    // ------------------------------------------------------------------

    public static final Identifier BRAND_FONT = Identifier.fromNamespaceAndPath("jayver", "brand");
    public static final Identifier UI_FONT = Identifier.fromNamespaceAndPath("jayver", "ui");
    public static final Identifier UI_SMALL_FONT = Identifier.fromNamespaceAndPath("jayver", "ui_small");
    public static final Identifier ICON_FONT = Identifier.fromNamespaceAndPath("jayver", "icons");
    public static final Identifier ICON_LG_FONT = Identifier.fromNamespaceAndPath("jayver", "icons_lg");
    public static final Identifier SEMI_FONT = UI_FONT;

    public static final FontDescription BRAND_DESC = new FontDescription.Resource(BRAND_FONT);
    public static final FontDescription UI_DESC = new FontDescription.Resource(UI_FONT);
    public static final FontDescription UI_SMALL_DESC = new FontDescription.Resource(UI_SMALL_FONT);
    public static final FontDescription ICON_DESC = new FontDescription.Resource(ICON_FONT);
    public static final FontDescription ICON_LG_DESC = new FontDescription.Resource(ICON_LG_FONT);

    public static final Style BRAND_STYLE = Style.EMPTY.withFont(BRAND_DESC);
    public static final Style UI_STYLE = Style.EMPTY.withFont(UI_DESC);
    public static final Style UI_SMALL_STYLE = Style.EMPTY.withFont(UI_SMALL_DESC);
    public static final Style ICON_STYLE = Style.EMPTY.withFont(ICON_DESC);
    public static final Style ICON_LG_STYLE = Style.EMPTY.withFont(ICON_LG_DESC);
    public static final Style SEMI_STYLE = UI_STYLE;

    // Per-GUI-scale oversample-matched vanilla font styles (g1=1.0 .. g4=4.0) for EditBox & HUD fallbacks.
    private static final Style[] UI_SCALE_STYLES = {
            Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("jayver", "ui_g1"))),
            Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("jayver", "ui_g2"))),
            Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("jayver", "ui_g3"))),
            Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("jayver", "ui_g4")))
    };
    private static final Style[] UI_SMALL_SCALE_STYLES = {
            Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("jayver", "ui_small_g1"))),
            Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("jayver", "ui_small_g2"))),
            Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("jayver", "ui_small_g3"))),
            Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("jayver", "ui_small_g4")))
    };
    private static final Style[] BRAND_SCALE_STYLES = {
            Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("jayver", "brand_g1"))),
            Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("jayver", "brand_g2"))),
            Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("jayver", "brand_g3"))),
            Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("jayver", "brand_g4")))
    };

    private static int guiScaleIndex() {
        Minecraft mc = Minecraft.getInstance();
        int g = (mc != null && mc.getWindow() != null) ? (int) Math.round(mc.getWindow().getGuiScale()) : 2;
        return Math.max(0, Math.min(3, g - 1));
    }

    public static Style uiStyleForScale() {
        return UI_SCALE_STYLES[guiScaleIndex()];
    }

    public static Style uiSmallStyleForScale() {
        return UI_SMALL_SCALE_STYLES[guiScaleIndex()];
    }

    public static Style brandStyleForScale() {
        return BRAND_SCALE_STYLES[guiScaleIndex()];
    }

    public static Component brand(String value) {
        return Component.literal(value).withStyle(brandStyleForScale());
    }

    public static void brand(GuiGraphicsExtractor context, Component value, int x, int y, int color) {
        context.text(textRenderer(), value, x, y, color, false);
    }

    public static void brand(GuiGraphicsExtractor context, String value, int x, int y, int color) {
        context.text(textRenderer(), brand(value), x, y, color, false);
    }

    public static int brandWidth(String value) {
        return textRenderer().width(brand(value));
    }

    public static Component ui(String value) {
        return Component.literal(value).withStyle(uiStyleForScale());
    }

    public static void ui(GuiGraphicsExtractor context, Component value, int x, int y, int color) {
        context.text(textRenderer(), value, x, y, color, false);
    }

    public static void ui(GuiGraphicsExtractor context, String value, int x, int y, int color) {
        context.text(textRenderer(), ui(value), x, y, color, false);
    }

    public static int uiWidth(String value) {
        return textRenderer().width(ui(value));
    }

    public static Component uiSmall(String value) {
        return Component.literal(value).withStyle(uiSmallStyleForScale());
    }

    public static void uiSmall(GuiGraphicsExtractor context, Component value, int x, int y, int color) {
        context.text(textRenderer(), value, x, y, color, false);
    }

    public static void uiSmall(GuiGraphicsExtractor context, String value, int x, int y, int color) {
        context.text(textRenderer(), uiSmall(value), x, y, color, false);
    }

    public static int uiSmallWidth(String value) {
        return textRenderer().width(uiSmall(value));
    }

    public static Component uiSemi(String value) {
        return Component.literal(value).withStyle(uiStyleForScale());
    }

    public static void uiSemi(GuiGraphicsExtractor context, Component value, int x, int y, int color) {
        context.text(textRenderer(), value, x, y, color, false);
    }

    public static void uiSemi(GuiGraphicsExtractor context, String value, int x, int y, int color) {
        context.text(textRenderer(), uiSemi(value), x, y, color, false);
    }

    public static int uiSemiWidth(String value) {
        return textRenderer().width(uiSemi(value));
    }

    public static Component icon(String glyph) {
        return Component.literal(glyph).withStyle(ICON_STYLE);
    }

    public static Component iconLg(String glyph) {
        return Component.literal(glyph).withStyle(ICON_LG_STYLE);
    }

    /** Renders the crisp transparent Jayver logo mark downsampled 1:1 in physical pixels. */
    public static void logo(GuiGraphicsExtractor context, int x, int y, int size) {
        logo(context, x, y, size, 0xFFFFFFFF);
    }

    public static void logo(GuiGraphicsExtractor context, int x, int y, int size, int tintArgb) {
        if (dev.jayver.client.fabric26.ui.JayverLogoCache.draw(
                context, dev.jayver.client.fabric26.ui.JayverLogoCache.LOGO_MARK, x, y, size, tintArgb)) {
            return;
        }
        context.blit(RenderPipelines.GUI_TEXTURED, LOGO, x, y, 0F, 0F,
                size, size, LOGO_SRC, LOGO_SRC, LOGO_SRC, LOGO_SRC, tintArgb);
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
    public static final int MC_ACCENT_DARK = 0xFF1D4ED8;
    public static final int MC_WARN = 0xFFFBBF24;
    public static final int MC_DANGER = 0xFFF87171;
    public static final int MC_TEXT = 0xFFFFFFFF;
    public static final int MC_TEXT_LORE = 0xFFA8B0BF;
    public static final int MC_TEXT_SUBTLE = 0xFF7C8596;

    /** Crisp pixel-aligned beveled dark-MC frame (outer #0B0C10, inner highlight/shadow). */
    public static void bevelPanel(GuiGraphicsExtractor ctx, int x, int y, int w, int h, int fill) {
        ctx.fill(x, y, x + w, y + h, MC_OUTER_BORDER);
        ctx.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        // Inner top/left highlight, bottom/right shadow.
        ctx.fill(x + 1, y + 1, x + w - 1, y + 2, MC_HIGHLIGHT);
        ctx.fill(x + 1, y + 1, x + 2, y + h - 1, MC_HIGHLIGHT);
        ctx.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, MC_SHADOW);
        ctx.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, MC_SHADOW);
    }

    /** Recessed dark-MC list well / input box (inverted bevel). */
    public static void bevelWell(GuiGraphicsExtractor ctx, int x, int y, int w, int h, boolean focused) {
        ctx.fill(x, y, x + w, y + h, focused ? MC_ACCENT : MC_OUTER_BORDER);
        ctx.fill(x + 1, y + 1, x + w - 1, y + h - 1, MC_WELL);
        // Inverted bevel: shadow top/left, subtle highlight bottom/right.
        ctx.fill(x + 1, y + 1, x + w - 1, y + 2, 0xFF07080B);
        ctx.fill(x + 1, y + 1, x + 2, y + h - 1, 0xFF07080B);
        ctx.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0xFF232732);
        ctx.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, 0xFF232732);
    }

    /** Dark-MC slot/card/button with crisp bevel and optional active 2px accent bar. */
    public static void bevelSlot(GuiGraphicsExtractor ctx, int x, int y, int w, int h, boolean hover, boolean active) {
        int fill = active ? MC_SLOT_ACTIVE : (hover ? MC_SLOT_HOVER : MC_SLOT);
        bevelPanel(ctx, x, y, w, h, fill);
        if (active) {
            ctx.fill(x + 1, y + 2, x + 3, y + h - 2, MC_ACCENT);
        }
    }

    /** Crisp native MC text with drop shadow. */
    public static void mcText(GuiGraphicsExtractor ctx, String value, int x, int y, int color) {
        ctx.text(textRenderer(), value, x, y, color, true);
    }

    public static int mcWidth(String value) {
        return textRenderer().width(value);
    }
}
