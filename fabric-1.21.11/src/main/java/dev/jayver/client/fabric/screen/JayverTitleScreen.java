package dev.jayver.client.fabric.screen;

import dev.jayver.client.fabric.JayverClientState;
import dev.jayver.client.fabric.Theme;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;

/**
 * Jayver's custom title screen: left-aligned wordmark on the obsidian canvas,
 * smoked-glass menu buttons and a bottom-left version readout. Toggleable via
 * the Jayver Settings screen (falls back to vanilla when disabled).
 */
public final class JayverTitleScreen extends Screen {

    private static final String[] LABELS = {
            "Singleplayer", "Multiplayer", "Jayver Settings", "Options", "Quit"
    };
    private static final int BUTTON_W = 210;
    private static final int BUTTON_H = 24;
    private static final int BUTTON_GAP = 6;

    public JayverTitleScreen() {
        super(Text.literal("Jayver"));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        int w = this.width;
        int h = this.height;
        Theme.canvas(context, w, h, 255);

        // Left-aligned wordmark.
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(40.0f, h * 0.26f);
        matrices.scale(3.0f, 3.0f);
        Theme.text(context, "JAYVER", 0, 0, Theme.TEXT_PRIMARY);
        matrices.popMatrix();
        Theme.text(context, "C L I E N T", 42, (int) (h * 0.26f) + 36, Theme.TEXT_MUTED);

        // Glass buttons.
        int bx = (w - BUTTON_W) / 2;
        int by = h / 2 - 8;
        for (int i = 0; i < LABELS.length; i++) {
            int y = by + i * (BUTTON_H + BUTTON_GAP);
            boolean hover = inside(mouseX, mouseY, bx, y, BUTTON_W, BUTTON_H);
            Theme.pill(context, bx, y, BUTTON_W, BUTTON_H, hover);
            int textWidth = Theme.textRenderer().getWidth(LABELS[i]);
            Theme.text(context, LABELS[i], bx + (BUTTON_W - textWidth) / 2, y + (BUTTON_H - 8) / 2,
                    hover ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);
        }

        // Bottom-left version readout.
        Theme.text(context, "Jayver Client " + JayverClientState.CLIENT_VERSION
                + "  \u00b7  Minecraft " + JayverClientState.MC_VERSION, 6, h - 14, Theme.TEXT_MUTED);

        // Hairline top accent.
        context.fill(0, 0, w, 1, Theme.GLASS_BORDER);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubleClick) {
        int bx = (width - BUTTON_W) / 2;
        int by = height / 2 - 8;
        for (int i = 0; i < LABELS.length; i++) {
            int y = by + i * (BUTTON_H + BUTTON_GAP);
            if (inside(click.x(), click.y(), bx, y, BUTTON_W, BUTTON_H)) {
                activate(i);
                return true;
            }
        }
        return super.mouseClicked(click, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE && shouldCloseOnEsc()) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    private void activate(int index) {
        switch (index) {
            case 0 -> client.setScreen(new SelectWorldScreen(this));
            case 1 -> client.setScreen(new MultiplayerScreen(this));
            case 2 -> client.setScreen(new JayverSettingsScreen(this));
            case 3 -> client.setScreen(new OptionsScreen(this, client.options));
            case 4 -> client.scheduleStop();
            default -> {
            }
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false; // root screen
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
