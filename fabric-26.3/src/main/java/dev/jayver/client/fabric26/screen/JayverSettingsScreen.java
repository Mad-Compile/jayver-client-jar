package dev.jayver.client.fabric26.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Jayver Settings: client-level preferences (custom title screen, splash
 * screen, 1% low FPS widget, 24h clock) with the luxury smoked-glass panel.
 * Every change persists immediately via {@link JayverClientState#save()}.
 */
public final class JayverSettingsScreen extends Screen {

    private static final int MAX_PANEL_W = 520;
    private static final int MAX_PANEL_H = 300;
    private static final int ROW_H = 26;
    private static final int ROW_GAP = 8;
    private static final int FOOTER_H = 24;

    private final Screen parent;
    private final List<ClickRegion> clickRegions = new ArrayList<>();

    public JayverSettingsScreen(Screen parent) {
        super(Component.literal("Jayver Settings"));
        this.parent = parent;
    }

    private static JayverClientState state() {
        return JayverClient26Mod.state();
    }

    private record ClickRegion(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    // ------------------------------------------------------------------
    // Rendering
    // ------------------------------------------------------------------

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        clickRegions.clear();
        JayverClientState state = state();
        Theme.canvas(context, width, height, 0xA6); // translucent, gameplay visible

        int panelW = Math.min(MAX_PANEL_W, width - 40);
        int panelH = Math.min(MAX_PANEL_H, height - 40);
        int x = (width - panelW) / 2;
        int y = (height - panelH) / 2;

        Theme.card(context, x, y, panelW, panelH, false);

        // Header.
        Theme.text(context, "JAYVER", x + 16, y + 13, Theme.TEXT_PRIMARY);
        int dotX = x + 16 + Theme.textRenderer().width("JAYVER") + 7;
        context.fill(dotX, y + 15, dotX + 5, y + 20, Theme.ACCENT_LIVE);
        Theme.text(context, "SETTINGS", dotX + 10, y + 13, Theme.TEXT_MUTED);

        int left = x + 20;
        int half = (panelW - 40 - 8) / 2;
        int right = left + half + 8;
        int row1 = y + 40;
        int rowStep = ROW_H + 5;

        if (state != null) {
            var c = state.config().client;
            toggle(context, "Custom Title Screen", c.customTitleScreen,
                    left, row1, half, mouseX, mouseY, value -> c.customTitleScreen = value);
            toggle(context, "Title Background Blur", c.titleBackgroundBlur,
                    right, row1, half, mouseX, mouseY, value -> c.titleBackgroundBlur = value);

            toggle(context, "Obsidian Splash Screen", c.customSplashScreen,
                    left, row1 + rowStep, half, mouseX, mouseY, value -> c.customSplashScreen = value);
            toggle(context, "HUD Glass Pills", c.hudStyle == dev.jayver.client.core.config.JayverConfig.HudStyle.PILL,
                    right, row1 + rowStep, half, mouseX, mouseY,
                    value -> c.hudStyle = value
                            ? dev.jayver.client.core.config.JayverConfig.HudStyle.PILL
                            : dev.jayver.client.core.config.JayverConfig.HudStyle.NATIVE);

            toggle(context, "Show 1% Low FPS", c.showFpsLow,
                    left, row1 + rowStep * 2, half, mouseX, mouseY, value -> c.showFpsLow = value);
            toggle(context, "Show Biome in Coords", c.showCoordsBiome,
                    right, row1 + rowStep * 2, half, mouseX, mouseY, value -> c.showCoordsBiome = value);

            toggle(context, "24-hour Clock", c.clock24h,
                    left, row1 + rowStep * 3, half, mouseX, mouseY, value -> c.clock24h = value);
            toggle(context, "Dynamic FPS Limiter", c.dynamicFpsLimiter,
                    right, row1 + rowStep * 3, half, mouseX, mouseY, value -> c.dynamicFpsLimiter = value);

            int perfLabelY = row1 + rowStep * 4 + 2;
            Theme.text(context, "PERFORMANCE", left, perfLabelY, Theme.TEXT_MUTED);
            int perfRowY = perfLabelY + 13;
            toggle(context, "Disable Terrain Fog", c.disableTerrainFog,
                    left, perfRowY, half, mouseX, mouseY, value -> c.disableTerrainFog = value);
            toggle(context, "Reduce Rain Particles", c.reduceRainParticles,
                    right, perfRowY, half, mouseX, mouseY, value -> c.reduceRainParticles = value);
            toggle(context, "Disable Entity Shadows", c.disableEntityShadows,
                    left, perfRowY + rowStep, half, mouseX, mouseY, value -> c.disableEntityShadows = value);
        } else {
            String msg = "Jayver state not initialised";
            Theme.text(context, msg, x + (panelW - Theme.textRenderer().width(msg)) / 2, row1,
                    Theme.TEXT_MUTED);
        }

        // Footer.
        int footerY = y + panelH - FOOTER_H - 10;
        button(context, "Edit HUD", left, footerY, half, FOOTER_H, mouseX, mouseY,
                () -> minecraft.gui.setScreen(new JayverHudEditorScreen(this)));
        button(context, "Done", left + half + 8, footerY, half, FOOTER_H, mouseX, mouseY,
                this::onClose);
    }

    // ------------------------------------------------------------------
    // Rows & helpers
    // ------------------------------------------------------------------

    private interface BooleanSink {
        void accept(boolean value);
    }

    private void toggle(GuiGraphicsExtractor context, String label, boolean value, int x, int y, int w,
                        int mouseX, int mouseY, BooleanSink sink) {
        boolean hover = inside(mouseX, mouseY, x, y, w, ROW_H);
        Theme.pill(context, x, y, w, ROW_H, hover);
        Theme.text(context, label, x + 10, y + (ROW_H - 8) / 2, Theme.TEXT_PRIMARY);

        int toggleX = x + w - 46;
        int toggleY = y + (ROW_H - 14) / 2;
        int tw = 34;
        int th = 14;
        context.fill(toggleX, toggleY, toggleX + tw, toggleY + th, value ? 0x3334D399 : Theme.PILL_TRACK);
        context.fill(toggleX, toggleY, toggleX + tw, toggleY + 1, Theme.GLASS_BORDER);
        context.fill(toggleX, toggleY + th - 1, toggleX + tw, toggleY + th, Theme.GLASS_BORDER);
        context.fill(toggleX, toggleY, toggleX + 1, toggleY + th, Theme.GLASS_BORDER);
        context.fill(toggleX + tw - 1, toggleY, toggleX + tw, toggleY + th, Theme.GLASS_BORDER);
        int knobX = value ? toggleX + tw - 12 : toggleX + 2;
        context.fill(knobX, toggleY + 2, knobX + 10, toggleY + th - 2,
                value ? Theme.ACCENT_LIVE : Theme.TEXT_MUTED);

        clickRegions.add(new ClickRegion(x, y, w, ROW_H, () -> {
            sink.accept(!value);
            JayverClientState s = state();
            if (s != null) {
                s.save();
            }
        }));
    }

    private void button(GuiGraphicsExtractor context, String label, int x, int y, int w, int h,
                        int mouseX, int mouseY, Runnable action) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        Theme.pill(context, x, y, w, h, hover);
        int tw = Theme.textRenderer().width(label);
        Theme.text(context, label, x + (w - tw) / 2, y + (h - 8) / 2,
                hover ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);
        clickRegions.add(new ClickRegion(x, y, w, h, action));
    }

    // ------------------------------------------------------------------
    // Input
    // ------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        // SDL3: preference rows answer to LMB only (never raw button == 0).
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        for (int i = clickRegions.size() - 1; i >= 0; i--) {
            ClickRegion region = clickRegions.get(i);
            if (region.contains(event.x(), event.y())) {
                region.action().run();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        JayverClientState state = state();
        if (state != null) {
            state.save();
        }
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
