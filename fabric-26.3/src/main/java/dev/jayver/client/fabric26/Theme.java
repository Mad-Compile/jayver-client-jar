package dev.jayver.client.fabric26;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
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

    private Theme() {
    }

    /** Draws a smoked-glass pill: panel, 1px border and top specular edge. */
    public static void pill(GuiGraphicsExtractor context, int x, int y, int width, int height, boolean hover) {
        int bg = hover ? GLASS_PANEL_HOVER : GLASS_PANEL;
        context.fill(x, y, x + width, y + height, bg);
        context.fill(x, y, x + width, y + 1, GLASS_BORDER);
        context.fill(x, y + height - 1, x + width, y + height, GLASS_BORDER);
        context.fill(x, y, x + 1, y + height, GLASS_BORDER);
        context.fill(x + width - 1, y, x + width, y + height, GLASS_BORDER);
        if (height > 3) {
            context.fill(x + 1, y + 1, x + width - 1, y + 2, GLASS_SPECULAR);
        }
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
    // Jayver UI font (assets/jayver/font/jayver.json — Poppins geometric
    // sans with a minecraft:default fallback for glyphs it lacks).
    // ------------------------------------------------------------------

    public static final Identifier UI_FONT = Identifier.fromNamespaceAndPath("jayver", "jayver");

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
