package dev.jayver.client.core.hud;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudWidgetTest {

    private static HudWidget centeredWidget() {
        return new HudWidget("fps", "FPS", HudAnchor.CENTER, 0.0, 0.0, 80, 16);
    }

    @Test
    void snapToGridRoundsToTheNearestEightPixels() {
        assertEquals(0, HudWidget.snapToGrid(0));
        assertEquals(0, HudWidget.snapToGrid(3));
        assertEquals(8, HudWidget.snapToGrid(4));
        assertEquals(8, HudWidget.snapToGrid(11));
        assertEquals(16, HudWidget.snapToGrid(12));
        assertEquals(16, HudWidget.snapToGrid(15));
        assertEquals(960, HudWidget.snapToGrid(963));
    }

    @Test
    void anchoredInsetsMapToExpectedPixels() {
        HudWidget topLeft = new HudWidget("a", "A", HudAnchor.TOP_LEFT, 8, 12, 100, 20);
        assertEquals(8, topLeft.pixelX(1920));
        assertEquals(12, topLeft.pixelY(1080));

        // Right anchors inset from the right edge: widget's right edge at W-8.
        HudWidget topRight = new HudWidget("b", "B", HudAnchor.TOP_RIGHT, 8, 12, 74, 18);
        assertEquals(1920 - 8 - 74, topRight.pixelX(1920));
        assertEquals(12, topRight.pixelY(1080));

        // Bottom anchors inset from the bottom edge: widget's bottom edge at H-inset.
        HudWidget bottomRight = new HudWidget("c", "C", HudAnchor.BOTTOM_RIGHT, 8, 0, 120, 24);
        assertEquals(1920 - 8 - 120, bottomRight.pixelX(1920));
        assertEquals(1080 - 0 - 24, bottomRight.pixelY(1080));

        HudWidget center = centeredWidget();
        assertEquals(960, center.pixelX(1920));
        assertEquals(540, center.pixelY(1080));
    }

    @Test
    void dragAppliesPixelDeltaAndSnapsToGrid() {
        HudWidget widget = centeredWidget();

        widget.dragBy(5, 3, 1920, 1080);

        // 960 + 5 = 965 → snaps to 968; 540 + 3 = 543 → snaps to 544.
        assertEquals(968, widget.pixelX(1920));
        assertEquals(544, widget.pixelY(1080));
        assertEquals(0, widget.pixelX(1920) % HudWidget.GRID_PX);
        assertEquals(0, widget.pixelY(1080) % HudWidget.GRID_PX);
    }

    @Test
    void setPixelPositionClampsToScreenRange() {
        HudWidget widget = new HudWidget("coords", "XYZ", HudAnchor.TOP_LEFT, 0.0, 0.0, 100, 20);

        widget.setPixelPosition(1500, 600, 1000, 500);

        assertEquals(1000, widget.pixelX(1000));
        assertEquals(500, widget.pixelY(500));

        widget.clampToScreen(1000, 500);
        assertTrue(widget.pixelX(1000) + 100 <= 1000, "widget must fit horizontally");
        assertTrue(widget.pixelY(500) + 20 <= 500, "widget must fit vertically");
        assertEquals(900, widget.pixelX(1000));
        assertEquals(480, widget.pixelY(500));
    }

    @Test
    void layoutClampAllFixesEveryWidgetOnResize() {
        HudLayout layout = new HudLayout();
        HudWidget a = new HudWidget("a", "A", HudAnchor.BOTTOM_RIGHT, 0.0, 0.0, 120, 24);
        HudWidget b = new HudWidget("b", "B", HudAnchor.TOP_RIGHT, 0.0, 0.0, 60, 16);
        layout.register(a);
        layout.register(b);

        // Tiny window: both widgets are pushed back inside.
        layout.clampAll(200, 120);

        assertTrue(a.pixelX(200) + 120 <= 200);
        assertTrue(a.pixelY(120) + 24 <= 120);
        assertTrue(b.pixelX(200) + 60 <= 200);
    }

    @Test
    void scrollScalingIsClampedToHalfAndDouble() {
        HudWidget widget = centeredWidget();

        for (int i = 0; i < 100; i++) {
            widget.adjustScale(1.0);
        }
        assertEquals(HudWidget.MAX_SCALE, widget.scale(), 1e-9);

        for (int i = 0; i < 100; i++) {
            widget.adjustScale(-1.0);
        }
        assertEquals(HudWidget.MIN_SCALE, widget.scale(), 1e-9);

        widget.adjustScale(1.0);
        assertEquals(0.55, widget.scale(), 1e-9);
    }

    @Test
    void resetRestoresConstructionDefaults() {
        HudWidget widget = new HudWidget("fps", "FPS", HudAnchor.TOP_LEFT, 8, 12, 80, 16);
        widget.setPixelPosition(100, 100, 1920, 1080);
        widget.setScale(1.75);
        widget.setVisible(false);

        widget.resetToDefaults();

        assertEquals(8, widget.pixelX(1920));
        assertEquals(12, widget.pixelY(1080));
        assertEquals(1.0, widget.scale(), 1e-9);
        assertTrue(widget.isVisible());
    }

    @Test
    void stateRoundTripThroughPersistedModel() {
        HudWidget widget = centeredWidget();
        widget.setPixelPosition(250, 405, 1000, 540);
        widget.setScale(1.25);
        widget.setVisible(false);

        HudWidgetState state = widget.toState(1000, 540);
        assertEquals("fps", state.id);
        assertEquals(0.25, state.x, 1e-9);
        assertEquals(0.75, state.y, 1e-9);
        assertEquals(1.25, state.scale, 1e-9);
        assertFalse(state.visible);

        HudWidget restored = new HudWidget("fps", "FPS", HudAnchor.CENTER, 0.0, 0.0, 80, 16);
        restored.applyState(state, 1000, 540);
        assertEquals(250, restored.pixelX(1000));
        assertEquals(405, restored.pixelY(540));
        assertEquals(1.25, restored.scale(), 1e-9);
        assertFalse(restored.isVisible());
    }

    @Test
    void layoutAppliesPersistedStateAndIgnoresUnknownIds() {
        HudLayout layout = new HudLayout();
        layout.register(new HudWidget("fps", "FPS", HudAnchor.TOP_RIGHT, 8, 12, 80, 16));
        layout.register(new HudWidget("clock", "Clock", HudAnchor.TOP_LEFT, 8, 12, 70, 16));

        layout.applyState(List.of(
                new HudWidgetState("fps", 0.4, 0.6, 1.5, false),
                new HudWidgetState("does-not-exist", 0.1, 0.1, 1.0, true)), 1000, 540);

        assertEquals(400, layout.get("fps").orElseThrow().pixelX(1000));
        assertEquals(1.5, layout.get("fps").orElseThrow().scale(), 1e-9);
        assertFalse(layout.get("fps").orElseThrow().isVisible());
        // Untouched widget keeps its default anchor position.
        assertEquals(8, layout.get("clock").orElseThrow().pixelX(1000));
        assertEquals(2, layout.size());
    }

    @Test
    void duplicateWidgetIdsAreRejected() {
        HudLayout layout = new HudLayout();
        layout.register(new HudWidget("dup", "A", HudAnchor.TOP_LEFT, 0, 0, 10, 10));
        assertThrows(IllegalStateException.class,
                () -> layout.register(new HudWidget("dup", "B", HudAnchor.TOP_LEFT, 0, 0, 10, 10)));
    }
}
