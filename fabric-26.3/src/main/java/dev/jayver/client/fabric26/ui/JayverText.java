package dev.jayver.client.fabric26.ui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import dev.jayver.client.fabric26.Theme;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Zero-allocation steady-state physical-pixel text and icon renderer backed by
 * {@code 512x512} {@link DynamicTexture} atlas pages populated from
 * {@link JayverGlyphs} (FreeType 2.15.0).
 *
 * <p>Every glyph is rasterized at its exact integer monitor pixel size and
 * blitted 1:1 inside {@link JayverFx}'s physical framebuffer pixel space
 * ({@code scale(1/guiScale)}) with {@link FilterMode#NEAREST} so vertical stems
 * never drop or smear under fractional {@link JayverDisplaySpace} scales.</p>
 */
public final class JayverText {

    public static final int MEDIUM = JayverGlyphs.FACE_MEDIUM;
    public static final int SEMIBOLD = JayverGlyphs.FACE_SEMIBOLD;
    public static final int BOLD = JayverGlyphs.FACE_BOLD;
    public static final int ICONS = JayverGlyphs.FACE_ICONS;

    private static final int ATLAS_SIZE = 512;
    private static final int PAD = 1;

    private static final class AtlasPage {
        final Identifier texId;
        final NativeImage image;
        final DynamicTexture texture;
        int cursorX = PAD;
        int cursorY = PAD;
        int shelfH;
        boolean dirty;

        AtlasPage(int index) {
            this.texId = Identifier.fromNamespaceAndPath("jayver", "dynamic/glyph_atlas_" + index);
            this.image = new NativeImage(NativeImage.Format.RGBA, ATLAS_SIZE, ATLAS_SIZE, true);
            this.texture = new NearestAtlasTexture("jayver_glyph_atlas_" + index, this.image);
            Minecraft mc = Minecraft.getInstance();
            if (mc != null) {
                mc.getTextureManager().register(this.texId, this.texture);
            }
        }

        boolean tryPack(int w, int h, int[] outUv) {
            if (w + PAD * 2 > ATLAS_SIZE || h + PAD * 2 > ATLAS_SIZE) {
                return false;
            }
            if (cursorX + w + PAD > ATLAS_SIZE) {
                cursorX = PAD;
                cursorY += shelfH + PAD;
                shelfH = 0;
            }
            if (cursorY + h + PAD > ATLAS_SIZE) {
                return false;
            }
            outUv[0] = cursorX;
            outUv[1] = cursorY;
            cursorX += w + PAD;
            if (h > shelfH) {
                shelfH = h;
            }
            return true;
        }
    }

    private static final class GlyphEntry {
        final AtlasPage page;
        final int u, v, w, h;
        final int bearingX, bearingY;
        final float advanceX;
        final boolean missing;

        GlyphEntry(AtlasPage page, int u, int v, int w, int h,
                   int bearingX, int bearingY, float advanceX, boolean missing) {
            this.page = page;
            this.u = u;
            this.v = v;
            this.w = w;
            this.h = h;
            this.bearingX = bearingX;
            this.bearingY = bearingY;
            this.advanceX = advanceX;
            this.missing = missing;
        }
    }

    private static final class NearestAtlasTexture extends DynamicTexture {
        NearestAtlasTexture(String label, NativeImage image) {
            super(() -> label, image);
            this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        }
    }

    private static final List<AtlasPage> PAGES = new ArrayList<>(4);
    private static final Long2ObjectOpenHashMap<GlyphEntry> GLYPHS = new Long2ObjectOpenHashMap<>(1024);
    private static final JayverGlyphs.RasterOut RASTER = new JayverGlyphs.RasterOut();
    private static final int[] PACK_UV = new int[2];

    // Locked screen base scale during fade/press animations to avoid mid-transition raster churn.
    private static float baseScaleOverride;

    private JayverText() {
    }

    /**
     * Locks the rasterization pixel size to the screen's steady scale while allowing
     * positions to track open-fade/press transforms smoothly. Always pair with {@link #endScale()}.
     */
    public static void beginScale(float steadyScale) {
        baseScaleOverride = steadyScale > 0.01f ? steadyScale : 0.0f;
    }

    public static void endScale() {
        baseScaleOverride = 0.0f;
    }

    public static float currentBaseScale() {
        return baseScaleOverride > 0.01f ? baseScaleOverride : JayverDisplaySpace.normalizedScale();
    }

    /** Computes exact integer physical pixel size for a logical font height. */
    public static int physicalPx(float logicalSize, float baseScale) {
        return Math.max(6, Math.min(128, Math.round(logicalSize * baseScale)));
    }

    /** Optically centers cap-height inside {@code [boxY, boxY + boxH]} in logical units, returning baseline Y. */
    public static float centerBaselineY(int faceId, float logicalSize, float boxY, float boxH) {
        float scale = currentBaseScale();
        JayverGlyphs.SizeMetrics m = JayverGlyphs.metrics(faceId, physicalPx(logicalSize, scale));
        if (m == null) {
            return boxY + (boxH + logicalSize * 0.72f) * 0.5f;
        }
        float capLogical = m.capHeightPx / scale;
        return boxY + (boxH + capLogical) * 0.5f;
    }

    /** Optically centers a Material Symbols glyph inside {@code [boxY, boxY + boxH]}, returning baseline Y. */
    public static float iconCenterBaselineY(float logicalSize, float boxY, float boxH) {
        float scale = currentBaseScale();
        JayverGlyphs.SizeMetrics m = JayverGlyphs.metrics(ICONS, physicalPx(logicalSize, scale));
        if (m == null) {
            return boxY + (boxH + logicalSize * 0.85f) * 0.5f;
        }
        return boxY + boxH * 0.5f + m.iconCenterYOffsetPx / scale;
    }

    /** Measures text width in logical units using exact FreeType advances and kerning. */
    public static float width(int faceId, CharSequence text, float logicalSize) {
        return width(faceId, text, logicalSize, currentBaseScale());
    }

    public static float width(int faceId, CharSequence text, float logicalSize, float baseScale) {
        if (text == null || text.isEmpty()) {
            return 0.0f;
        }
        if (!JayverGlyphs.isAvailable()) {
            Font f = Theme.textRenderer();
            return f.width(text.toString()) * (logicalSize / 9.0f);
        }
        int physPx = physicalPx(logicalSize, baseScale);
        JayverGlyphs.SizeMetrics m = JayverGlyphs.metrics(faceId, physPx);
        if (m == null) {
            Font f = Theme.textRenderer();
            return f.width(text.toString()) * (logicalSize / 9.0f);
        }
        float penPx = 0.0f;
        int prevCp = 0;
        int len = text.length();
        for (int i = 0; i < len; ) {
            int cp = Character.codePointAt(text, i);
            i += Character.charCount(cp);
            if (prevCp != 0) {
                penPx += JayverGlyphs.kerningPx(m, prevCp, cp);
            }
            float adv = JayverGlyphs.asciiAdvancePx(m, cp);
            if (adv >= 0.0f) {
                penPx += adv;
            } else {
                GlyphEntry g = getOrPack(faceId, cp, physPx, 0);
                penPx += g != null ? g.advanceX : 0.0f;
            }
            prevCp = cp;
        }
        return penPx / baseScale;
    }

    /** Trims {@code text} with ellipsis to fit within {@code maxWidthLogical}. */
    public static String trim(int faceId, String text, float logicalSize, float maxWidthLogical) {
        if (text == null || text.isEmpty() || width(faceId, text, logicalSize) <= maxWidthLogical) {
            return text == null ? "" : text;
        }
        String out = text;
        while (out.length() > 1 && width(faceId, out + "\u2026", logicalSize) > maxWidthLogical) {
            out = out.substring(0, out.length() - 1);
        }
        return out + "\u2026";
    }

    /** Draws text left-aligned at logical {@code (x, baselineY)} in 1:1 physical pixels. */
    public static void draw(GuiGraphicsExtractor ctx, int faceId, CharSequence text,
                            float x, float baselineY, float logicalSize, int argb) {
        if (text == null || text.isEmpty() || (argb >>> 24) == 0) {
            return;
        }
        if (!JayverGlyphs.isAvailable() || !RenderSystem.isOnRenderThread()) {
            fallbackDraw(ctx, faceId, text, x, baselineY - logicalSize * 0.72f, logicalSize, argb);
            return;
        }
        float gui = JayverFx.guiScale();
        float s = JayverFx.activeScale(ctx, gui);
        float tx = JayverFx.activeTx(ctx, gui);
        float ty = JayverFx.activeTy(ctx, gui);
        float baseScale = baseScaleOverride > 0.01f ? baseScaleOverride : s;
        int physPx = physicalPx(logicalSize, baseScale);
        JayverGlyphs.SizeMetrics m = JayverGlyphs.metrics(faceId, physPx);
        if (m == null) {
            fallbackDraw(ctx, faceId, text, x, baselineY - logicalSize * 0.72f, logicalSize, argb);
            return;
        }

        float penX = tx + x * s;
        int baseY = Math.round(ty + baselineY * s);
        // If animating under a transient scale (modal open fade or button press), scale advances proportionally.
        float advScale = (baseScaleOverride > 0.01f && Math.abs(s - baseScale) > 0.005f) ? (s / baseScale) : 1.0f;

        JayverFx.enterPhysical(ctx, gui);
        try {
            int prevCp = 0;
            int len = text.length();
            for (int i = 0; i < len; ) {
                int cp = Character.codePointAt(text, i);
                i += Character.charCount(cp);
                if (prevCp != 0) {
                    penX += JayverGlyphs.kerningPx(m, prevCp, cp) * advScale;
                }
                int floorX = (int) Math.floor(penX);
                int phase = Math.round((penX - floorX) * 4.0f);
                if (phase >= 4) {
                    phase = 0;
                    floorX++;
                }
                GlyphEntry g = getOrPack(faceId, cp, physPx, phase);
                if (g != null && !g.missing) {
                    if (g.w > 0 && g.h > 0) {
                        ctx.blit(RenderPipelines.GUI_TEXTURED, g.page.texId,
                                floorX + g.bearingX, baseY - g.bearingY,
                                (float) g.u, (float) g.v, g.w, g.h, g.w, g.h,
                                ATLAS_SIZE, ATLAS_SIZE, argb);
                    }
                    penX += g.advanceX * advScale;
                }
                prevCp = cp;
            }
            flushDirtyPages();
        } finally {
            ctx.pose().popMatrix();
        }
    }

    /** Draws text vertically centered (by cap height) in {@code [boxY, boxY + boxH]}. */
    public static void drawVCentered(GuiGraphicsExtractor ctx, int faceId, CharSequence text,
                                     float logicalSize, float x, float boxY, float boxH, int argb) {
        draw(ctx, faceId, text, x, centerBaselineY(faceId, logicalSize, boxY, boxH), logicalSize, argb);
    }

    /** Draws text horizontally and vertically centered inside {@code [boxX, boxY, boxW, boxH]}. */
    public static void drawCentered(GuiGraphicsExtractor ctx, int faceId, CharSequence text,
                                    float logicalSize, float boxX, float boxY, float boxW, float boxH, int argb) {
        float tw = width(faceId, text, logicalSize);
        float x = boxX + (boxW - tw) * 0.5f;
        drawVCentered(ctx, faceId, text, logicalSize, x, boxY, boxH, argb);
    }

    /** Draws a crisp Material Symbols Rounded icon at logical {@code (x, baselineY)}. */
    public static void icon(GuiGraphicsExtractor ctx, CharSequence glyph,
                            float x, float baselineY, float logicalSize, int argb) {
        draw(ctx, ICONS, glyph, x, baselineY, logicalSize, argb);
    }

    /** Draws a crisp Material Symbols Rounded icon centered both ways in {@code [boxX, boxY, boxW, boxH]}. */
    public static void iconCentered(GuiGraphicsExtractor ctx, CharSequence glyph,
                                    float logicalSize, float boxX, float boxY, float boxW, float boxH, int argb) {
        float gw = width(ICONS, glyph, logicalSize);
        float x = boxX + (boxW - gw) * 0.5f;
        draw(ctx, ICONS, glyph, x, iconCenterBaselineY(logicalSize, boxY, boxH), logicalSize, argb);
    }

    private static GlyphEntry getOrPack(int faceId, int codepoint, int physPx, int phase) {
        long key = (((long) (faceId & 3)) << 33)
                | (((long) (physPx & 0x3FF)) << 23)
                | (((long) (phase & 3)) << 21)
                | (codepoint & 0x1FFFFFL);
        GlyphEntry existing = GLYPHS.get(key);
        if (existing != null) {
            return existing;
        }
        JayverGlyphs.rasterize(faceId, codepoint, physPx, phase, RASTER);
        if (!RASTER.ok || RASTER.missing) {
            GlyphEntry miss = new GlyphEntry(null, 0, 0, 0, 0, 0, 0, 0.0f, true);
            GLYPHS.put(key, miss);
            return miss;
        }
        if (RASTER.width <= 0 || RASTER.height <= 0) {
            GlyphEntry space = new GlyphEntry(null, 0, 0, 0, 0, 0, 0, RASTER.advanceX, false);
            GLYPHS.put(key, space);
            return space;
        }

        AtlasPage target = null;
        for (int i = 0; i < PAGES.size(); i++) {
            AtlasPage p = PAGES.get(i);
            if (p.tryPack(RASTER.width, RASTER.height, PACK_UV)) {
                target = p;
                break;
            }
        }
        if (target == null) {
            target = new AtlasPage(PAGES.size());
            PAGES.add(target);
            if (!target.tryPack(RASTER.width, RASTER.height, PACK_UV)) {
                GlyphEntry tooBig = new GlyphEntry(null, 0, 0, 0, 0, 0, 0, RASTER.advanceX, true);
                GLYPHS.put(key, tooBig);
                return tooBig;
            }
        }

        int u = PACK_UV[0];
        int v = PACK_UV[1];
        int w = RASTER.width;
        int h = RASTER.height;
        byte[] alpha = RASTER.alpha;
        NativeImage img = target.image;
        for (int row = 0; row < h; row++) {
            int srcOff = row * w;
            int dy = v + row;
            for (int col = 0; col < w; col++) {
                int a = alpha[srcOff + col] & 0xFF;
                img.setPixel(u + col, dy, (a << 24) | 0x00FFFFFF);
            }
        }
        target.dirty = true;
        GlyphEntry entry = new GlyphEntry(target, u, v, w, h, RASTER.bearingX, RASTER.bearingY, RASTER.advanceX, false);
        GLYPHS.put(key, entry);
        return entry;
    }

    private static void flushDirtyPages() {
        for (int i = 0; i < PAGES.size(); i++) {
            AtlasPage p = PAGES.get(i);
            if (p.dirty) {
                p.dirty = false;
                p.texture.upload();
            }
        }
    }

    private static void fallbackDraw(GuiGraphicsExtractor ctx, int faceId, CharSequence text,
                                     float x, float y, float logicalSize, int argb) {
        Font font = Theme.textRenderer();
        float scale = logicalSize / 9.0f;
        var m = ctx.pose();
        m.pushMatrix();
        m.translate(x, y);
        m.scale(scale, scale);
        String s = text.toString();
        if (faceId == ICONS) {
            ctx.text(font, net.minecraft.network.chat.Component.literal(s).withStyle(Theme.ICON_STYLE), 0, 0, argb, false);
        } else if (faceId == BOLD) {
            ctx.text(font, net.minecraft.network.chat.Component.literal(s).withStyle(Theme.brandStyleForScale()), 0, 0, argb, false);
        } else {
            ctx.text(font, net.minecraft.network.chat.Component.literal(s).withStyle(Theme.uiStyleForScale()), 0, 0, argb, false);
        }
        m.popMatrix();
    }

    /** Releases all atlas GPU textures and shuts down FreeType cleanly. */
    public static void shutdown() {
        Minecraft mc = Minecraft.getInstance();
        for (int i = 0; i < PAGES.size(); i++) {
            AtlasPage p = PAGES.get(i);
            if (mc != null && RenderSystem.isOnRenderThread()) {
                mc.getTextureManager().release(p.texId);
            } else {
                p.texture.close();
            }
        }
        PAGES.clear();
        GLYPHS.clear();
        JayverGlyphs.shutdown();
    }
}
