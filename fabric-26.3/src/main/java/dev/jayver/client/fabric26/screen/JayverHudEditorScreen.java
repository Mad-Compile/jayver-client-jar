package dev.jayver.client.fabric26.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.jayver.client.core.hud.HudWidget;
import dev.jayver.client.core.ui.Ease;
import dev.jayver.client.core.ui.MotionState;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.Theme;
import dev.jayver.client.fabric26.ui.JayverDisplaySpace;
import dev.jayver.client.fabric26.ui.JayverFx;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Live-preview drag-and-drop HUD editor (MC 26.3).
 *
 * <ul>
 *   <li>Widgets and magnetic snap lines render in exact Minecraft GUI space
 *       for pixel-accurate WYSIWYG parity with gameplay.</li>
 *   <li>All editor chrome (top pill, floating bottom toolbar, selected-widget
 *       inspector pill) renders in normalized {@link JayverDisplaySpace}
 *       ({@code 960x540}) so controls stay crisp at every GUI scale.</li>
 *   <li>Delta-time smoothed open, inspector, and hover animations, rounded
 *       corner resize handle, and zero per-frame snap-loop allocations.</li>
 * </ul>
 */
public final class JayverHudEditorScreen extends Screen {

    private static final int SNAP_THRESHOLD_PX = 5;
    private static final int CENTER_SNAP_COLOR = 0xCC34D399;
    private static final int EDGE_SNAP_COLOR = 0xAAD0D8E5;
    private static final int SELECTED_BORDER_TOP = 0xEE34D399;
    private static final int SELECTED_BORDER_BOTTOM = 0x9934D399;

    private static final double OPEN_TAU_SEC = 0.110;
    private static final double PANEL_TAU_SEC = 0.080;
    private static final double HOVER_TAU_SEC = MotionState.HOVER_TAU_SEC;

    private static final Component TITLE_COMP = Theme.brand("HUD EDITOR");
    private static final Component HINT_COMP =
            Theme.uiSmall("Drag to move  \u00b7  Scroll to scale  \u00b7  Right-click to hide");
    private static final Component LBL_RESET = Theme.ui("Reset Layout");
    private static final Component LBL_DONE = Theme.ui("Done");
    private static final Component LBL_SHOWN = Theme.uiSmall("Shown");
    private static final Component LBL_HIDDEN = Theme.uiSmall("Hidden");
    private static final Component IC_REFRESH = JayverFx.iconComponent(JayverFx.ICON_REFRESH);
    private static final Component IC_CHECK = JayverFx.iconComponent(JayverFx.ICON_CHECK);
    private static final Component IC_PLUS = JayverFx.iconComponent(JayverFx.ICON_PLUS);
    private static final Component IC_MINUS = JayverFx.iconComponent(JayverFx.ICON_MINUS);

    private static final int BAR_H = 30;
    private static final int BAR_BTN_H = 22;
    private static final int RESET_BTN_W = 88;
    private static final int DONE_BTN_W = 62;
    private static final int INSPECTOR_W = 258;
    private static final int INSPECTOR_H = 28;

    private final Screen parent;
    private String selectedId;
    private HudWidget dragging;
    private int grabDX;
    private int grabDY;

    // Active magnetic snap guides while dragging (screen GUI space).
    private boolean hasSnapX;
    private int snapGuideX;
    private boolean snapXIsCenter;
    private boolean hasSnapY;
    private int snapGuideY;
    private boolean snapYIsCenter;
    private int bestSnapX, bestDistX;
    private int bestSnapY, bestDistY;

    // Anchor-locked corner resize snapshot.
    private HudWidget resizing;
    private double resizeOriginX;
    private double resizeOriginY;
    private int resizeBaseW;
    private int resizeBaseH;
    private double resizeStartScale;
    private double resizePointerX;
    private double resizePointerY;

    // Smooth animation state.
    private long lastFrameNs;
    private float openFade;
    private float panelFade;
    private float hReset, hDone, hVis, hMinus, hPlus;
    private boolean widthsReady;
    private int wTitle, wHint, wReset, wDone, wShown, wHidden;
    private int wiRefresh, wiCheck, wiPlus, wiMinus;

    // Cached normalized chrome bounds.
    private int barX, barY, barW;
    private int resetX, resetY, doneX, doneY;
    private int insX, insY;

    public JayverHudEditorScreen(Screen parent) {
        super(Component.literal("HUD Editor"));
        this.parent = parent;
    }

    private JayverClientState state() {
        return JayverClient26Mod.state();
    }

    @Override
    protected void init() {
        super.init();
        openFade = 0.0f;
        panelFade = 0.0f;
        lastFrameNs = System.nanoTime();
    }

    private void ensureWidths() {
        if (widthsReady) {
            return;
        }
        widthsReady = true;
        Font f = Theme.textRenderer();
        wTitle = f.width(TITLE_COMP);
        wHint = f.width(HINT_COMP);
        wReset = f.width(LBL_RESET);
        wDone = f.width(LBL_DONE);
        wShown = f.width(LBL_SHOWN);
        wHidden = f.width(LBL_HIDDEN);
        wiRefresh = f.width(IC_REFRESH);
        wiCheck = f.width(IC_CHECK);
        wiPlus = f.width(IC_PLUS);
        wiMinus = f.width(IC_MINUS);
    }

    private void computeChromeLayout(int dw, int dh) {
        barW = Math.min(dw - 24, wHint + 28 + RESET_BTN_W + 6 + DONE_BTN_W + 16);
        barX = (dw - barW) / 2;
        barY = dh - 14 - BAR_H;

        doneX = barX + barW - 5 - DONE_BTN_W;
        doneY = barY + (BAR_H - BAR_BTN_H) / 2;
        resetX = doneX - 6 - RESET_BTN_W;
        resetY = doneY;

        insX = (dw - INSPECTOR_W) / 2;
        insY = barY - 8 - INSPECTOR_H;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        ensureWidths();
        long nowNs = System.nanoTime();
        double dt = lastFrameNs == 0L ? (1.0 / 60.0) : Math.max(0.0, Math.min(0.25, (nowNs - lastFrameNs) / 1.0e9));
        lastFrameNs = nowNs;

        openFade = approach(openFade, 1.0f, dt, OPEN_TAU_SEC);
        float fade = Ease.easeOutCubic(openFade);
        JayverClientState state = state();
        HudWidget selected = selectedWidget(state);
        panelFade = approach(panelFade, selected != null ? 1.0f : 0.0f, dt, PANEL_TAU_SEC);

        // Dark smoked-glass veil over live world.
        int bgA = Math.round(fade * 145.0f);
        context.fill(0, 0, width, height, (bgA << 24) | 0x06080C);

        // Subtle center guide crosshairs while dragging.
        if (dragging != null) {
            context.fill(width / 2, 0, width / 2 + 1, height, 0x26FFFFFF);
            context.fill(0, height / 2, width, height / 2 + 1, 0x26FFFFFF);
        }

        // 1. Live HUD widgets & snap guides in exact Minecraft GUI space.
        if (state != null) {
            for (HudWidget widget : state.hud().all()) {
                drawWidget(context, state, widget, mouseX, mouseY);
            }
            if (dragging != null) {
                if (hasSnapX) {
                    context.fill(snapGuideX, 0, snapGuideX + 1, height,
                            snapXIsCenter ? CENTER_SNAP_COLOR : EDGE_SNAP_COLOR);
                }
                if (hasSnapY) {
                    context.fill(0, snapGuideY, width, snapGuideY + 1,
                            snapYIsCenter ? CENTER_SNAP_COLOR : EDGE_SNAP_COLOR);
                }
            }
        }

        // 2. Editor chrome in normalized 960x540 JayverDisplaySpace (zero ballooning at 3x/4x).
        int dw = JayverDisplaySpace.widthNormalized();
        int dh = JayverDisplaySpace.heightNormalized();
        int mx = JayverDisplaySpace.mouseXNormalized(mouseX);
        int my = JayverDisplaySpace.mouseYNormalized(mouseY);
        computeChromeLayout(dw, dh);

        JayverDisplaySpace.beginNormalized(context);
        try {
            // Top centered title pill.
            int pillW = wTitle + 28;
            int pillH = 22;
            int pillX = (dw - pillW) / 2;
            int pillY = 12 - Math.round((1.0f - fade) * 6.0f);
            JayverFx.shadow(context, pillX, pillY, pillW, pillH, 11.0f, 8.0f, scaleAlpha(0x66000000, fade));
            JayverFx.hudGlassCustom(context, pillX, pillY, pillW, pillH, 11.0f,
                    scaleAlpha(0xEC0C0F15, fade), scaleAlpha(0x2EFFFFFF, fade), scaleAlpha(0x12FFFFFF, fade));
            JayverFx.topSpecular(context, pillX, pillY, pillW, 11.0f, scaleAlpha(0x20FFFFFF, fade));
            Theme.brand(context, TITLE_COMP, pillX + 14,
                    Math.round(JayverFx.uiCenterY(pillY, pillH)) + 1, scaleAlpha(Theme.TEXT_PRIMARY, fade));

            // Selected widget floating inspector pill.
            if (selected != null && panelFade > 0.02f) {
                drawInspectorPill(context, selected, mx, my, dt, panelFade * fade);
            }

            // Floating bottom toolbar pill.
            int barDrawY = barY + Math.round((1.0f - fade) * 8.0f);
            JayverFx.shadow(context, barX, barDrawY, barW, BAR_H, 8.5f, 10.0f, scaleAlpha(0x78000000, fade));
            JayverFx.hudGlassCustom(context, barX, barDrawY, barW, BAR_H, 8.5f,
                    scaleAlpha(0xEE0C0F15, fade), scaleAlpha(0x2EFFFFFF, fade), scaleAlpha(0x12FFFFFF, fade));
            JayverFx.topSpecular(context, barX, barDrawY, barW, 8.5f, scaleAlpha(0x1CFFFFFF, fade));

            if (barW >= wHint + RESET_BTN_W + DONE_BTN_W + 32) {
                Theme.uiSmall(context, HINT_COMP, barX + 12,
                        Math.round(JayverFx.uiSmallCenterY(barDrawY, BAR_H)),
                        scaleAlpha(Theme.TEXT_MUTED, fade));
            }

            int btnYOff = barDrawY + (BAR_H - BAR_BTN_H) / 2;
            hReset = approach(hReset, inside(mx, my, resetX, resetY, RESET_BTN_W, BAR_BTN_H) ? 1.0f : 0.0f, dt, HOVER_TAU_SEC);
            hDone = approach(hDone, inside(mx, my, doneX, doneY, DONE_BTN_W, BAR_BTN_H) ? 1.0f : 0.0f, dt, HOVER_TAU_SEC);

            drawBarButton(context, resetX, btnYOff, RESET_BTN_W, BAR_BTN_H,
                    IC_REFRESH, wiRefresh, LBL_RESET, wReset, false, hReset, fade);
            drawBarButton(context, doneX, btnYOff, DONE_BTN_W, BAR_BTN_H,
                    IC_CHECK, wiCheck, LBL_DONE, wDone, true, hDone, fade);
        } finally {
            JayverDisplaySpace.endNormalized(context);
        }
    }

    private void drawInspectorPill(GuiGraphicsExtractor ctx, HudWidget widget,
                                   int mx, int my, double dt, float fade) {
        int slideY = Math.round((1.0f - panelFade) * 6.0f);
        int y = insY + slideY;
        JayverFx.shadow(ctx, insX, y, INSPECTOR_W, INSPECTOR_H, 8.0f, 10.0f, scaleAlpha(0x70000000, fade));
        JayverFx.hudGlassCustom(ctx, insX, y, INSPECTOR_W, INSPECTOR_H, 8.0f,
                scaleAlpha(0xEE0D1017, fade), scaleAlpha(0x34FFFFFF, fade), scaleAlpha(0x14FFFFFF, fade));
        JayverFx.topSpecular(ctx, insX, y, INSPECTOR_W, 8.0f, scaleAlpha(0x20FFFFFF, fade));

        Theme.ui(ctx, Theme.ui(widget.label()), insX + 12,
                Math.round(JayverFx.uiCenterY(y, INSPECTOR_H)), scaleAlpha(Theme.TEXT_PRIMARY, fade));

        String pct = Math.round(widget.scale() * 100) + "%";
        Theme.uiSmall(ctx, Theme.uiSmall(pct), insX + 114,
                Math.round(JayverFx.uiSmallCenterY(y, INSPECTOR_H)), scaleAlpha(Theme.TEXT_MUTED, fade));

        int btnY = y + 5;
        int btnH = 18;
        int visX = insX + 150;
        int visW = 56;
        int minX = insX + 210;
        int plsX = insX + 232;

        hVis = approach(hVis, inside(mx, my, visX, insY + 5, visW, btnH) ? 1.0f : 0.0f, dt, HOVER_TAU_SEC);
        hMinus = approach(hMinus, inside(mx, my, minX, insY + 5, 18, btnH) ? 1.0f : 0.0f, dt, HOVER_TAU_SEC);
        hPlus = approach(hPlus, inside(mx, my, plsX, insY + 5, 18, btnH) ? 1.0f : 0.0f, dt, HOVER_TAU_SEC);

        boolean shown = widget.isVisible();
        JayverFx.hudGlassCustom(ctx, visX, btnY, visW, btnH, 5.0f,
                scaleAlpha(shown ? Ease.lerpColor(0x3028B37C, 0x4634D399, hVis)
                        : Ease.lerpColor(0xFF171B24, 0xFF212734, hVis), fade),
                scaleAlpha(shown ? 0x8034D399 : Ease.lerpColor(0x22FFFFFF, 0x42FFFFFF, hVis), fade),
                scaleAlpha(shown ? 0x4034D399 : 0x10FFFFFF, fade));
        Component vl = shown ? LBL_SHOWN : LBL_HIDDEN;
        int vw = shown ? wShown : wHidden;
        Theme.uiSmall(ctx, vl, visX + (visW - vw) / 2, Math.round(JayverFx.uiSmallCenterY(btnY, btnH)),
                scaleAlpha(shown ? Theme.EMERALD : Theme.TEXT_SECONDARY, fade));

        drawTinyIconBtn(ctx, minX, btnY, 18, btnH, IC_MINUS, wiMinus, hMinus, fade);
        drawTinyIconBtn(ctx, plsX, btnY, 18, btnH, IC_PLUS, wiPlus, hPlus, fade);
    }

    private void drawTinyIconBtn(GuiGraphicsExtractor ctx, int x, int y, int w, int h,
                                 Component icon, int iconW, float hoverT, float fade) {
        JayverFx.hudGlassCustom(ctx, x, y, w, h, 5.0f,
                scaleAlpha(Ease.lerpColor(0xFF171B24, 0xFF232936, hoverT), fade),
                scaleAlpha(Ease.lerpColor(0x22FFFFFF, 0x44FFFFFF, hoverT), fade),
                scaleAlpha(0x10FFFFFF, fade));
        JayverFx.iconCentered(ctx, icon, iconW, x, y, w, h,
                scaleAlpha(Ease.lerpColor(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, hoverT), fade));
    }

    private void drawBarButton(GuiGraphicsExtractor ctx, int x, int y, int w, int h,
                               Component icon, int iconW, Component label, int labelW,
                               boolean accent, float hoverT, float fade) {
        int fill = accent
                ? Ease.lerpColor(0xFF248F66, 0xFF2DB37E, hoverT)
                : Ease.lerpColor(0xFF171B24, 0xFF222836, hoverT);
        int topB = accent
                ? Ease.lerpColor(0x66FFFFFF, 0x99FFFFFF, hoverT)
                : Ease.lerpColor(0x24FFFFFF, 0x44FFFFFF, hoverT);
        int botB = accent ? 0x3310503A : 0x10FFFFFF;
        JayverFx.hudGlassCustom(ctx, x, y, w, h, 5.5f,
                scaleAlpha(fill, fade), scaleAlpha(topB, fade), scaleAlpha(botB, fade));
        int gap = 5;
        int contentW = iconW + gap + labelW;
        int sx = x + (w - contentW) / 2;
        int fg = scaleAlpha(accent ? 0xFFFFFFFF : Ease.lerpColor(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, hoverT), fade);
        JayverFx.icon(ctx, icon, sx, Math.round(JayverFx.iconCenterY(y, h)), fg);
        Theme.ui(ctx, label, sx + iconW + gap, Math.round(JayverFx.uiCenterY(y, h)), fg);
    }

    private String cachedDragTag = "";
    private int cachedDragTagW;
    private int lastDragX = Integer.MIN_VALUE;
    private int lastDragY = Integer.MIN_VALUE;
    private String lastDragId = "";

    private void drawWidget(GuiGraphicsExtractor context, JayverClientState state,
                            HudWidget widget, int mouseX, int mouseY) {
        int px = widget.pixelX(width);
        int py = widget.pixelY(height);
        int pw = (int) Math.ceil(widget.scaledWidth());
        int ph = (int) Math.ceil(widget.scaledHeight());
        boolean hidden = !widget.isVisible();
        boolean selected = widget.id().equals(selectedId);
        boolean isDragging = widget == dragging;
        boolean hover = inside(mouseX, mouseY, px, py, pw, ph);

        state.hudRenderer().renderPreview(context, minecraft, state, widget, width, height);

        int rx = px - 2;
        int ry = py - 2;
        int rw = pw + 4;
        int rh = ph + 4;

        if (hidden) {
            JayverFx.hudGlassCustom(context, rx, ry, rw, rh, 4.0f,
                    0x9906080C, 0x26FFFFFF, 0x10FFFFFF);
        } else if (hover && !selected) {
            JayverFx.roundedGradientBorder(context, rx, ry, rw, rh, 4.0f, 1, 0x60FFFFFF, 0x28FFFFFF);
        }

        if (selected || hover || hidden) {
            String tag;
            int tw;
            if (isDragging) {
                if (px != lastDragX || py != lastDragY || !widget.id().equals(lastDragId)) {
                    lastDragX = px;
                    lastDragY = py;
                    lastDragId = widget.id();
                    String horiz = px < width / 3 ? "Left" : (px + pw > (width * 2) / 3 ? "Right" : "Center");
                    String vert = py < height / 3 ? "Top" : (py + ph > (height * 2) / 3 ? "Bottom" : "Mid");
                    cachedDragTag = px + ", " + py + "  \u00b7  " + vert + "-" + horiz;
                    cachedDragTagW = Theme.uiWidth(cachedDragTag) + 8;
                }
                tag = cachedDragTag;
                tw = cachedDragTagW;
            } else {
                tag = hidden
                        ? widget.label() + " (hidden)"
                        : widget.label() + "  " + Math.round(widget.scale() * 100) + "%";
                tw = Theme.uiWidth(tag) + 8;
            }
            int tagX = Math.max(2, Math.min(width - tw - 2, px));
            int tagY = py >= 15 ? py - 14 : py + ph + 3;
            JayverFx.roundedFill(context, tagX, tagY, tw, 12, 3.5f, 0xEE0B0E14);
            JayverFx.roundedGradientBorder(context, tagX, tagY, tw, 12, 3.5f, 1,
                    selected ? 0x5534D399 : 0x24FFFFFF, 0x10FFFFFF);
            Theme.ui(context, tag, tagX + 4, Math.round(JayverFx.uiCenterY(tagY, 12)),
                    hidden ? Theme.TEXT_MUTED : (selected ? Theme.EMERALD : Theme.TEXT_PRIMARY));
        }

        if (selected) {
            JayverFx.roundedGradientBorder(context, rx, ry, rw, rh, 4.0f, 1,
                    SELECTED_BORDER_TOP, SELECTED_BORDER_BOTTOM);
            // Crisp rounded corner resize handle pill (no raw square fills).
            JayverFx.roundedFill(context, px + pw - 6, py + ph - 6, 8, 8, 4.0f, Theme.EMERALD);
            JayverFx.roundedFill(context, px + pw - 4.5f, py + ph - 4.5f, 5, 5, 2.5f, Theme.OBSIDIAN);
        }
    }

    private void resetLayout() {
        JayverClientState state = state();
        if (state != null) {
            state.hud().resetToDefaults();
            state.hud().clampAll(width, height);
            selectedId = null;
            dragging = null;
            resizing = null;
            clearSnapGuides();
        }
    }

    private void clearSnapGuides() {
        hasSnapX = false;
        hasSnapY = false;
    }

    private HudWidget selectedWidget(JayverClientState state) {
        if (state == null || selectedId == null) {
            return null;
        }
        return state.hud().get(selectedId).orElse(null);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        boolean left = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
        boolean right = event.button() == InputConstants.MOUSE_BUTTON_RIGHT;
        if (!left && !right) {
            return true;
        }

        int dw = JayverDisplaySpace.widthNormalized();
        int dh = JayverDisplaySpace.heightNormalized();
        computeChromeLayout(dw, dh);
        double nmx = JayverDisplaySpace.mouseXNormalized(event.x());
        double nmy = JayverDisplaySpace.mouseYNormalized(event.y());

        // Bottom normalized toolbar pill.
        if (inside(nmx, nmy, barX, barY, barW, BAR_H)) {
            if (left) {
                if (inside(nmx, nmy, doneX, doneY, DONE_BTN_W, BAR_BTN_H)) {
                    JayverFx.playClick();
                    onClose();
                    return true;
                }
                if (inside(nmx, nmy, resetX, resetY, RESET_BTN_W, BAR_BTN_H)) {
                    JayverFx.playClick();
                    resetLayout();
                    return true;
                }
            }
            return true;
        }

        JayverClientState panelState = state();
        HudWidget selected = left ? selectedWidget(panelState) : null;
        if (selected != null) {
            // Selected inspector pill (normalized coordinates).
            if (inside(nmx, nmy, insX, insY, INSPECTOR_W, INSPECTOR_H)) {
                if (inside(nmx, nmy, insX + 150, insY + 5, 56, 18)) {
                    JayverFx.playClick();
                    selected.setVisible(!selected.isVisible());
                    return true;
                }
                if (inside(nmx, nmy, insX + 210, insY + 5, 18, 18)) {
                    JayverFx.playClick();
                    selected.adjustScale(-1);
                    selected.clampToScreen(width, height);
                    return true;
                }
                if (inside(nmx, nmy, insX + 232, insY + 5, 18, 18)) {
                    JayverFx.playClick();
                    selected.adjustScale(1);
                    selected.clampToScreen(width, height);
                    return true;
                }
                return true;
            }

            // Rounded resize handle hit check (GUI space).
            int spx = selected.pixelX(width);
            int spy = selected.pixelY(height);
            int spw = (int) Math.ceil(selected.scaledWidth());
            int sph = (int) Math.ceil(selected.scaledHeight());
            if (inside(event.x(), event.y(), spx + spw - 8, spy + sph - 8, 14, 14)) {
                resizing = selected;
                dragging = null;
                clearSnapGuides();
                resizeOriginX = spx;
                resizeOriginY = spy;
                resizeBaseW = selected.baseWidthPx();
                resizeBaseH = selected.baseHeightPx();
                resizeStartScale = selected.scale();
                resizePointerX = event.x();
                resizePointerY = event.y();
                return true;
            }
        }

        JayverClientState state = state();
        if (state != null) {
            HudWidget hit = null;
            int hitPx = 0;
            int hitPy = 0;
            for (HudWidget widget : state.hud().all()) {
                int px = widget.pixelX(width);
                int py = widget.pixelY(height);
                int pw = (int) Math.ceil(widget.scaledWidth());
                int ph = (int) Math.ceil(widget.scaledHeight());
                if (inside(event.x(), event.y(), px, py, pw, ph)) {
                    hit = widget;
                    hitPx = px;
                    hitPy = py;
                }
            }
            if (hit != null) {
                if (right) {
                    JayverFx.playClick();
                    hit.setVisible(!hit.isVisible());
                    return true;
                }
                if (left) {
                    JayverFx.playClick();
                    selectedId = hit.id();
                    dragging = hit;
                    resizing = null;
                    clearSnapGuides();
                    grabDX = (int) Math.round(event.x()) - hitPx;
                    grabDY = (int) Math.round(event.y()) - hitPy;
                    return true;
                }
            }
        }
        selectedId = null;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (resizing != null) {
            double dx = event.x() - resizePointerX;
            double dy = event.y() - resizePointerY;
            double startW = resizeBaseW * resizeStartScale;
            double startH = resizeBaseH * resizeStartScale;
            double sx = (startW + dx) / resizeBaseW;
            double sy = (startH + dy) / resizeBaseH;
            resizing.setScale((sx + sy) / 2.0);
            resizing.setPixelPosition((int) Math.round(resizeOriginX),
                    (int) Math.round(resizeOriginY), width, height);
            resizing.clampToScreen(width, height);
            return true;
        }
        if (dragging != null) {
            int rawX = (int) Math.round(event.x()) - grabDX;
            int rawY = (int) Math.round(event.y()) - grabDY;
            int dw = (int) Math.ceil(dragging.scaledWidth());
            int dh = (int) Math.ceil(dragging.scaledHeight());

            bestSnapX = rawX;
            bestDistX = SNAP_THRESHOLD_PX + 1;
            hasSnapX = false;
            bestSnapY = rawY;
            bestDistY = SNAP_THRESHOLD_PX + 1;
            hasSnapY = false;

            // Screen center magnetic snap.
            int screenCX = width / 2;
            int screenCY = height / 2;
            testSnapX(rawX, dw / 2, screenCX, true);
            testSnapY(rawY, dh / 2, screenCY, true);

            // Neighbor widget magnetic snap (zero array allocations).
            JayverClientState st = state();
            if (st != null) {
                for (HudWidget other : st.hud().all()) {
                    if (other == dragging || !other.isVisible()) {
                        continue;
                    }
                    int ox = other.pixelX(width);
                    int oy = other.pixelY(height);
                    int ow = (int) Math.ceil(other.scaledWidth());
                    int oh = (int) Math.ceil(other.scaledHeight());

                    testSnapX(rawX, 0, ox, false);
                    testSnapX(rawX, 0, ox + ow, false);
                    testSnapX(rawX, dw, ox, false);
                    testSnapX(rawX, dw, ox + ow, false);
                    testSnapX(rawX, dw / 2, ox + ow / 2, false);

                    testSnapY(rawY, 0, oy, false);
                    testSnapY(rawY, 0, oy + oh, false);
                    testSnapY(rawY, dh, oy, false);
                    testSnapY(rawY, dh, oy + oh, false);
                    testSnapY(rawY, dh / 2, oy + oh / 2, false);
                }
            }

            if (!hasSnapX) {
                bestSnapX = HudWidget.snapToGrid(rawX);
            }
            if (!hasSnapY) {
                bestSnapY = HudWidget.snapToGrid(rawY);
            }
            dragging.setPixelPosition(bestSnapX, bestSnapY, width, height);
            dragging.clampToScreen(width, height);
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    private void testSnapX(int rawX, int edgeOff, int target, boolean isCenter) {
        int d = Math.abs((rawX + edgeOff) - target);
        if (d < bestDistX) {
            bestDistX = d;
            bestSnapX = target - edgeOff;
            hasSnapX = true;
            snapGuideX = target;
            snapXIsCenter = isCenter;
        }
    }

    private void testSnapY(int rawY, int edgeOff, int target, boolean isCenter) {
        int d = Math.abs((rawY + edgeOff) - target);
        if (d < bestDistY) {
            bestDistY = d;
            bestSnapY = target - edgeOff;
            hasSnapY = true;
            snapGuideY = target;
            snapYIsCenter = isCenter;
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = null;
        resizing = null;
        clearSnapGuides();
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amountX, double amountY) {
        JayverClientState state = state();
        if (state != null && amountY != 0) {
            HudWidget hit = null;
            for (HudWidget widget : state.hud().all()) {
                int px = widget.pixelX(width);
                int py = widget.pixelY(height);
                int pw = (int) Math.ceil(widget.scaledWidth());
                int ph = (int) Math.ceil(widget.scaledHeight());
                if (inside(mouseX, mouseY, px, py, pw, ph)) {
                    hit = widget;
                }
            }
            if (hit != null) {
                hit.adjustScale(amountY);
                hit.clampToScreen(width, height);
                return true;
            }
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

    private static float approach(float current, float target, double dt, double tau) {
        if (dt <= 0.0) {
            return current;
        }
        float factor = (float) (1.0 - Math.exp(-dt / tau));
        float next = current + (target - current) * factor;
        return Math.abs(target - next) < 0.002f ? target : next;
    }

    private static int scaleAlpha(int argb, float mul) {
        int a = Math.round(((argb >>> 24) & 0xFF) * Math.max(0.0f, Math.min(1.0f, mul)));
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
