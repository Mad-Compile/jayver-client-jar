package dev.jayver.client.fabric26.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.jayver.client.core.hud.HudWidget;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.Theme;
import dev.jayver.client.fabric26.ui.JayverFx;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Live-preview drag-and-drop HUD editor (MC 26.3):
 * <ul>
 *   <li>Renders live widget previews via {@code HudRenderer#renderPreview}
 *       (with realistic sample data for inactive dynamic widgets).</li>
 *   <li>Magnetic snapping to screen center X/Y and neighboring widget edges
 *       with accent guide lines (falls back to 8px grid when free).</li>
 *   <li>Fixed anchor-locked corner resize ({@code (sx + sy) / 2.0}).</li>
 *   <li>Scroll-wheel scale, right-click hide/show, Reset Layout, and Done.</li>
 * </ul>
 */
public final class JayverHudEditorScreen extends Screen {

    private static final int BUTTON_W = 104;
    private static final int BUTTON_H = 22;
    private static final int SNAP_THRESHOLD_PX = 5;
    private static final int CENTER_SNAP_COLOR = 0xCCE1E5EB;
    private static final int EDGE_SNAP_COLOR = 0xAAC0C7D1;
    private static final int ACTIVE_ACCENT = 0xFFE1E5EB;
    private static final int SELECTED_BORDER_TOP = 0xEEE1E5EB;
    private static final int SELECTED_BORDER_BOTTOM = 0xAA9AA5B2;

    private static final int PANEL_X = 12;
    private static final int PANEL_W = 264;
    private static final int PANEL_H = 26;

    private final Screen parent;
    private String selectedId;
    private HudWidget dragging;
    private int grabDX;
    private int grabDY;

    // Active magnetic snap guides while dragging.
    private boolean hasSnapX;
    private int snapGuideX;
    private boolean snapXIsCenter;
    private boolean hasSnapY;
    private int snapGuideY;
    private boolean snapYIsCenter;

    // Anchor-locked corner resize snapshot taken on pointer-down.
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

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        JayverClientState state = state();
        Theme.canvas(context, width, height, 0x9E);

        // Subtle center crosshairs while dragging to clarify alignment.
        if (dragging != null) {
            context.fill(width / 2, 0, width / 2 + 1, height, 0x22FFFFFF);
            context.fill(0, height / 2, width, height / 2 + 1, 0x22FFFFFF);
        }

        Theme.uiSemi(context, "HUD EDITOR", (width - Theme.uiSemiWidth("HUD EDITOR")) / 2, 10, Theme.TEXT_PRIMARY);

        if (state != null) {
            for (HudWidget widget : state.hud().all()) {
                drawWidget(context, state, widget, mouseX, mouseY);
            }

            // Crisp magnetic snap lines.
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

        drawSelectedPanel(context, state, mouseX, mouseY);

        // Footer toolbar drawn last at full opacity.
        Theme.ui(context, "Drag to move  \u00b7  scroll to scale  \u00b7  right-click to hide",
                12, height - 26, Theme.TEXT_MUTED);
        button(context, "Reset Layout", resetX(), buttonY(), mouseX, mouseY);
        button(context, "Done", doneX(), buttonY(), mouseX, mouseY);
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

    private int panelY() {
        return height - 66;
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
        JayverFx.hudGlassCustom(context, x, y, PANEL_W, PANEL_H, 6.0f,
                0xE60C0F15, 0x38FFFFFF, 0x16FFFFFF);
        Theme.uiSemi(context, widget.label(), x + 10, y + 9, Theme.TEXT_PRIMARY);
        String pct = Math.round(widget.scale() * 100) + "%";
        Theme.ui(context, pct, x + 118, y + 9, Theme.TEXT_MUTED);

        panelButton(context, widget.isVisible() ? "Shown" : "Hidden", x + 156, y + 4, 58, 18,
                widget.isVisible(), mouseX, mouseY);
        panelButton(context, "\u2212", x + 218, y + 4, 18, 18, false, mouseX, mouseY);
        panelButton(context, "+", x + 240, y + 4, 18, 18, false, mouseX, mouseY);
    }

    private void panelButton(GuiGraphicsExtractor context, String label, int x, int y, int w, int h,
                             boolean active, int mouseX, int mouseY) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        int fill = active ? 0x55343B45 : (hover ? 0xCC1E2532 : 0xAA131720);
        int topBorder = active ? 0xAA9AA5B2 : (hover ? 0x55FFFFFF : 0x26FFFFFF);
        int botBorder = active ? 0x669AA5B2 : (hover ? 0x22FFFFFF : 0x10FFFFFF);
        JayverFx.hudGlassCustom(context, x, y, w, h, 4.0f, fill, topBorder, botBorder);
        int tw = Theme.uiWidth(label);
        Theme.ui(context, label, x + (w - tw) / 2, y + (h - 8) / 2,
                active ? ACTIVE_ACCENT : (hover ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED));
    }

    private void drawWidget(GuiGraphicsExtractor context, JayverClientState state,
                            HudWidget widget, int mouseX, int mouseY) {
        int px = widget.pixelX(width);
        int py = widget.pixelY(height);
        int pw = (int) Math.ceil(widget.scaledWidth());
        int ph = (int) Math.ceil(widget.scaledHeight());
        boolean hidden = !widget.isVisible();
        boolean selected = widget.id().equals(selectedId);
        boolean hover = inside(mouseX, mouseY, px, py, pw, ph);

        // Live widget preview (actual rendered HUD output with sample values when inactive).
        state.hudRenderer().renderPreview(context, minecraft, state, widget, width, height);

        int rx = px - 2;
        int ry = py - 2;
        int rw = pw + 4;
        int rh = ph + 4;

        if (hidden) {
            JayverFx.hudGlassCustom(context, rx, ry, rw, rh, 4.0f,
                    0x9906080C, 0x26FFFFFF, 0x10FFFFFF);
        } else if (hover && !selected) {
            JayverFx.roundedGradientBorder(context, rx, ry, rw, rh, 4.0f, 1, 0x55FFFFFF, 0x26FFFFFF);
        }

        // Tiny subtle label tag when hovered, selected, or hidden so layout stays unmistakable.
        if (selected || hover || hidden) {
            String tag = hidden
                    ? widget.label() + " (hidden)"
                    : widget.label() + "  " + Math.round(widget.scale() * 100) + "%";
            int tw = Theme.uiWidth(tag) + 8;
            int tagX = Math.max(2, Math.min(width - tw - 2, px));
            int tagY = py >= 15 ? py - 14 : py + ph + 3;
            JayverFx.roundedFill(context, tagX, tagY, tw, 11, 3.0f, 0xDD0B0E14);
            Theme.ui(context, tag, tagX + 4, tagY + 1, hidden ? Theme.TEXT_MUTED : ACTIVE_ACCENT);
        }

        if (selected) {
            JayverFx.roundedGradientBorder(context, rx, ry, rw, rh, 4.0f, 1,
                    SELECTED_BORDER_TOP, SELECTED_BORDER_BOTTOM);
            // Corner resize handle inside bottom-right.
            context.fill(px + pw - 7, py + ph - 7, px + pw + 1, py + ph + 1, ACTIVE_ACCENT);
            context.fill(px + pw - 6, py + ph - 6, px + pw, py + ph, Theme.OBSIDIAN);
        }
    }

    private void button(GuiGraphicsExtractor context, String label, int x, int y, int mouseX, int mouseY) {
        boolean hover = inside(mouseX, mouseY, x, y, BUTTON_W, BUTTON_H);
        JayverFx.tactileButton(context, x, y, BUTTON_W, BUTTON_H, 5.0f, hover ? 1.0f : 0.0f, 0.0f);
        int tw = Theme.uiSemiWidth(label);
        Theme.uiSemi(context, label, x + (BUTTON_W - tw) / 2, y + (BUTTON_H - 8) / 2,
                hover ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        boolean left = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
        boolean right = event.button() == InputConstants.MOUSE_BUTTON_RIGHT;
        if (!left && !right) {
            return true;
        }

        if (event.y() >= height - 38) {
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

        JayverClientState panelState = state();
        HudWidget selected = left ? selectedWidget(panelState) : null;
        if (selected != null) {
            int px = PANEL_X;
            int py = panelY();
            if (inside(event.x(), event.y(), px, py, PANEL_W, PANEL_H)) {
                if (inside(event.x(), event.y(), px + 156, py + 4, 58, 18)) {
                    selected.setVisible(!selected.isVisible());
                    return true;
                }
                if (inside(event.x(), event.y(), px + 218, py + 4, 18, 18)) {
                    selected.adjustScale(-1);
                    selected.clampToScreen(width, height);
                    return true;
                }
                if (inside(event.x(), event.y(), px + 240, py + 4, 18, 18)) {
                    selected.adjustScale(1);
                    selected.clampToScreen(width, height);
                    return true;
                }
                return true;
            }

            int spx = selected.pixelX(width);
            int spy = selected.pixelY(height);
            int spw = (int) Math.ceil(selected.scaledWidth());
            int sph = (int) Math.ceil(selected.scaledHeight());
            if (inside(event.x(), event.y(), spx + spw - 9, spy + sph - 9, 13, 13)) {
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
                    hit.setVisible(!hit.isVisible());
                    return true;
                }
                if (left) {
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
            // Fixed corner-resize math: sx and sy are already absolute target scales.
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

            int bestX = rawX;
            int bestDistX = SNAP_THRESHOLD_PX + 1;
            hasSnapX = false;

            int bestY = rawY;
            int bestDistY = SNAP_THRESHOLD_PX + 1;
            hasSnapY = false;

            // Screen center X/Y magnetic snap.
            int screenCX = width / 2;
            int screenCY = height / 2;
            int dCX = Math.abs((rawX + dw / 2) - screenCX);
            if (dCX < bestDistX) {
                bestDistX = dCX;
                bestX = screenCX - dw / 2;
                hasSnapX = true;
                snapGuideX = screenCX;
                snapXIsCenter = true;
            }
            int dCY = Math.abs((rawY + dh / 2) - screenCY);
            if (dCY < bestDistY) {
                bestDistY = dCY;
                bestY = screenCY - dh / 2;
                hasSnapY = true;
                snapGuideY = screenCY;
                snapYIsCenter = true;
            }

            // Neighboring widget edge/center magnetic snap.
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

                    // Horizontal candidates: L->L, L->R, R->L, R->R, C->C
                    int[] otherXs = {ox, ox + ow, ox + ow / 2};
                    for (int target : otherXs) {
                        int dL = Math.abs(rawX - target);
                        if (dL < bestDistX) {
                            bestDistX = dL;
                            bestX = target;
                            hasSnapX = true;
                            snapGuideX = target;
                            snapXIsCenter = false;
                        }
                        int dR = Math.abs((rawX + dw) - target);
                        if (dR < bestDistX) {
                            bestDistX = dR;
                            bestX = target - dw;
                            hasSnapX = true;
                            snapGuideX = target;
                            snapXIsCenter = false;
                        }
                    }
                    int dC = Math.abs((rawX + dw / 2) - (ox + ow / 2));
                    if (dC < bestDistX) {
                        bestDistX = dC;
                        bestX = ox + ow / 2 - dw / 2;
                        hasSnapX = true;
                        snapGuideX = ox + ow / 2;
                        snapXIsCenter = false;
                    }

                    // Vertical candidates: T->T, T->B, B->T, B->B, C->C
                    int[] otherYs = {oy, oy + oh, oy + oh / 2};
                    for (int target : otherYs) {
                        int dT = Math.abs(rawY - target);
                        if (dT < bestDistY) {
                            bestDistY = dT;
                            bestY = target;
                            hasSnapY = true;
                            snapGuideY = target;
                            snapYIsCenter = false;
                        }
                        int dB = Math.abs((rawY + dh) - target);
                        if (dB < bestDistY) {
                            bestDistY = dB;
                            bestY = target - dh;
                            hasSnapY = true;
                            snapGuideY = target;
                            snapYIsCenter = false;
                        }
                    }
                    int dYC = Math.abs((rawY + dh / 2) - (oy + oh / 2));
                    if (dYC < bestDistY) {
                        bestDistY = dYC;
                        bestY = oy + oh / 2 - dh / 2;
                        hasSnapY = true;
                        snapGuideY = oy + oh / 2;
                        snapYIsCenter = false;
                    }
                }
            }

            if (!hasSnapX) {
                bestX = HudWidget.snapToGrid(rawX);
            }
            if (!hasSnapY) {
                bestY = HudWidget.snapToGrid(rawY);
            }

            dragging.setPixelPosition(bestX, bestY, width, height);
            dragging.clampToScreen(width, height);
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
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

    private int doneX() {
        return width - 12 - BUTTON_W;
    }

    private int resetX() {
        return doneX() - BUTTON_W - 8;
    }

    private int buttonY() {
        return height - 30;
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
