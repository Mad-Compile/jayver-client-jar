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
    void normalizedAnchorsMapToExpectedPixels() {
        HudWidget widget = centeredWidget();

        assertEquals(960, widget.pixelX(1920));
        assertEquals(540, widget.pixelY(1080));
        assertEquals(0.5, widget.normalizedX(), 1e-9);
        assertEquals(0.5, widget.normalizedY(), 1e-9);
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
    void clampKeepsWidgetFullyOnScreenAfterResize() {
        HudWidget widget = new HudWidget("coords", "XYZ", HudAnchor.TOP_LEFT, 0.0, 0.0, 100, 20);
        widget.setNormalizedPosition(0.95, 0.99); // 950, 495 on a 1000×500 screen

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
    void normalizedPositionsAreClampedToUnitRange() {
        HudWidget widget = centeredWidget();

        widget.setNormalizedPosition(1.5, -0.2);

        assertEquals(1.0, widget.normalizedX(), 1e-9);
        assertEquals(0.0, widget.normalizedY(), 1e-9);
    }

    @Test
    void resetRestoresConstructionDefaults() {
        HudWidget widget = centeredWidget();
        widget.setNormalizedPosition(0.1, 0.2);
        widget.setScale(1.75);
        widget.setVisible(false);

        widget.resetToDefaults();

        assertEquals(0.5, widget.normalizedX(), 1e-9);
        assertEquals(0.5, widget.normalizedY(), 1e-9);
        assertEquals(1.0, widget.scale(), 1e-9);
        assertTrue(widget.isVisible());
    }

    @Test
    void stateRoundTripThroughPersistedModel() {
        HudWidget widget = centeredWidget();
        widget.setNormalizedPosition(0.25, 0.75);
        widget.setScale(1.25);
        widget.setVisible(false);

        HudWidgetState state = widget.toState();
        assertEquals("fps", state.id);
        assertEquals(0.25, state.x, 1e-9);
        assertEquals(0.75, state.y, 1e-9);
        assertEquals(1.25, state.scale, 1e-9);
        assertFalse(state.visible);

        HudWidget restored = new HudWidget("fps", "FPS", HudAnchor.CENTER, 0.0, 0.0, 80, 16);
        restored.applyState(state);
        assertEquals(0.25, restored.normalizedX(), 1e-9);
        assertEquals(1.25, restored.scale(), 1e-9);
        assertFalse(restored.isVisible());
    }

    @Test
    void layoutAppliesPersistedStateAndIgnoresUnknownIds() {
        HudLayout layout = new HudLayout();
        layout.register(new HudWidget("fps", "FPS", HudAnchor.TOP_RIGHT, -0.02, 0.02, 80, 16));
        layout.register(new HudWidget("clock", "Clock", HudAnchor.TOP_LEFT, 0.02, 0.02, 70, 16));

        layout.applyState(List.of(
                new HudWidgetState("fps", 0.4, 0.6, 1.5, false),
                new HudWidgetState("does-not-exist", 0.1, 0.1, 1.0, true)));

        assertEquals(0.4, layout.get("fps").orElseThrow().normalizedX(), 1e-9);
        assertEquals(1.5, layout.get("fps").orElseThrow().scale(), 1e-9);
        // Untouched widget keeps its default anchor position.
        assertTrue(layout.get("clock").orElseThrow().normalizedX() < 0.1);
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
