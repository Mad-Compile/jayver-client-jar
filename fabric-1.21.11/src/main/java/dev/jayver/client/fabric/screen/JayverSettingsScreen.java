package dev.jayver.client.fabric.screen;

import dev.jayver.client.fabric.JayverClientState;
import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.Theme;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;

/**
 * Jayver Settings — client-level preferences (custom title screen, custom
 * splash, 1% low readout, clock format). Every change persists immediately.
 */
public final class JayverSettingsScreen extends Screen {

    private static final int ROW_W = 300;
    private static final int ROW_H = 26;
    private static final int ROW_GAP = 8;

    private final Screen parent;

    public JayverSettingsScreen(Screen parent) {
        super(Text.literal("Jayver Settings"));
        this.parent = parent;
    }

    private JayverClientState state() {
        return JayverClientMod.state();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        int w = this.width;
        int h = this.height;
        Theme.canvas(context, w, h, 255);

        Theme.centeredText(context, "JAYVER SETTINGS", w, 24, Theme.TEXT_PRIMARY);

        int x = (w - ROW_W) / 2;
        int y = h / 2 - 60;
        String[] labels = labels();
        boolean[] values = values();
        for (int i = 0; i < labels.length; i++) {
            int rowY = y + i * (ROW_H + ROW_GAP);
            boolean hover = inside(mouseX, mouseY, x, rowY, ROW_W, ROW_H);
            Theme.pill(context, x, rowY, ROW_W, ROW_H, hover);
            Theme.text(context, labels[i], x + 10, rowY + (ROW_H - 8) / 2,
                    hover ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);
            drawToggle(context, x + ROW_W - 44, rowY + (ROW_H - 14) / 2, values[i]);
        }

        // Back button.
        int backY = y + labels.length * (ROW_H + ROW_GAP) + 10;
        boolean backHover = inside(mouseX, mouseY, x, backY, ROW_W, ROW_H);
        Theme.pill(context, x, backY, ROW_W, ROW_H, backHover);
        int backWidth = Theme.textRenderer().getWidth("Back");
        Theme.text(context, "Back", x + (ROW_W - backWidth) / 2, backY + (ROW_H - 8) / 2,
                backHover ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);

        Theme.text(context, "Esc to go back", 6, h - 14, Theme.TEXT_MUTED);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubleClick) {
        int x = (width - ROW_W) / 2;
        int y = height / 2 - 60;
        String[] labels = labels();
        for (int i = 0; i < labels.length; i++) {
            int rowY = y + i * (ROW_H + ROW_GAP);
            if (inside(click.x(), click.y(), x, rowY, ROW_W, ROW_H)) {
                toggle(i);
                return true;
            }
        }
        int backY = y + labels.length * (ROW_H + ROW_GAP) + 10;
        if (inside(click.x(), click.y(), x, backY, ROW_W, ROW_H)) {
            close();
            return true;
        }
        return super.mouseClicked(click, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() {
        if (state() != null) {
            state().save();
        }
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private String[] labels() {
        JayverClientState state = state();
        boolean clock24 = state != null && state.config().client.clock24h;
        return new String[]{
                "Custom Title Screen",
                "Title Background Blur",
                "Custom Splash Screen",
                "HUD Glass Pills",
                "Show 1% Low in FPS",
                "Show Biome in Coords",
                "Clock: " + (clock24 ? "24-hour" : "12-hour"),
                "Dynamic FPS Limiter",
                "Disable Terrain Fog",
                "Reduce Rain Particles",
                "Disable Entity Shadows"
        };
    }

    private boolean[] values() {
        JayverClientState state = state();
        if (state == null) {
            return new boolean[11];
        }
        var c = state.config().client;
        return new boolean[]{
                c.customTitleScreen,
                c.titleBackgroundBlur,
                c.customSplashScreen,
                c.hudStyle == dev.jayver.client.core.config.JayverConfig.HudStyle.PILL,
                c.showFpsLow,
                c.showCoordsBiome,
                c.clock24h,
                c.dynamicFpsLimiter,
                c.disableTerrainFog,
                c.reduceRainParticles,
                c.disableEntityShadows
        };
    }

    private void toggle(int index) {
        JayverClientState state = state();
        if (state == null) {
            return;
        }
        var c = state.config().client;
        switch (index) {
            case 0 -> c.customTitleScreen = !c.customTitleScreen;
            case 1 -> c.titleBackgroundBlur = !c.titleBackgroundBlur;
            case 2 -> c.customSplashScreen = !c.customSplashScreen;
            case 3 -> c.hudStyle = c.hudStyle == dev.jayver.client.core.config.JayverConfig.HudStyle.PILL
                    ? dev.jayver.client.core.config.JayverConfig.HudStyle.NATIVE
                    : dev.jayver.client.core.config.JayverConfig.HudStyle.PILL;
            case 4 -> c.showFpsLow = !c.showFpsLow;
            case 5 -> c.showCoordsBiome = !c.showCoordsBiome;
            case 6 -> c.clock24h = !c.clock24h;
            case 7 -> c.dynamicFpsLimiter = !c.dynamicFpsLimiter;
            case 8 -> c.disableTerrainFog = !c.disableTerrainFog;
            case 9 -> c.reduceRainParticles = !c.reduceRainParticles;
            case 10 -> c.disableEntityShadows = !c.disableEntityShadows;
            default -> {
            }
        }
        state.save();
    }

    private static void drawToggle(DrawContext context, int x, int y, boolean on) {
        int width = 34;
        int height = 14;
        context.fill(x, y, x + width, y + height, on ? 0x3334D399 : Theme.PILL_TRACK);
        context.fill(x, y, x + width, y + 1, Theme.GLASS_BORDER);
        context.fill(x, y + height - 1, x + width, y + height, Theme.GLASS_BORDER);
        context.fill(x, y, x + 1, y + height, Theme.GLASS_BORDER);
        context.fill(x + width - 1, y, x + width, y + height, Theme.GLASS_BORDER);
        int knobX = on ? x + width - 12 : x + 2;
        context.fill(knobX, y + 2, knobX + 10, y + height - 2, on ? Theme.ACCENT_LIVE : Theme.TEXT_MUTED);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
