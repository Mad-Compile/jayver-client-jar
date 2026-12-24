package dev.jayver.client.fabric26.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.jayver.client.core.config.JayverConfig;
import dev.jayver.client.core.ui.Ease;
import dev.jayver.client.core.ui.HoverEase;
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
 * Jayver Settings (MC 26.3): compact, clipped, scrollable 2-column matte
 * obsidian panel for all client and performance preferences. Every toggle
 * persists instantly.
 */
public final class JayverSettingsScreen extends Screen {

    private static final int MAX_PANEL_W = 540;
    private static final int MAX_PANEL_H = 340;
    private static final int ROW_H = 22;
    private static final int ROW_STEP = 26;
    private static final int FOOTER_H = 22;

    private final Screen parent;
    private final List<ClickRegion> clickRegions = new ArrayList<>();
    private final HoverEase ease = new HoverEase(Ease.STANDARD);

    private int listX;
    private int listY;
    private int listW;
    private int listH;
    private double scrollY;
    private double maxScroll;

    public JayverSettingsScreen(Screen parent) {
        super(Component.literal("Jayver Settings"));
        this.parent = parent;
    }

    private static JayverClientState state() {
        return JayverClient26Mod.state();
    }

    private record ClickRegion(int x, int y, int w, int h, boolean inList, Runnable action) {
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
        long now = System.currentTimeMillis();
        JayverClientState state = state();
        Theme.canvas(context, width, height, 0xA8);

        int panelW = Math.min(MAX_PANEL_W, Math.max(280, width - 32));
        int panelH = Math.min(MAX_PANEL_H, Math.max(200, height - 32));
        int x = (width - panelW) / 2;
        int y = (height - panelH) / 2;

        Theme.card(context, x, y, panelW, panelH, false);

        // Header.
        Theme.uiSemi(context, "JAYVER", x + 16, y + 13, Theme.TEXT_PRIMARY);
        int dotX = x + 16 + Theme.uiSemiWidth("JAYVER") + 6;
        context.fill(dotX, y + 15, dotX + 4, y + 19, Theme.ACCENT_LIVE);
        Theme.ui(context, "SETTINGS", dotX + 9, y + 13, Theme.TEXT_MUTED);

        listX = x + 16;
        listY = y + 34;
        listW = panelW - 32;
        listH = Math.max(40, panelH - 34 - FOOTER_H - 18);

        int half = (listW - 8) / 2;
        int right = listX + half + 8;

        if (state != null) {
            String[] labels = labels();
            boolean[] values = values();

            context.enableScissor(listX, listY, listX + listW, listY + listH);
            int curY = listY - (int) scrollY;
            int contentH = 0;

            // General & HUD (indices 0..6 in 2 columns).
            int genRows = (7 + 1) / 2;
            for (int r = 0; r < genRows; r++) {
                int leftIdx = r * 2;
                int rightIdx = leftIdx + 1;
                if (curY + ROW_H >= listY - 24 && curY <= listY + listH + 24) {
                    drawToggle(context, leftIdx, labels[leftIdx], values[leftIdx],
                            listX, curY, half, mouseX, mouseY, now);
                    if (rightIdx < 7) {
                        drawToggle(context, rightIdx, labels[rightIdx], values[rightIdx],
                                right, curY, half, mouseX, mouseY, now);
                    }
                }
                curY += ROW_STEP;
                contentH += ROW_STEP;
            }

            // Performance section header.
            int perfHeaderH = 18;
            if (curY + perfHeaderH >= listY - 20 && curY <= listY + listH + 20) {
                Theme.uiSemi(context, "PERFORMANCE", listX + 2, curY + 5, Theme.TEXT_MUTED);
            }
            curY += perfHeaderH;
            contentH += perfHeaderH;

            // Performance toggles (indices 7..10 in 2 columns).
            int perfCount = labels.length - 7;
            int perfRows = (perfCount + 1) / 2;
            for (int r = 0; r < perfRows; r++) {
                int leftIdx = 7 + r * 2;
                int rightIdx = leftIdx + 1;
                if (curY + ROW_H >= listY - 24 && curY <= listY + listH + 24) {
                    drawToggle(context, leftIdx, labels[leftIdx], values[leftIdx],
                            listX, curY, half, mouseX, mouseY, now);
                    if (rightIdx < labels.length) {
                        drawToggle(context, rightIdx, labels[rightIdx], values[rightIdx],
                                right, curY, half, mouseX, mouseY, now);
                    }
                }
                curY += ROW_STEP;
                contentH += ROW_STEP;
            }

            maxScroll = Math.max(0, contentH - listH);
            scrollY = Math.max(0, Math.min(scrollY, maxScroll));
            context.disableScissor();
        } else {
            String msg = "Jayver state not initialised";
            Theme.ui(context, msg, x + (panelW - Theme.uiWidth(msg)) / 2, listY + 12, Theme.TEXT_MUTED);
        }

        // Footer.
        int footerY = y + panelH - FOOTER_H - 12;
        button(context, "ftr:hud", "Edit HUD", listX, footerY, half, FOOTER_H, mouseX, mouseY, now,
                () -> minecraft.gui.setScreen(new JayverHudEditorScreen(this)));
        button(context, "ftr:done", "Done", right, footerY, half, FOOTER_H, mouseX, mouseY, now,
                this::onClose);
    }

    // ------------------------------------------------------------------
    // Data & controls
    // ------------------------------------------------------------------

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
                c.hudStyle == JayverConfig.HudStyle.PILL,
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
            case 3 -> c.hudStyle = c.hudStyle == JayverConfig.HudStyle.PILL
                    ? JayverConfig.HudStyle.NATIVE
                    : JayverConfig.HudStyle.PILL;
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

    private void drawToggle(GuiGraphicsExtractor context, int index, String label, boolean value,
                            int x, int y, int w, int mouseX, int mouseY, long now) {
        boolean hover = inside(mouseX, mouseY, x, y, w, ROW_H);
        float ht = ease.progress("row:" + index, hover, now);
        Theme.pillEased(context, x, y, w, ROW_H, ht);

        int tw = 30;
        int th = 12;
        int toggleX = x + w - tw - 8;
        int toggleY = y + (ROW_H - th) / 2;

        String shown = trimUi(label, Math.max(24, toggleX - x - 14));
        Theme.ui(context, shown, x + 8, y + (ROW_H - 8) / 2, Theme.TEXT_PRIMARY);

        float t = ease.progress("sw:" + index, value, now);
        int track = Ease.lerpColor(0xFF20252E, 0xFF1A4A3A, t);
        int border = Ease.lerpColor(0x24FFFFFF, 0x7034D399, t);
        context.fill(toggleX, toggleY, toggleX + tw, toggleY + th, track);
        context.fill(toggleX, toggleY, toggleX + tw, toggleY + 1, border);
        context.fill(toggleX, toggleY + th - 1, toggleX + tw, toggleY + th, border);
        context.fill(toggleX, toggleY, toggleX + 1, toggleY + th, border);
        context.fill(toggleX + tw - 1, toggleY, toggleX + tw, toggleY + th, border);

        int knobSize = th - 4;
        int travel = tw - knobSize - 4;
        int knobX = toggleX + 2 + Math.round(travel * t);
        int knob = Ease.lerpColor(0xFFA0A8B4, Theme.ACCENT_LIVE, t);
        context.fill(knobX, toggleY + 2, knobX + knobSize, toggleY + 2 + knobSize, knob);

        clickRegions.add(new ClickRegion(x, y, w, ROW_H, true, () -> toggle(index)));
    }

    private void button(GuiGraphicsExtractor context, String key, String label, int x, int y, int w, int h,
                        int mouseX, int mouseY, long now, Runnable action) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        float t = ease.progress(key, hover, now);
        Theme.pillEased(context, x, y, w, h, t);
        int tw = Theme.uiSemiWidth(label);
        int textColor = Ease.lerpColor(Theme.TEXT_MUTED, Theme.TEXT_PRIMARY, t);
        Theme.uiSemi(context, label, x + (w - tw) / 2, y + (h - 8) / 2, textColor);
        clickRegions.add(new ClickRegion(x, y, w, h, false, action));
    }

    private static String trimUi(String text, int maxW) {
        if (Theme.uiWidth(text) <= maxW) {
            return text;
        }
        String out = text;
        while (out.length() > 1 && Theme.uiWidth(out + "…") > maxW) {
            out = out.substring(0, out.length() - 1);
        }
        return out + "…";
    }

    // ------------------------------------------------------------------
    // Input
    // ------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        boolean overList = inside(event.x(), event.y(), listX, listY, listW, listH);
        for (int i = clickRegions.size() - 1; i >= 0; i--) {
            ClickRegion region = clickRegions.get(i);
            if (region.inList() && !overList) {
                continue;
            }
            if (region.contains(event.x(), event.y())) {
                region.action().run();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amountX, double amountY) {
        if (inside(mouseX, mouseY, listX, listY, listW, listH)) {
            scrollY = Math.max(0, Math.min(scrollY - amountY * 22, maxScroll));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, amountX, amountY);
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
