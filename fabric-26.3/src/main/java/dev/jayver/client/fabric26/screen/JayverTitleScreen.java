package dev.jayver.client.fabric26.screen;

import com.mojang.realmsclient.RealmsMainScreen;
import com.mojang.blaze3d.platform.InputConstants;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.Theme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Jayver's luxury smoked-obsidian title screen on MC 26.3: the vanilla
 * rotating panorama behind a smoked scrim and radial top-center vignette,
 * quick-launch buttons in the top corners, a centered procedural JAYVER
 * diamond mark, and the four centered menu pill rows. Toggleable via the
 * Jayver Settings screen (falls back to vanilla when disabled).
 */
public final class JayverTitleScreen extends Screen {

    // Top-corner quick launches (M / H / S).
    private static final int CORNER = 28;
    private static final int CORNER_GAP = 6;

    // Centered menu pills.
    private static final int PILL_W = 220;
    private static final int PILL_H = 32;
    private static final int PILL_GAP = 8;
    private static final int HALF_W = 106;

    // Palette.
    private static final int SCRIM = 0xB806080C;
    private static final int BTN_FILL = 0xCC0D1016;
    private static final int BTN_HOVER = 0xE0181D27;
    private static final int BTN_BORDER = 0x24FFFFFF;
    private static final int PILL_SPECULAR = 0x28FFFFFF;
    private static final int KICKER = 0x8E96A4;
    private static final int FOOTER = 0x889AA2B0;
    private static final int MARK = 0xFF34D399;
    private static final int MARK_HOLE = 0xE0060709;

    private final List<Hit> hits = new ArrayList<>();

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    public JayverTitleScreen() {
        super(Component.literal("Jayver"));
    }

    // ------------------------------------------------------------------
    // Background: panorama + smoked scrim + radial top-center vignette
    // ------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        // Vanilla's rotating panorama (exposed on Screen in 26.3).
        extractPanorama(g, delta);
        // Smoked-obsidian scrim.
        g.fill(0, 0, width, height, SCRIM);
        // Radial vignette that stays clearest at the top center.
        int cx = width / 2;
        g.fillGradient(0, 0, width, height / 3, 0x4D060709, 0x00060709);
        g.fillGradient(0, 0, width / 6, height, 0x38060709, 0x00060709);
        g.fillGradient(width - width / 6, 0, width, height, 0x38060709, 0x00060709);
        g.fillGradient(0, height - height / 5, width, height, 0x00060709, 0x40060709);
    }

    // ------------------------------------------------------------------
    // Content
    // ------------------------------------------------------------------

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        hits.clear();
        super.extractRenderState(g, mouseX, mouseY, delta);

        drawCornerButtons(g, mouseX, mouseY);
        drawIdentityRow(g, mouseX, mouseY);
        drawBrand(g, mouseX, mouseY);
        drawMenuPills(g, mouseX, mouseY);
        drawFooter(g, mouseX, mouseY);
    }

    /** Top-left: M / H / S quick launches. */
    private void drawCornerButtons(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        String[] letters = {"M", "H", "S"};
        Runnable[] actions = {
                () -> minecraft.gui.setScreen(new JayverOverlayScreen()),
                () -> minecraft.gui.setScreen(new JayverHudEditorScreen(this)),
                () -> minecraft.gui.setScreen(new JayverSettingsScreen(this))
        };
        for (int i = 0; i < letters.length; i++) {
            int x = 16 + i * (CORNER + CORNER_GAP);
            squareButton(g, letters[i], x, 16, mouseX, mouseY);
            hits.add(new Hit(x, 16, CORNER, CORNER, actions[i]));
        }
    }

    /** Top-right: identity pill + Options + Language, right edge at width-16. */
    private void drawIdentityRow(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        String user = minecraft.getUser().getName();
        int textW = Theme.textRenderer().width(user);
        int pillW = 6 + 16 + 6 + textW + 10;

        int languageX = width - 16 - CORNER;
        int optionsX = languageX - CORNER_GAP - CORNER;
        int pillX = optionsX - CORNER_GAP - pillW;

        // Identity pill (h28): 16x16 monogram + username.
        boolean pillHover = inside(mouseX, mouseY, pillX, 16, pillW, CORNER);
        int bg = pillHover ? BTN_HOVER : BTN_FILL;
        g.fill(pillX, 16, pillX + pillW, 16 + CORNER, bg);
        border(g, pillX, 16, pillW, CORNER, BTN_BORDER);
        int monoX = pillX + 6;
        int monoY = 16 + (CORNER - 16) / 2;
        g.fill(monoX, monoY, monoX + 16, monoY + 16, 0x66090A0C);
        diamond(g, monoX + 8, monoY + 5, 10, MARK, MARK_HOLE);
        Theme.text(g, user, monoX + 16 + 6, 16 + (CORNER - 8) / 2,
                pillHover ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);

        squareButton(g, "O", optionsX, 16, mouseX, mouseY);
        hits.add(new Hit(optionsX, 16, CORNER, CORNER,
                () -> minecraft.gui.setScreen(new OptionsScreen(this, minecraft.options))));
        squareButton(g, "L", languageX, 16, mouseX, mouseY);
        hits.add(new Hit(languageX, 16, CORNER, CORNER,
                () -> minecraft.gui.setScreen(new LanguageSelectScreen(this, minecraft.options,
                        minecraft.getLanguageManager()))));
    }

    /** Centered procedural diamond mark, JAYVER wordmark and kicker. */
    private void drawBrand(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int cx = width / 2;
        int markY = (int) (height * 0.24);

        diamond(g, cx, markY, 26, MARK, MARK_HOLE);

        // Bold JAYVER wordmark.
        String word = "JAYVER";
        Font fonts = Theme.textRenderer();
        float scale = 3.0f;
        int wordY = markY + 26;
        var matrices = g.pose();
        matrices.pushMatrix();
        matrices.translate(cx - fonts.width(word) * scale / 2.0f, wordY);
        matrices.scale(scale, scale);
        g.text(fonts, word, 0, 0, Theme.TEXT_PRIMARY, true);
        matrices.popMatrix();

        // Kicker.
        String kicker = "JAYVER CLIENT \u00b7 26.3";
        int kickerW = fonts.width(kicker);
        g.text(fonts, kicker, cx - kickerW / 2, wordY + 34, KICKER, false);
    }

    /** Four centered pill rows: Singleplayer / Multiplayer / Menu+HUD / Options+Realms. */
    private void drawMenuPills(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int cx = width / 2;
        int x = cx - PILL_W / 2;
        int y = height / 2 - 30;

        pillButton(g, "Singleplayer", x, y, PILL_W, mouseX, mouseY);
        hits.add(new Hit(x, y, PILL_W, PILL_H,
                () -> minecraft.gui.setScreen(new SelectWorldScreen(this))));

        y += PILL_H + PILL_GAP;
        pillButton(g, "Multiplayer", x, y, PILL_W, mouseX, mouseY);
        hits.add(new Hit(x, y, PILL_W, PILL_H,
                () -> minecraft.gui.setScreen(new JoinMultiplayerScreen(this))));

        y += PILL_H + PILL_GAP;
        pillButton(g, "Jayver Menu", x, y, HALF_W, mouseX, mouseY);
        hits.add(new Hit(x, y, HALF_W, PILL_H,
                () -> minecraft.gui.setScreen(new JayverOverlayScreen())));
        pillButton(g, "HUD Editor", x + HALF_W + 8, y, HALF_W, mouseX, mouseY);
        hits.add(new Hit(x + HALF_W + 8, y, HALF_W, PILL_H,
                () -> minecraft.gui.setScreen(new JayverHudEditorScreen(this))));

        y += PILL_H + PILL_GAP;
        pillButton(g, "Options", x, y, HALF_W, mouseX, mouseY);
        hits.add(new Hit(x, y, HALF_W, PILL_H,
                () -> minecraft.gui.setScreen(new OptionsScreen(this, minecraft.options))));
        pillButton(g, "Realms", x + HALF_W + 8, y, HALF_W, mouseX, mouseY);
        hits.add(new Hit(x + HALF_W + 8, y, HALF_W, PILL_H,
                () -> minecraft.gui.setScreen(new RealmsMainScreen(this))));
    }

    /** Bottom quit pill + version footer. */
    private void drawFooter(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int quitX = (width - 140) / 2;
        int quitY = height - 48;
        pillButton(g, "Quit", quitX, quitY, 140, mouseX, mouseY);
        hits.add(new Hit(quitX, quitY, 140, 28, () -> minecraft.stop()));

        String footer = "Jayver Client " + JayverClientState.CLIENT_VERSION + " \u00b7 Fabric 26.3";
        int footerW = Theme.textRenderer().width(footer);
        g.text(Theme.textRenderer(), footer, (width - footerW) / 2, height - 16, FOOTER, false);
    }

    // ------------------------------------------------------------------
    // Input
    // ------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        // SDL3: menu entries answer to LMB only (never raw button == 0).
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (hit.contains(event.x(), event.y())) {
                hit.action().run();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false; // root screen
    }

    // ------------------------------------------------------------------
    // Drawing helpers
    // ------------------------------------------------------------------

    private void pillButton(GuiGraphicsExtractor g, String label, int x, int y, int w, int mouseX, int mouseY) {
        boolean hover = inside(mouseX, mouseY, x, y, w, PILL_H);
        g.fill(x, y, x + w, y + PILL_H, hover ? BTN_HOVER : BTN_FILL);
        g.fill(x, y, x + w, y + 1, PILL_SPECULAR);
        border(g, x, y, w, PILL_H, BTN_BORDER);
        int tw = Theme.textRenderer().width(label);
        Theme.text(g, label, x + (w - tw) / 2, y + (PILL_H - 8) / 2,
                hover ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);
    }

    private void squareButton(GuiGraphicsExtractor g, String letter, int x, int y, int mouseX, int mouseY) {
        boolean hover = inside(mouseX, mouseY, x, y, CORNER, CORNER);
        g.fill(x, y, x + CORNER, y + CORNER, hover ? BTN_HOVER : BTN_FILL);
        border(g, x, y, CORNER, CORNER, BTN_BORDER);
        int tw = Theme.textRenderer().width(letter);
        Theme.text(g, letter, x + (CORNER - tw) / 2, y + (CORNER - 8) / 2,
                hover ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);
    }

    private static void border(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    /** Procedural diamond ring built from horizontal row fills. */
    private static void diamond(GuiGraphicsExtractor g, int cx, int cy, int size, int color, int hole) {
        int half = size / 2;
        for (int i = 0; i < size; i++) {
            int halfW = half - Math.abs(i - half);
            if (halfW > 0) {
                g.fill(cx - halfW, cy + i, cx + halfW, cy + i + 1, color);
            }
        }
        int inner = Math.max(4, size / 3);
        int ihalf = inner / 2;
        int innerTop = cy + (size - inner) / 2;
        for (int i = 0; i < inner; i++) {
            int halfW = ihalf - Math.abs(i - ihalf);
            if (halfW > 0) {
                g.fill(cx - halfW, innerTop + i, cx + halfW, innerTop + i + 1, hole);
            }
        }
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
