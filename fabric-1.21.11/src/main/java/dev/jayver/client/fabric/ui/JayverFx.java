package dev.jayver.client.fabric.ui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import dev.jayver.client.core.ui.Ease;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * Clean-room high-DPI UI rendering engine (Yarn 1.21.11).
 */
public final class JayverFx {

    public static final Identifier ICONS_FONT = Identifier.of("jayver", "icons");
    public static final String ICON_PERSON = "\uF0D3";
    public static final String ICON_GROUP = "\uEA21";
    public static final String ICON_SETTINGS = "\uE8B8";
    public static final String ICON_PUBLIC = "\uE80B";
    public static final String ICON_GRID = "\uE9B0";
    public static final String ICON_DASHBOARD = "\uE871";
    public static final String ICON_TUNE = "\uE429";
    public static final String ICON_POWER = "\uF8C7";
    public static final String ICON_CROWN = "\uE7AF";
    public static final String ICON_SEARCH = "\uEF7A";
    public static final String ICON_KEYBOARD = "\uE312";
    public static final String ICON_IMAGE = "\uE3F4";
    public static final String ICON_CLOSE = "\uE5CD";
    public static final String ICON_CHEVRON_RIGHT = "\uE5CC";
    public static final String ICON_EXPAND_MORE = "\uE5CF";
    public static final String ICON_WARNING = "\uF083";
    public static final String ICON_CHECK = "\uE668";
    public static final String ICON_RESTART = "\uF053";
    public static final String ICON_SHIELD = "\uE9E0";
    public static final String ICON_SPEED = "\uE9E4";
    public static final String ICON_VISIBILITY = "\uE8F4";
    public static final String ICON_PALETTE = "\uE40A";

    private static final Map<Long, Identifier> FILL_CACHE = new HashMap<>();
    private static final Map<Long, Identifier> RING_CACHE = new HashMap<>();
    private static final Map<Long, Identifier> SHADOW_CACHE = new HashMap<>();

    private JayverFx() {
    }

    public static float guiScale() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null) {
            return 1.0f;
        }
        return (float) Math.max(1.0, mc.getWindow().getScaleFactor());
    }

    public static void pixelSpace(DrawContext ctx, Runnable draw) {
        float scale = guiScale();
        var m = ctx.getMatrices();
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

    public static void shadow(DrawContext ctx, float x, float y, float w, float h,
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
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.scale(1.0f / scale, 1.0f / scale);
        blit9Slice(ctx, tex, texSize, r + sp, corner, sx, sy, sw, sh, argb);
        m.popMatrix();
    }

    public static void roundedFill(DrawContext ctx, float x, float y, float w, float h,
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
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.scale(1.0f / scale, 1.0f / scale);
        drawFilledPhysical(ctx, rx, ry, rw, rh, r, argb);
        m.popMatrix();
    }

    public static void roundedGradientBorder(DrawContext ctx, float x, float y, float w, float h,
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
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.scale(1.0f / scale, 1.0f / scale);
        drawGradientRingPhysical(ctx, rx, ry, rw, rh, r, st, topArgb, bottomArgb);
        m.popMatrix();
    }

    public static void tactileButton(DrawContext ctx, float x, float y, float w, float h,
                                     float radiusLogical, float hoverT, float pressT) {
        float scale = guiScale();
        int rx = px(x, scale);
        int ry = px(y, scale);
        int rw = Math.max(4, px(w, scale));
        int rh = Math.max(4, px(h, scale));
        int r = Math.max(2, Math.min(px(radiusLogical, scale), Math.min(rw / 2, rh / 2)));
        int stroke = scale >= 3.0f ? 2 : 1;

        float ht = Math.max(0.0f, Math.min(1.0f, hoverT));
        float pt = Math.max(0.0f, Math.min(1.0f, pressT));

        int shadowAlpha = Math.round(78 + ht * 32 - pt * 26);
        int sp = Math.max(2, px(4.0f - pt * 1.5f, scale));
        int fill = Ease.lerpColor(0xB80C0F15, 0xD4171D28, ht);
        fill = Ease.lerpColor(fill, 0xE60F131B, pt);

        int topBorder = Ease.lerpColor(0x2EFFFFFF, 0x5AFFFFFF, ht);
        topBorder = Ease.lerpColor(topBorder, 0x38FFFFFF, pt);
        int botBorder = Ease.lerpColor(0x10FFFFFF, 0x22FFFFFF, ht);
        botBorder = Ease.lerpColor(botBorder, 0x0EFFFFFF, pt);

        var m = ctx.getMatrices();
        m.pushMatrix();
        m.scale(1.0f / scale, 1.0f / scale);

        int syOff = Math.max(1, Math.round(scale * (1.0f - pt * 0.5f)));
        blit9Slice(ctx, shadowTex(r, sp), (r + sp) * 2 + 2, r + sp,
                Math.min(r + sp, Math.min((rw + sp * 2) / 2, (rh + sp * 2) / 2)),
                rx - sp, ry - sp + syOff, rw + sp * 2, rh + sp * 2, shadowAlpha << 24);
        drawFilledPhysical(ctx, rx, ry, rw, rh, r, fill);
        drawGradientRingPhysical(ctx, rx, ry, rw, rh, r, stroke, topBorder, botBorder);

        int sheenW = rw - r * 2;
        if (sheenW > 2) {
            int sheenAlpha = Math.round(14 + ht * 16 - pt * 8);
            ctx.fill(rx + r, ry + stroke, rx + r + sheenW, ry + stroke + 1, (sheenAlpha << 24) | 0x00FFFFFF);
        }

        m.popMatrix();
    }

    public static void tactilePanel(DrawContext ctx, float x, float y, float w, float h, float radiusLogical) {
        float scale = guiScale();
        int rx = px(x, scale);
        int ry = px(y, scale);
        int rw = Math.max(6, px(w, scale));
        int rh = Math.max(6, px(h, scale));
        int r = Math.max(3, Math.min(px(radiusLogical, scale), Math.min(rw / 2, rh / 2)));
        int sp = Math.max(4, px(8.0f, scale));
        int stroke = scale >= 3.0f ? 2 : 1;

        var m = ctx.getMatrices();
        m.pushMatrix();
        m.scale(1.0f / scale, 1.0f / scale);
        blit9Slice(ctx, shadowTex(r, sp), (r + sp) * 2 + 2, r + sp,
                Math.min(r + sp, Math.min((rw + sp * 2) / 2, (rh + sp * 2) / 2)),
                rx - sp, ry - sp + Math.round(scale * 2), rw + sp * 2, rh + sp * 2, 0x6E000000);
        drawFilledPhysical(ctx, rx, ry, rw, rh, r, 0xEA0C0E13);
        drawGradientRingPhysical(ctx, rx, ry, rw, rh, r, stroke, 0x33FFFFFF, 0x12FFFFFF);
        m.popMatrix();
    }

    public static void icon(DrawContext ctx, String glyph, int x, int y, int color) {
        if (glyph == null || glyph.isEmpty()) {
            return;
        }
        Text comp = Text.literal(glyph).styled(s -> s.withFont(new StyleSpriteSource.Font(ICONS_FONT)));
        ctx.drawText(MinecraftClient.getInstance().textRenderer, comp, x, y, color, false);
    }

    public static void iconCentered(DrawContext ctx, String glyph, int boxX, int boxY, int boxW, int boxH, int color) {
        TextRenderer font = MinecraftClient.getInstance().textRenderer;
        Text comp = Text.literal(glyph).styled(s -> s.withFont(new StyleSpriteSource.Font(ICONS_FONT)));
        int gw = font.getWidth(comp);
        ctx.drawText(font, comp, boxX + (boxW - gw) / 2, boxY + (boxH - 8) / 2, color, false);
    }

    private static void drawFilledPhysical(DrawContext ctx, int x, int y, int w, int h, int r, int argb) {
        if (r <= 0) {
            ctx.fill(x, y, x + w, y + h, argb);
            return;
        }
        Identifier disc = fillDisc(r);
        int tex = r * 2;
        int innerW = w - 2 * r;
        int innerH = h - 2 * r;
        // 9 mutually exclusive tiles — zero overlap.
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, disc, x, y, 0F, 0F, r, r, r, r, tex, tex, argb);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, disc, x + w - r, y, (float) r, 0F, r, r, r, r, tex, tex, argb);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, disc, x, y + h - r, 0F, (float) r, r, r, r, r, tex, tex, argb);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, disc, x + w - r, y + h - r, (float) r, (float) r, r, r, r, r, tex, tex, argb);
        if (innerW > 0) {
            ctx.fill(x + r, y, x + w - r, y + r, argb);
            ctx.fill(x + r, y + h - r, x + w - r, y + h, argb);
        }
        if (innerH > 0) {
            ctx.fill(x, y + r, x + r, y + h - r, argb);
            ctx.fill(x + w - r, y + r, x + w, y + h - r, argb);
        }
        if (innerW > 0 && innerH > 0) {
            ctx.fill(x + r, y + r, x + w - r, y + h - r, argb);
        }
    }

    private static void drawGradientRingPhysical(DrawContext ctx, int x, int y, int w, int h,
                                                 int r, int stroke, int topArgb, int botArgb) {
        Identifier ring = ringDisc(r, stroke);
        int tex = r * 2;
        int innerW = w - 2 * r;
        int innerH = h - 2 * r;
        // 8 mutually exclusive tiles — zero overlap.
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, ring, x, y, 0F, 0F, r, r, r, r, tex, tex, topArgb);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, ring, x + w - r, y, (float) r, 0F, r, r, r, r, tex, tex, topArgb);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, ring, x, y + h - r, 0F, (float) r, r, r, r, r, tex, tex, botArgb);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, ring, x + w - r, y + h - r, (float) r, (float) r, r, r, r, r, tex, tex, botArgb);
        if (innerW > 0) {
            ctx.fill(x + r, y, x + w - r, y + stroke, topArgb);
            ctx.fill(x + r, y + h - stroke, x + w - r, y + h, botArgb);
        }
        if (innerH > 0) {
            ctx.fillGradient(x, y + r, x + stroke, y + h - r, topArgb, botArgb);
            ctx.fillGradient(x + w - stroke, y + r, x + w, y + h - r, topArgb, botArgb);
        }
    }

    private static void blit9Slice(DrawContext ctx, Identifier tex, int texSize, int sc, int c,
                                   int x, int y, int w, int h, int argb) {
        int e = texSize - 2 * sc;
        int ex = w - 2 * c;
        int ey = h - 2 * c;
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, tex, x, y, 0F, 0F, c, c, sc, sc, texSize, texSize, argb);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, tex, x + w - c, y, (float) (texSize - sc), 0F, c, c, sc, sc, texSize, texSize, argb);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, tex, x, y + h - c, 0F, (float) (texSize - sc), c, c, sc, sc, texSize, texSize, argb);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, tex, x + w - c, y + h - c, (float) (texSize - sc), (float) (texSize - sc), c, c, sc, sc, texSize, texSize, argb);
        if (e > 0) {
            if (ex > 0) {
                ctx.drawTexture(RenderPipelines.GUI_TEXTURED, tex, x + c, y, (float) sc, 0F, ex, c, e, sc, texSize, texSize, argb);
                ctx.drawTexture(RenderPipelines.GUI_TEXTURED, tex, x + c, y + h - c, (float) sc, (float) (texSize - sc), ex, c, e, sc, texSize, texSize, argb);
            }
            if (ey > 0) {
                ctx.drawTexture(RenderPipelines.GUI_TEXTURED, tex, x, y + c, 0F, (float) sc, c, ey, sc, e, texSize, texSize, argb);
                ctx.drawTexture(RenderPipelines.GUI_TEXTURED, tex, x + w - c, y + c, (float) (texSize - sc), (float) sc, c, ey, sc, e, texSize, texSize, argb);
            }
            if (ex > 0 && ey > 0) {
                ctx.drawTexture(RenderPipelines.GUI_TEXTURED, tex, x + c, y + c, (float) sc, (float) sc, ex, ey, e, e, texSize, texSize, argb);
            }
        }
    }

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
                img.setColorArgb(px, py, (Math.round(a * 255.0f) << 24) | 0x00FFFFFF);
            }
        }
        Identifier id = Identifier.of("jayver", "dynamic/fx_fill_" + r);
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
                img.setColorArgb(px, py, (Math.round(a * 255.0f) << 24) | 0x00FFFFFF);
            }
        }
        Identifier id = Identifier.of("jayver", "dynamic/fx_ring_" + r + "_" + stroke);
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
                float a = t * t * (3.0f - 2.0f * t);
                img.setColorArgb(px, py, (Math.round(a * 255.0f) << 24) | 0x00FFFFFF);
            }
        }
        Identifier id = Identifier.of("jayver", "dynamic/fx_shadow_" + r + "_" + spread);
        registerNearest(id, "jayver_fx_shadow_" + r + "_" + spread, img);
        SHADOW_CACHE.put(key, id);
        return id;
    }

    private static void registerNearest(Identifier id, String label, NativeImage img) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null) {
            mc.getTextureManager().registerTexture(id, new NearestClampedTexture(label, img));
        }
    }

    private static final class NearestClampedTexture extends NativeImageBackedTexture {
        NearestClampedTexture(String label, NativeImage image) {
            super(() -> label, image);
            this.sampler = RenderSystem.getSamplerCache().get(
                    AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
                    FilterMode.NEAREST, FilterMode.NEAREST, false);
        }
    }
}
