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

        Theme.centeredText(context, "HUD EDITOR", width, 10, Theme.TEXT_PRIMARY);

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

        Theme.text(context, "Drag to move  \u00b7  scroll to scale  \u00b7  right-click to hide",
                8, height - 44, Theme.TEXT_MUTED);

        // Selected-widget controls: visibility toggle + scale stepper.
        drawSelectedPanel(context, state, mouseX, mouseY);

        button(context, "Reset Layout", resetX(), buttonY(), mouseX, mouseY, () -> {
            if (state() != null) {
                state().hud().resetToDefaults();
                state().hud().clampAll(width, height);
                selectedId = null;
                dragging = null;
            }
        });
        button(context, "Done", doneX(), buttonY(), mouseX, mouseY, this::onClose);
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
        Theme.pill(context, x, y, PANEL_W, PANEL_H, false);
        Theme.text(context, widget.label(), x + 8, y + 9, Theme.TEXT_PRIMARY);
        String pct = Math.round(widget.scale() * 100) + "%";
        Theme.text(context, pct, x + 112, y + 9, Theme.TEXT_MUTED);

        panelButton(context, "Visible", x + 150, y + 4, 56, 18,
                widget.isVisible(), mouseX, mouseY);
        panelButton(context, "\u2212", x + 210, y + 4, 18, 18, false, mouseX, mouseY);
        panelButton(context, "+", x + 232, y + 4, 18, 18, false, mouseX, mouseY);
    }

    private void panelButton(GuiGraphicsExtractor context, String label, int x, int y, int w, int h,
                             boolean active, int mouseX, int mouseY) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        Theme.pill(context, x, y, w, h, hover);
        int color = active ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED;
        int tw = Theme.textRenderer().width(label);
        Theme.text(context, label, x + (w - tw) / 2, y + (h - 8) / 2, hover ? Theme.TEXT_PRIMARY : color);
    }

    private void drawWidget(GuiGraphicsExtractor context, HudWidget widget, int mouseX, int mouseY) {
        int px = widget.pixelX(width);
        int py = widget.pixelY(height);
        int pw = (int) Math.ceil(widget.scaledWidth());
        int ph = (int) Math.ceil(widget.scaledHeight());
        boolean hidden = !widget.isVisible();
        boolean selected = widget.id().equals(selectedId);
        boolean hover = inside(mouseX, mouseY, px, py, pw, ph);

        Theme.pill(context, px, py, pw, ph, hover && !hidden);
        if (hidden) {
            context.fill(px, py, px + pw, py + ph, 0x99090A0C);
        }

        String label = widget.label() + "  " + Math.round(widget.scale() * 100) + "%";
        Theme.text(context, label, px + 6, py + Math.max(2, (ph - 8) / 2),
                hidden ? Theme.TEXT_MUTED : Theme.TEXT_PRIMARY);

        if (selected) {
            context.fill(px - 1, py - 1, px + pw + 1, py, Theme.ACCENT_LIVE);
            context.fill(px - 1, py + ph, px + pw + 1, py + ph + 1, Theme.ACCENT_LIVE);
            context.fill(px - 1, py, px, py + ph, Theme.ACCENT_LIVE);
            context.fill(px + pw, py, px + pw + 1, py + ph, Theme.ACCENT_LIVE);
        }
    }

    private void button(GuiGraphicsExtractor context, String label, int x, int y, int mouseX, int mouseY, Runnable action) {
        boolean hover = inside(mouseX, mouseY, x, y, BUTTON_W, BUTTON_H);
        Theme.pill(context, x, y, BUTTON_W, BUTTON_H, hover);
        int tw = Theme.textRenderer().width(label);
        Theme.text(context, label, x + (BUTTON_W - tw) / 2, y + (BUTTON_H - 8) / 2,
                hover ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);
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

        // Footer buttons.
        if (left && inside(event.x(), event.y(), doneX(), buttonY(), BUTTON_W, BUTTON_H)) {
            onClose();
            return true;
        }
        if (left && inside(event.x(), event.y(), resetX(), buttonY(), BUTTON_W, BUTTON_H)) {
            JayverClientState state = state();
            if (state != null) {
                state.hud().resetToDefaults();
                state.hud().clampAll(width, height);
                selectedId = null;
                dragging = null;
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
        if (dragging != null) {
            dragging.dragBy(deltaX, deltaY, width, height);
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = null;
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
