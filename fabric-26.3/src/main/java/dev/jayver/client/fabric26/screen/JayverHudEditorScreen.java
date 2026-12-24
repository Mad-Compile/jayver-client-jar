package dev.jayver.client.fabric26.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.jayver.client.core.hud.HudWidget;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Drag-and-drop HUD editor: move widgets (8px grid snap with live snap lines),
 * scroll-wheel scale, right-click hides/shows, plus Reset Layout and Done.
 */
public final class JayverHudEditorScreen extends Screen {

    private static final int BUTTON_W = 110;
    private static final int BUTTON_H = 24;

    private final Screen parent;
    private String selectedId;
    private HudWidget dragging;
    /** Pointer-to-widget-origin offset recorded when a drag starts (GrabOffset). */
    private int grabDX;
    private int grabDY;
    /** Anchor-locked corner resize state (snapshot taken on pointer-down). */
    private HudWidget resizing;
    private double resizeOriginX;
    private double resizeOriginY;
    private int resizeBaseW;
    private int resizeBaseH;
    private double resizeStartScale;
    private double resizePointerX;
    private double resizePointerY;

    public JayverHudEditorScreen(Screen parent) {
        super(Component.literal("HUD Editor"));
        this.parent = parent;
    }

    private JayverClientState state() {
        return JayverClient26Mod.state();
    }

    // ------------------------------------------------------------------
    // Rendering
    // ------------------------------------------------------------------

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        JayverClientState state = state();
        Theme.canvas(context, width, height, 0xB3); // game stays visible behind

        Theme.centeredText(context, "HUD EDITOR", width, 10, Theme.MC_TEXT);

        if (state != null) {
            for (HudWidget widget : state.hud().all()) {
                drawWidget(context, widget, mouseX, mouseY);
            }

            // Live snap lines while dragging.
            if (dragging != null) {
                int sx = dragging.pixelX(width);
                int sy = dragging.pixelY(height);
                context.fill(sx, 0, sx + 1, height, Theme.SNAP_LINE);
                context.fill(0, sy, width, sy + 1, Theme.SNAP_LINE);
            }
        }

        // Selected-widget controls: visibility toggle + scale stepper.
        drawSelectedPanel(context, state, mouseX, mouseY);

        // Footer toolbar — drawn LAST, at full opacity, over everything else.
        Theme.mcText(context, "Drag to move  \u00b7  scroll to scale  \u00b7  right-click to hide",
                8, height - 44, Theme.MC_TEXT_LORE);
        button(context, "Reset Layout", resetX(), buttonY(), mouseX, mouseY, this::resetLayout);
        button(context, "Done", doneX(), buttonY(), mouseX, mouseY, this::onClose);
    }

    private void resetLayout() {
        JayverClientState state = state();
        if (state != null) {
            state.hud().resetToDefaults();
            state.hud().clampAll(width, height);
            selectedId = null;
            dragging = null;
            resizing = null;
        }
    }

    // ------------------------------------------------------------------
    // Selected-widget panel
    // ------------------------------------------------------------------

    private static final int PANEL_X = 12;
    private static final int PANEL_W = 252;
    private static final int PANEL_H = 26;

    private int panelY() {
        return height - 70;
    }

    private HudWidget selectedWidget(JayverClientState state) {
        if (state == null || selectedId == null) {
            return null;
        }
        return state.hud().get(selectedId).orElse(null);
    }

    private void drawSelectedPanel(GuiGraphicsExtractor context, JayverClientState state,
                                   int mouseX, int mouseY) {
        HudWidget widget = selectedWidget(state);
        if (widget == null) {
            return;
        }
        int x = PANEL_X;
        int y = panelY();
        Theme.bevelPanel(context, x, y, PANEL_W, PANEL_H, Theme.MC_BODY);
        Theme.mcText(context, widget.label(), x + 8, y + 9, Theme.MC_TEXT);
        String pct = Math.round(widget.scale() * 100) + "%";
        Theme.mcText(context, pct, x + 112, y + 9, Theme.MC_TEXT_LORE);

        panelButton(context, "Visible", x + 150, y + 4, 56, 18,
                widget.isVisible(), mouseX, mouseY);
        panelButton(context, "\u2212", x + 210, y + 4, 18, 18, false, mouseX, mouseY);
        panelButton(context, "+", x + 232, y + 4, 18, 18, false, mouseX, mouseY);
    }

    private void panelButton(GuiGraphicsExtractor context, String label, int x, int y, int w, int h,
                             boolean active, int mouseX, int mouseY) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        Theme.bevelSlot(context, x, y, w, h, hover, false);
        int color = active ? Theme.MC_TEXT : Theme.MC_TEXT_LORE;
        int tw = Theme.textRenderer().width(label);
        Theme.mcText(context, label, x + (w - tw) / 2, y + (h - 8) / 2, hover ? Theme.MC_TEXT : color);
    }

    private void drawWidget(GuiGraphicsExtractor context, HudWidget widget, int mouseX, int mouseY) {
        // trueBounds — the strict (<) hit-test rectangle.
        int px = widget.pixelX(width);
        int py = widget.pixelY(height);
        int pw = (int) Math.ceil(widget.scaledWidth());
        int ph = (int) Math.ceil(widget.scaledHeight());
        boolean hidden = !widget.isVisible();
        boolean selected = widget.id().equals(selectedId);
        boolean hover = inside(mouseX, mouseY, px, py, pw, ph);

        // renderBounds — the pill is drawn 1px outside the hit-test rect.
        int rx = px - 1;
        int ry = py - 1;
        int rw = pw + 2;
        int rh = ph + 2;

        Theme.bevelSlot(context, rx, ry, rw, rh, hover && !hidden, selected && !hidden);
        if (hidden) {
            context.fill(rx, ry, rx + rw, ry + rh, 0x99090A0C);
        }

        String label = widget.label() + "  " + Math.round(widget.scale() * 100) + "%";
        // Stable width: trim to the widget so labels never spill into neighbours.
        label = Theme.textRenderer().plainSubstrByWidth(label, Math.max(0, pw - 12));
        Theme.mcText(context, label, px + 6, py + Math.max(2, (ph - 8) / 2),
                hidden ? Theme.MC_TEXT_LORE : Theme.MC_TEXT);

        if (selected) {
            context.fill(rx - 1, ry - 1, rx + rw + 1, ry, Theme.MC_ACCENT);
            context.fill(rx - 1, ry + rh, rx + rw + 1, ry + rh + 1, Theme.MC_ACCENT);
            context.fill(rx - 1, ry, rx, ry + rh, Theme.MC_ACCENT);
            context.fill(rx + rw, ry, rx + rw + 1, ry + rh, Theme.MC_ACCENT);
            // Corner resize handle in the trueBounds' bottom-right.
            context.fill(px + pw - 8, py + ph - 8, px + pw, py + ph, Theme.MC_ACCENT);
            context.fill(px + pw - 7, py + ph - 7, px + pw - 1, py + ph - 1, Theme.OBSIDIAN);
        }
    }

    private void button(GuiGraphicsExtractor context, String label, int x, int y, int mouseX, int mouseY, Runnable action) {
        boolean hover = inside(mouseX, mouseY, x, y, BUTTON_W, BUTTON_H);
        Theme.bevelSlot(context, x, y, BUTTON_W, BUTTON_H, hover, false);
        int tw = Theme.textRenderer().width(label);
        Theme.mcText(context, label, x + (BUTTON_W - tw) / 2, y + (BUTTON_H - 8) / 2,
                hover ? Theme.MC_TEXT : Theme.MC_TEXT_LORE);
        // click handling is done in mouseClicked via the same coordinates
    }

    // ------------------------------------------------------------------
    // Input
    // ------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        // SDL3: only LMB acts on buttons/widgets, only RMB hides — never
        // compare against raw 0/1 on 26.3.
        boolean left = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
        boolean right = event.button() == InputConstants.MOUSE_BUTTON_RIGHT;
        if (!left && !right) {
            return true;
        }

        // Footer band (y >= height-40): Done/Reset first, then swallow the
        // rest so widgets behind the toolbar can never be grabbed through it.
        if (event.y() >= height - 40) {
            if (left) {
                if (inside(event.x(), event.y(), doneX(), buttonY(), BUTTON_W, BUTTON_H)) {
                    onClose();
                    return true;
                }
                if (inside(event.x(), event.y(), resetX(), buttonY(), BUTTON_W, BUTTON_H)) {
                    resetLayout();
                    return true;
                }
            }
            return true;
        }

        // Selected-widget panel (checked before the widget hit-test so the
        // controls always win over a widget sitting behind them).
        JayverClientState panelState = state();
        HudWidget selected = left ? selectedWidget(panelState) : null;
        if (selected != null) {
            int px = PANEL_X;
            int py = panelY();
            if (inside(event.x(), event.y(), px, py, PANEL_W, PANEL_H)) {
                if (inside(event.x(), event.y(), px + 150, py + 4, 56, 18)) {
                    selected.setVisible(!selected.isVisible());
                    return true;
                }
                if (inside(event.x(), event.y(), px + 210, py + 4, 18, 18)) {
                    selected.adjustScale(-1);
                    selected.clampToScreen(width, height);
                    return true;
                }
                if (inside(event.x(), event.y(), px + 232, py + 4, 18, 18)) {
                    selected.adjustScale(1);
                    selected.clampToScreen(width, height);
                    return true;
                }
                return true; // swallow body clicks
            }

            // Corner resize handle (12×12 around the trueBounds' bottom-right).
            int spx = selected.pixelX(width);
            int spy = selected.pixelY(height);
            int spw = (int) Math.ceil(selected.scaledWidth());
            int sph = (int) Math.ceil(selected.scaledHeight());
            if (inside(event.x(), event.y(), spx + spw - 9, spy + sph - 9, 12, 12)) {
                resizing = selected;
                dragging = null;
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

        // Widget hit-test (topmost drawn last wins).
        JayverClientState state = state();
        if (state != null) {
            for (HudWidget widget : state.hud().all()) {
                int px = widget.pixelX(width);
                int py = widget.pixelY(height);
                int pw = (int) Math.ceil(widget.scaledWidth());
                int ph = (int) Math.ceil(widget.scaledHeight());
                if (inside(event.x(), event.y(), px, py, pw, ph)) {
                    if (right) {
                        widget.setVisible(!widget.isVisible());
                        return true;
                    }
                    if (left) {
                        selectedId = widget.id();
                        dragging = widget;
                        resizing = null;
                        // GrabOffset: remember where inside the widget the
                        // pointer landed so the widget doesn't jump on drag.
                        grabDX = (int) Math.round(event.x()) - px;
                        grabDY = (int) Math.round(event.y()) - py;
                        return true;
                    }
                }
            }
        }
        selectedId = null;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (resizing != null) {
            // Anchor-locked corner resize: the pointer-down snapshot's origin
            // (top-left) stays put while the scale tracks the pointer along
            // both axes; setScale clamps to [0.5, 2.0] and clampToScreen
            // adjusts x/y independently of the new width/height.
            double dx = event.x() - resizePointerX;
            double dy = event.y() - resizePointerY;
            double startW = resizeBaseW * resizeStartScale;
            double startH = resizeBaseH * resizeStartScale;
            double sx = (startW + dx) / resizeBaseW;
            double sy = (startH + dy) / resizeBaseH;
            resizing.setScale(resizeStartScale * (sx + sy) / 2.0);
            resizing.setPixelPosition((int) Math.round(resizeOriginX),
                    (int) Math.round(resizeOriginY), width, height);
            resizing.clampToScreen(width, height);
            return true;
        }
        if (dragging != null) {
            // GrabOffset drag: position = pointer − recorded offset, grid-snapped.
            int targetX = (int) Math.round(event.x()) - grabDX;
            int targetY = (int) Math.round(event.y()) - grabDY;
            dragging.setPixelPosition(HudWidget.snapToGrid(targetX),
                    HudWidget.snapToGrid(targetY), width, height);
            dragging.clampToScreen(width, height);
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = null;
        resizing = null;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amountX, double amountY) {
        JayverClientState state = state();
        if (state != null && amountY != 0) {
            for (HudWidget widget : state.hud().all()) {
                int px = widget.pixelX(width);
                int py = widget.pixelY(height);
                int pw = (int) Math.ceil(widget.scaledWidth());
                int ph = (int) Math.ceil(widget.scaledHeight());
                if (inside(mouseX, mouseY, px, py, pw, ph)) {
                    widget.adjustScale(amountY);
                    return true;
                }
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

    // ------------------------------------------------------------------
    // Layout helpers
    // ------------------------------------------------------------------

    private int doneX() {
        return width - 12 - BUTTON_W;
    }

    private int resetX() {
        return doneX() - BUTTON_W - 8;
    }

    private int buttonY() {
        return height - 32;
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
