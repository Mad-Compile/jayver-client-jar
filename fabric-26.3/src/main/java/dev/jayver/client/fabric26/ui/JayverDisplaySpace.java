package dev.jayver.client.fabric26.ui;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Resolution-independent virtual design space (MC 26.3).
 *
 * <p>Cancels Minecraft's integer {@code guiScale} so Jayver screens maintain an
 * identical, razor-sharp desktop screen-to-component ratio regardless of whether
 * the user plays on GUI Scale 1, 2, 3, 4, or Auto.</p>
 */
public final class JayverDisplaySpace {

    public static final float DESIGN_W = 1600.0f;
    public static final float DESIGN_H = 900.0f;
    private static final float UI_ZOOM = 0.94f;

    public static final float NORM_W = 960.0f;
    public static final float NORM_H = 540.0f;

    private JayverDisplaySpace() {
    }

    public static float guiScale() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null) {
            return 1.0f;
        }
        return (float) Math.max(1.0, mc.getWindow().getGuiScale());
    }

    // ------------------------------------------------------------------
    // 1600x900 design space (Title Screen / Hero layouts)
    // ------------------------------------------------------------------

    public static float designScale() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null) {
            return 1.0f;
        }
        Window w = mc.getWindow();
        float fbW = Math.max(1, w.getWidth());
        float fbH = Math.max(1, w.getHeight());
        float fit = Math.min(fbW / DESIGN_W, fbH / DESIGN_H);
        return Math.max(0.45f, fit * UI_ZOOM);
    }

    public static int width() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null) {
            return Math.round(DESIGN_W);
        }
        return Math.max(640, Math.round(mc.getWindow().getWidth() / designScale()));
    }

    public static int height() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null) {
            return Math.round(DESIGN_H);
        }
        return Math.max(360, Math.round(mc.getWindow().getHeight() / designScale()));
    }

    public static int mouseX(double guiMouseX) {
        return (int) Math.round(guiMouseX * guiScale() / designScale());
    }

    public static int mouseY(double guiMouseY) {
        return (int) Math.round(guiMouseY * guiScale() / designScale());
    }

    public static void begin(GuiGraphicsExtractor ctx) {
        float inv = designScale() / guiScale();
        ctx.pose().pushMatrix();
        ctx.pose().scale(inv, inv);
    }

    public static void end(GuiGraphicsExtractor ctx) {
        ctx.pose().popMatrix();
    }

    // ------------------------------------------------------------------
    // Normalized 960x540 desktop space (1:1 text scale for dense menus)
    // ------------------------------------------------------------------

    public static float normalizedScale() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null) {
            return 1.0f;
        }
        Window w = mc.getWindow();
        float fbW = Math.max(1, w.getWidth());
        float fbH = Math.max(1, w.getHeight());
        return Math.max(0.75f, Math.min(fbW / NORM_W, fbH / NORM_H));
    }

    public static int widthNormalized() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null) {
            return Math.round(NORM_W);
        }
        return Math.max(480, Math.round(mc.getWindow().getWidth() / normalizedScale()));
    }

    public static int heightNormalized() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null) {
            return Math.round(NORM_H);
        }
        return Math.max(270, Math.round(mc.getWindow().getHeight() / normalizedScale()));
    }

    public static int mouseXNormalized(double guiMouseX) {
        return (int) Math.round(guiMouseX * guiScale() / normalizedScale());
    }

    public static int mouseYNormalized(double guiMouseY) {
        return (int) Math.round(guiMouseY * guiScale() / normalizedScale());
    }

    public static void beginNormalized(GuiGraphicsExtractor ctx) {
        float inv = normalizedScale() / guiScale();
        ctx.pose().pushMatrix();
        ctx.pose().scale(inv, inv);
    }

    public static void endNormalized(GuiGraphicsExtractor ctx) {
        ctx.pose().popMatrix();
    }

    // ------------------------------------------------------------------
    // Pose-aware scissor clipping
    // ------------------------------------------------------------------

    public static void clip(GuiGraphicsExtractor ctx, int x, int y, int w, int h) {
        float gui = guiScale();
        float s = Math.max(0.01f, ctx.pose().m00() * gui);
        float tx = ctx.pose().m20() * gui;
        float ty = ctx.pose().m21() * gui;

        int x0 = (int) Math.floor((tx + x * s) / gui);
        int y0 = (int) Math.floor((ty + y * s) / gui);
        int x1 = (int) Math.ceil((tx + (x + w) * s) / gui);
        int y1 = (int) Math.ceil((ty + (y + h) * s) / gui);

        ctx.pose().pushMatrix();
        ctx.pose().identity();
        ctx.enableScissor(x0, y0, Math.max(x0, x1), Math.max(y0, y1));
        ctx.pose().popMatrix();
    }

    public static void unclip(GuiGraphicsExtractor ctx) {
        ctx.disableScissor();
    }
}
