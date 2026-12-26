package dev.jayver.client.fabric26.ui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Premultiplied-alpha separable Lanczos-3 downsampler and 1:1 physical-pixel
 * cache for Jayver logos and monochrome UI PNG icons (MC 26.3).
 *
 * <p>Prevents nearest-neighbor crunching when scaling 256×256 logo marks or
 * 120×120 icons down to 13–58 physical pixels. Each {@code (assetId, physPx)}
 * texture is rasterized once and blitted 1:1 inside {@link JayverFx}'s physical
 * framebuffer coordinate space with zero dark edge halos.</p>
 */
public final class JayverLogoCache {

    public static final Identifier LOGO_MARK =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/logo_mark.png");
    public static final Identifier LOGO_BADGE =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/jayver_logo.png");
    public static final Identifier ICON_KEYBOARD =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/icon_keyboard.png");

    private static final double LANCZOS_A = 3.0;
    private static final Map<Identifier, Int2ObjectOpenHashMap<Identifier>> CACHE = new HashMap<>(48);
    private static final Map<Identifier, NativeImage> SOURCE_CACHE = new HashMap<>(16);
    private static ResourceManager lastRm;

    private JayverLogoCache() {
    }

    /** Clears cached textures on resource reload (safe on render thread). */
    public static void clear() {
        Minecraft mc = Minecraft.getInstance();
        boolean onRender = RenderSystem.isOnRenderThread();
        for (Int2ObjectOpenHashMap<Identifier> sizes : CACHE.values()) {
            for (Identifier id : sizes.values()) {
                if (mc != null && onRender) {
                    mc.getTextureManager().release(id);
                }
            }
        }
        CACHE.clear();
        for (NativeImage img : SOURCE_CACHE.values()) {
            img.close();
        }
        SOURCE_CACHE.clear();
        lastRm = null;
    }

    /** Draws the clean transparent Jayver mark ({@code logo_mark.png}) in 1:1 physical pixels. */
    public static void drawMark(GuiGraphicsExtractor ctx, float x, float y, float sizeLogical, int tintArgb) {
        draw(ctx, LOGO_MARK, x, y, sizeLogical, tintArgb);
    }

    /** Draws any cached transparent PNG downsampled to exact physical pixel size. */
    public static boolean draw(GuiGraphicsExtractor ctx, Identifier assetId,
                               float x, float y, float sizeLogical, int tintArgb) {
        if (assetId == null || sizeLogical <= 0.0f || (tintArgb >>> 24) == 0) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getResourceManager() == null || !RenderSystem.isOnRenderThread()) {
            return false;
        }
        float gui = JayverFx.guiScale();
        float s = JayverFx.activeScale(ctx, gui);
        float tx = JayverFx.activeTx(ctx, gui);
        float ty = JayverFx.activeTy(ctx, gui);
        float baseScale = JayverText.currentBaseScale();
        // Snap target size to steady base scale so fade/press animations don't spawn extra mip textures.
        int physSize = Math.max(8, Math.min(256, Math.round(sizeLogical * (s > 0.01f ? baseScale : s))));
        int drawSize = Math.max(1, Math.round(sizeLogical * s));
        int drawX = Math.round(tx + x * s);
        int drawY = Math.round(ty + y * s);

        Identifier tex = getOrBuild(mc, assetId, physSize);
        if (tex == null) {
            return false;
        }
        JayverFx.enterPhysical(ctx, gui);
        try {
            ctx.blit(RenderPipelines.GUI_TEXTURED, tex, drawX, drawY, 0F, 0F,
                    drawSize, drawSize, physSize, physSize, physSize, physSize, tintArgb);
        } finally {
            ctx.pose().popMatrix();
        }
        return true;
    }

    /** Draws a PNG centered inside a logical box at exact physical pixel size. */
    public static boolean drawCentered(GuiGraphicsExtractor ctx, Identifier assetId,
                                       float boxX, float boxY, float boxW, float boxH,
                                       float sizeLogical, int tintArgb) {
        float x = boxX + (boxW - sizeLogical) * 0.5f;
        float y = boxY + (boxH - sizeLogical) * 0.5f;
        return draw(ctx, assetId, x, y, sizeLogical, tintArgb);
    }

    private static Identifier getOrBuild(Minecraft mc, Identifier assetId, int dstSize) {
        ResourceManager rm = mc.getResourceManager();
        if (rm != lastRm) {
            clear();
            lastRm = rm;
        }
        Int2ObjectOpenHashMap<Identifier> sizes = CACHE.get(assetId);
        if (sizes != null) {
            Identifier cached = sizes.get(dstSize);
            if (cached != null) {
                return cached;
            }
        }
        NativeImage src = SOURCE_CACHE.get(assetId);
        if (src == null) {
            Optional<Resource> res = rm.getResource(assetId);
            if (res.isEmpty()) {
                return null;
            }
            try (InputStream in = res.get().open()) {
                src = NativeImage.read(in);
                SOURCE_CACHE.put(assetId, src);
            } catch (Exception ignored) {
                return null;
            }
        }
        NativeImage scaled = downsampleLanczosPremul(src, dstSize, dstSize);
        String safe = assetId.getPath().replace('/', '_').replace('.', '_');
        Identifier id = Identifier.fromNamespaceAndPath("jayver", "dynamic/scaled_" + safe + "_" + dstSize);
        mc.getTextureManager().register(id, new ClampedNearestTexture("jayver_scaled_" + safe + "_" + dstSize, scaled));
        if (sizes == null) {
            sizes = new Int2ObjectOpenHashMap<>(4);
            CACHE.put(assetId, sizes);
        }
        sizes.put(dstSize, id);
        return id;
    }

    /**
     * Separable premultiplied-alpha Lanczos-3 downsampler (widened filter support
     * proportional to downsample factor to eliminate aliasing on steep downscales).
     */
    private static NativeImage downsampleLanczosPremul(NativeImage src, int dstW, int dstH) {
        int srcW = src.getWidth();
        int srcH = src.getHeight();
        if (srcW == dstW && srcH == dstH) {
            NativeImage copy = new NativeImage(NativeImage.Format.RGBA, dstW, dstH, false);
            for (int y = 0; y < dstH; y++) {
                for (int x = 0; x < dstW; x++) {
                    copy.setPixel(x, y, src.getPixel(x, y));
                }
            }
            return copy;
        }

        float scaleX = (float) srcW / dstW;
        float scaleY = (float) srcH / dstH;
        float supportX = (float) (LANCZOS_A * Math.max(1.0f, scaleX));
        float supportY = (float) (LANCZOS_A * Math.max(1.0f, scaleY));
        float invScaleX = 1.0f / Math.max(1.0f, scaleX);
        float invScaleY = 1.0f / Math.max(1.0f, scaleY);

        // Pass 1: horizontal resample srcW x srcH -> dstW x srcH (premultiplied RGBA).
        float[] tmp = new float[dstW * srcH * 4];
        for (int dx = 0; dx < dstW; dx++) {
            float center = (dx + 0.5f) * scaleX - 0.5f;
            int minX = Math.max(0, (int) Math.floor(center - supportX));
            int maxX = Math.min(srcW - 1, (int) Math.ceil(center + supportX));
            int count = maxX - minX + 1;
            float[] weights = new float[count];
            float wSum = 0.0f;
            for (int i = 0; i < count; i++) {
                float w = lanczos((minX + i - center) * invScaleX);
                weights[i] = w;
                wSum += w;
            }
            if (wSum != 0.0f) {
                float inv = 1.0f / wSum;
                for (int i = 0; i < count; i++) weights[i] *= inv;
            }
            for (int sy = 0; sy < srcH; sy++) {
                float pr = 0, pg = 0, pb = 0, pa = 0;
                for (int i = 0; i < count; i++) {
                    int argb = src.getPixel(minX + i, sy);
                    float a = ((argb >>> 24) & 0xFF) / 255.0f;
                    float w = weights[i];
                    pr += ((argb >>> 16) & 0xFF) * a * w;
                    pg += ((argb >>> 8) & 0xFF) * a * w;
                    pb += (argb & 0xFF) * a * w;
                    pa += a * w;
                }
                int idx = (sy * dstW + dx) * 4;
                tmp[idx] = pr;
                tmp[idx + 1] = pg;
                tmp[idx + 2] = pb;
                tmp[idx + 3] = pa;
            }
        }

        // Pass 2: vertical resample dstW x srcH -> dstW x dstH, un-premultiply cleanly.
        NativeImage dst = new NativeImage(NativeImage.Format.RGBA, dstW, dstH, false);
        for (int dy = 0; dy < dstH; dy++) {
            float center = (dy + 0.5f) * scaleY - 0.5f;
            int minY = Math.max(0, (int) Math.floor(center - supportY));
            int maxY = Math.min(srcH - 1, (int) Math.ceil(center + supportY));
            int count = maxY - minY + 1;
            float[] weights = new float[count];
            float wSum = 0.0f;
            for (int i = 0; i < count; i++) {
                float w = lanczos((minY + i - center) * invScaleY);
                weights[i] = w;
                wSum += w;
            }
            if (wSum != 0.0f) {
                float inv = 1.0f / wSum;
                for (int i = 0; i < count; i++) weights[i] *= inv;
            }
            for (int dx = 0; dx < dstW; dx++) {
                float pr = 0, pg = 0, pb = 0, pa = 0;
                for (int i = 0; i < count; i++) {
                    int idx = ((minY + i) * dstW + dx) * 4;
                    float w = weights[i];
                    pr += tmp[idx] * w;
                    pg += tmp[idx + 1] * w;
                    pb += tmp[idx + 2] * w;
                    pa += tmp[idx + 3] * w;
                }
                int aOut = clampByte(pa * 255.0f);
                int rOut, gOut, bOut;
                if (pa > 1.0e-4f) {
                    float invA = 1.0f / pa;
                    rOut = clampByte(pr * invA);
                    gOut = clampByte(pg * invA);
                    bOut = clampByte(pb * invA);
                } else {
                    rOut = 0;
                    gOut = 0;
                    bOut = 0;
                }
                dst.setPixel(dx, dy, (aOut << 24) | (rOut << 16) | (gOut << 8) | bOut);
            }
        }
        return dst;
    }

    private static float lanczos(float x) {
        if (Math.abs(x) < 1.0e-5f) {
            return 1.0f;
        }
        if (Math.abs(x) >= LANCZOS_A) {
            return 0.0f;
        }
        double px = Math.PI * x;
        return (float) ((Math.sin(px) / px) * (Math.sin(px / LANCZOS_A) / (px / LANCZOS_A)));
    }

    private static int clampByte(float v) {
        return Math.max(0, Math.min(255, Math.round(v)));
    }

    private static final class ClampedNearestTexture extends DynamicTexture {
        ClampedNearestTexture(String label, NativeImage image) {
            super(() -> label, image);
            this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        }
    }
}
