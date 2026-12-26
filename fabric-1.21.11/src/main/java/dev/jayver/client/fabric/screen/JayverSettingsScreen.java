package dev.jayver.client.fabric.screen;

import org.lwjgl.glfw.GLFW;
import dev.jayver.client.core.config.JayverConfig;
import dev.jayver.client.core.ui.BackgroundPool;
import dev.jayver.client.core.ui.Ease;
import dev.jayver.client.core.ui.MotionState;
import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import dev.jayver.client.fabric.Theme;
import dev.jayver.client.fabric.ui.JayverFx;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.gui.Click;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * Jayver Client Settings (Yarn 1.21.11): elevated matte obsidian {@link JayverFx}
 * panel with clipped scrollable 2-column preferences including the live static
 * menu & loading background selector ({@code Random} or specific scenes).
 */
public final class JayverSettingsScreen extends Screen {

    private static final int MAX_PANEL_W = 548;
    private static final int MAX_PANEL_H = 356;
    private static final int ROW_H = 22;
    private static final int ROW_STEP = 26;
    private static final int FOOTER_H = 22;

    private final Screen parent;
    private final List<ClickRegion> clickRegions = new ArrayList<>();
    private final MotionState motion = new MotionState();

    private int listX, listY, listW, listH;
    private double scrollY, maxScroll;

    public JayverSettingsScreen(Screen parent) {
        super(Text.literal("Jayver Client Settings"));
        this.parent = parent;
    }

    private static JayverClientState state() {
        return JayverClientMod.state();
    }

    private record ClickRegion(int x, int y, int w, int h, boolean inList, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        clickRegions.clear();
        long nowNs = System.nanoTime();
        JayverClientState state = state();
        Theme.canvas(context, width, height, 0xA8);

        int panelW = Math.min(MAX_PANEL_W, Math.max(280, width - 24));
        int panelH = Math.min(MAX_PANEL_H, Math.max(170, height - 20));
        int x = (width - panelW) / 2;
        int y = (height - panelH) / 2;

        JayverFx.tactilePanel(context, x, y, panelW, panelH, 8.0f);

        // Header.
        Theme.uiSemi(context, "JAYVER CLIENT", x + 16, y + 12, Theme.TEXT_PRIMARY);
        int dotX = x + 16 + Theme.uiSemiWidth("JAYVER CLIENT") + 6;
        context.fill(dotX, y + 14, dotX + 4, y + 18, Theme.ACCENT_LIVE);
        Theme.ui(context, "SETTINGS", dotX + 9, y + 12, Theme.TEXT_MUTED);

        listX = x + 16;
        listY = y + 32;
        listW = panelW - 32;
        listH = Math.max(40, panelH - 32 - FOOTER_H - 18);

        int half = listW >= 340 ? (listW - 8) / 2 : listW;
        int right = listW >= 340 ? listX + half + 8 : listX;

        if (state != null) {
            context.enableScissor(listX, listY, listX + listW, listY + listH);
            int curY = listY - (int) scrollY;
            int contentH = 0;

            // Full-width Background selector row.
            if (curY + ROW_H >= listY - 24 && curY <= listY + listH + 24) {
                drawBackgroundCycleRow(context, state, listX, curY, listW, mouseX, mouseY, nowNs);
            }
            curY += ROW_STEP;
            contentH += ROW_STEP;

            String[] labels = labels();
            boolean[] values = values();
            int genCount = 7;
            if (listW >= 340) {
                int genRows = (genCount + 1) / 2;
                for (int r = 0; r < genRows; r++) {
                    int li = r * 2;
                    int ri = li + 1;
                    if (curY + ROW_H >= listY - 24 && curY <= listY + listH + 24) {
                        drawToggle(context, li, labels[li], values[li], listX, curY, half, mouseX, mouseY, nowNs);
                        if (ri < genCount) {
                            drawToggle(context, ri, labels[ri], values[ri], right, curY, half, mouseX, mouseY, nowNs);
                        }
                    }
                    curY += ROW_STEP;
                    contentH += ROW_STEP;
                }
            } else {
                for (int i = 0; i < genCount; i++) {
                    if (curY + ROW_H >= listY - 24 && curY <= listY + listH + 24) {
                        drawToggle(context, i, labels[i], values[i], listX, curY, listW, mouseX, mouseY, nowNs);
                    }
                    curY += ROW_STEP;
                    contentH += ROW_STEP;
                }
            }

            int perfHeaderH = 18;
            if (curY + perfHeaderH >= listY - 20 && curY <= listY + listH + 20) {
                Theme.uiSemi(context, "PERFORMANCE", listX + 2, curY + 5, Theme.TEXT_MUTED);
            }
            curY += perfHeaderH;
            contentH += perfHeaderH;

            if (listW >= 340) {
                int perfCount = labels.length - genCount;
                int perfRows = (perfCount + 1) / 2;
                for (int r = 0; r < perfRows; r++) {
                    int li = genCount + r * 2;
                    int ri = li + 1;
                    if (curY + ROW_H >= listY - 24 && curY <= listY + listH + 24) {
                        drawToggle(context, li, labels[li], values[li], listX, curY, half, mouseX, mouseY, nowNs);
                        if (ri < labels.length) {
                            drawToggle(context, ri, labels[ri], values[ri], right, curY, half, mouseX, mouseY, nowNs);
                        }
                    }
                    curY += ROW_STEP;
                    contentH += ROW_STEP;
                }
            } else {
                for (int i = genCount; i < labels.length; i++) {
                    if (curY + ROW_H >= listY - 24 && curY <= listY + listH + 24) {
                        drawToggle(context, i, labels[i], values[i], listX, curY, listW, mouseX, mouseY, nowNs);
                    }
                    curY += ROW_STEP;
                    contentH += ROW_STEP;
                }
            }

            maxScroll = Math.max(0, contentH - listH);
            scrollY = Math.max(0, Math.min(scrollY, maxScroll));
            context.disableScissor();
        } else {
            String msg = "Jayver Client state not initialised";
            Theme.ui(context, msg, x + (panelW - Theme.uiWidth(msg)) / 2, listY + 12, Theme.TEXT_MUTED);
        }

        int footerY = y + panelH - FOOTER_H - 12;
        int fHalf = (listW - 8) / 2;
        button(context, "ftr:hud", "Edit HUD", listX, footerY, fHalf, FOOTER_H, mouseX, mouseY, nowNs,
                () -> client.setScreen(new JayverHudEditorScreen(this)));
        button(context, "ftr:done", "Done", listX + fHalf + 8, footerY, fHalf, FOOTER_H, mouseX, mouseY, nowNs,
                this::close);
    }

    private void drawBackgroundCycleRow(DrawContext context, JayverClientState state,
                                        int x, int y, int w, int mouseX, int mouseY, long nowNs) {
        boolean hover = inside(mouseX, mouseY, x, y, w, ROW_H);
        float ht = motion.hover("bg:mode", hover, nowNs);
        JayverFx.tactileButton(context, x, y, w, ROW_H, 5.0f, ht, 0.0f);
        JayverFx.icon(context, JayverFx.ICON_IMAGE, x + 8, y + (ROW_H - 8) / 2, Theme.TEXT_MUTED);
        Theme.ui(context, "Menu & Loading Background", x + 22, y + (ROW_H - 8) / 2, Theme.TEXT_PRIMARY);
        String val = BackgroundPool.displayName(state.config().client.backgroundMode) + "  \u25b8";
        Theme.uiSemi(context, val, x + w - Theme.uiSemiWidth(val) - 10, y + (ROW_H - 8) / 2, Theme.ACCENT_LIVE);
        clickRegions.add(new ClickRegion(x, y, w, ROW_H, true, () -> JayverBackgrounds.cycleMode(client)));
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
                    ? JayverConfig.HudStyle.NATIVE : JayverConfig.HudStyle.PILL;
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

    private void drawToggle(DrawContext context, int index, String label, boolean value,
                            int x, int y, int w, int mouseX, int mouseY, long nowNs) {
        boolean hover = inside(mouseX, mouseY, x, y, w, ROW_H);
        float ht = motion.hover("row:" + index, hover, nowNs);
        JayverFx.tactileButton(context, x, y, w, ROW_H, 5.0f, ht, 0.0f);

        int tw = 30;
        int th = 12;
        int toggleX = x + w - tw - 8;
        int toggleY = y + (ROW_H - th) / 2;

        String shown = trimUi(label, Math.max(24, toggleX - x - 14));
        Theme.ui(context, shown, x + 8, y + (ROW_H - 8) / 2, Theme.TEXT_PRIMARY);

        float t = motion.smooth("sw:" + index, value ? 1.0f : 0.0f, MotionState.HOVER_TAU_SEC, nowNs);
        int track = Ease.lerpColor(0xFF1F242D, 0xFF184A39, t);
        JayverFx.roundedFill(context, toggleX, toggleY, tw, th, 4.0f, track);
        int knobSize = th - 4;
        int travel = tw - knobSize - 4;
        int knobX = toggleX + 2 + Math.round(travel * t);
        JayverFx.roundedFill(context, knobX, toggleY + 2, knobSize, knobSize, 2.5f,
                Ease.lerpColor(0xFFA0A8B4, Theme.ACCENT_LIVE, t));

        clickRegions.add(new ClickRegion(x, y, w, ROW_H, true, () -> toggle(index)));
    }

    private void button(DrawContext context, String key, String label, int x, int y, int w, int h,
                        int mouseX, int mouseY, long nowNs, Runnable action) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        float ht = motion.hover(key, hover, nowNs);
        JayverFx.tactileButton(context, x, y, w, h, 5.0f, ht, 0.0f);
        int tw = Theme.uiSemiWidth(label);
        Theme.uiSemi(context, label, x + (w - tw) / 2, y + (h - 8) / 2,
                Ease.lerpColor(Theme.TEXT_MUTED, Theme.TEXT_PRIMARY, ht));
        clickRegions.add(new ClickRegion(x, y, w, h, false, action));
    }

    private static String trimUi(String text, int maxW) {
        if (Theme.uiWidth(text) <= maxW) {
            return text;
        }
        String out = text;
        while (out.length() > 1 && Theme.uiWidth(out + "\u2026") > maxW) {
            out = out.substring(0, out.length() - 1);
        }
        return out + "\u2026";
    }

    @Override
    public boolean mouseClicked(Click event, boolean doubleClick) {
        if (event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        boolean overList = inside(event.x(), event.y(), listX, listY, listW, listH);
        for (int i = clickRegions.size() - 1; i >= 0; i--) {
            ClickRegion r = clickRegions.get(i);
            if (r.inList() && !overList) continue;
            if (r.contains(event.x(), event.y())) {
                r.action().run();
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
    public boolean keyPressed(KeyInput event) {
        if (event.isEscape()) {
            close();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void close() {
        JayverClientState state = state();
        if (state != null) {
            state.save();
        }
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
