package dev.jayver.client.fabric.screen;

import dev.jayver.client.fabric.JayverClientState;
import dev.jayver.client.fabric.Theme;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * Jayver's luxury smoked-obsidian title screen: the vanilla rotating
 * panorama behind a smoked scrim and radial top-center vignette,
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
        super(Text.literal("Jayver"));
    }

    // ------------------------------------------------------------------
    // Background: panorama + smoked scrim + radial top-center vignette
    // ------------------------------------------------------------------

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // Vanilla's rotating panorama (exposed as renderPanoramaBackground).
        renderPanoramaBackground(context, delta);
        // Smoked-obsidian scrim.
        context.fill(0, 0, width, height, SCRIM);
        // Radial vignette that stays clearest at the top center.
        context.fillGradient(0, 0, width, height / 3, 0x4D060709, 0x00060709);
        context.fillGradient(0, 0, width / 6, height, 0x38060709, 0x00060709);
        context.fillGradient(width - width / 6, 0, width, height, 0x38060709, 0x00060709);
        context.fillGradient(0, height - height / 5, width, height, 0x00060709, 0x40060709);
    }

    // ------------------------------------------------------------------
    // Content
    // ------------------------------------------------------------------

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        hits.clear();
        super.render(context, mouseX, mouseY, delta);

        drawCornerButtons(context, mouseX, mouseY);
        drawIdentityRow(context, mouseX, mouseY);
        drawBrand(context, mouseX, mouseY);
        drawMenuPills(context, mouseX, mouseY);
        drawFooter(context, mouseX, mouseY);
    }

    /** Top-left: M / H / S quick launches. */
    private void drawCornerButtons(DrawContext context, int mouseX, int mouseY) {
        String[] letters = {"M", "H", "S"};
        Runnable[] actions = {
                () -> client.setScreen(new JayverOverlayScreen()),
                () -> client.setScreen(new JayverHudEditorScreen(this)),
                () -> client.setScreen(new JayverSettingsScreen(this))
        };
        for (int i = 0; i < letters.length; i++) {
            int x = 16 + i * (CORNER + CORNER_GAP);
            squareButton(context, letters[i], x, 16, mouseX, mouseY);
            hits.add(new Hit(x, 16, CORNER, CORNER, actions[i]));
        }
    }

    /** Top-right: identity pill + Options + Language, right edge at width-16. */
    private void drawIdentityRow(DrawContext context, int mouseX, int mouseY) {
        String user = client.getSession().getUsername();
        int textW = Theme.textRenderer().getWidth(user);
        int pillW = 6 + 16 + 6 + textW + 10;

        int languageX = width - 16 - CORNER;
        int optionsX = languageX - CORNER_GAP - CORNER;
        int pillX = optionsX - CORNER_GAP - pillW;

        // Identity pill (h28): 16x16 monogram + username.
        boolean pillHover = inside(mouseX, mouseY, pillX, 16, pillW, CORNER);
        int bg = pillHover ? BTN_HOVER : BTN_FILL;
        context.fill(pillX, 16, pillX + pillW, 16 + CORNER, bg);
        border(context, pillX, 16, pillW, CORNER, BTN_BORDER);
        int monoX = pillX + 6;
        int monoY = 16 + (CORNER - 16) / 2;
        context.fill(monoX, monoY, monoX + 16, monoY + 16, 0x66090A0C);
        diamond(context, monoX + 8, monoY + 5, 10, MARK, MARK_HOLE);
        Theme.text(context, user, monoX + 16 + 6, 16 + (CORNER - 8) / 2,
                pillHover ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);

        squareButton(context, "O", optionsX, 16, mouseX, mouseY);
        hits.add(new Hit(optionsX, 16, CORNER, CORNER,
                () -> client.setScreen(new OptionsScreen(this, client.options))));
        squareButton(context, "L", languageX, 16, mouseX, mouseY);
        hits.add(new Hit(languageX, 16, CORNER, CORNER,
                () -> client.setScreen(new LanguageOptionsScreen(this, client.options,
                        client.getLanguageManager()))));
    }

    /** Centered procedural diamond mark, JAYVER wordmark and kicker. */
    private void drawBrand(DrawContext context, int mouseX, int mouseY) {
        int cx = width / 2;
        int markY = (int) (height * 0.24);

        diamond(context, cx, markY, 26, MARK, MARK_HOLE);

        // Bold JAYVER wordmark.
        String word = "JAYVER";
        float scale = 3.0f;
        int wordY = markY + 26;
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(cx - Theme.textRenderer().getWidth(word) * scale / 2.0f, wordY);
        matrices.scale(scale, scale);
        Theme.text(context, "JAYVER", 0, 0, Theme.TEXT_PRIMARY);
        matrices.popMatrix();

        // Kicker.
        String kicker = "JAYVER CLIENT \u00b7 1.21.11";
        int kickerW = Theme.textRenderer().getWidth(kicker);
        Theme.text(context, kicker, cx - kickerW / 2, wordY + 34, KICKER);
    }

    /** Four centered pill rows: Singleplayer / Multiplayer / Menu+HUD / Options+Realms. */
    private void drawMenuPills(DrawContext context, int mouseX, int mouseY) {
        int cx = width / 2;
        int x = cx - PILL_W / 2;
        int y = height / 2 - 30;

        pillButton(context, "Singleplayer", x, y, PILL_W, mouseX, mouseY);
        hits.add(new Hit(x, y, PILL_W, PILL_H,
                () -> client.setScreen(new SelectWorldScreen(this))));

        y += PILL_H + PILL_GAP;
        pillButton(context, "Multiplayer", x, y, PILL_W, mouseX, mouseY);
        hits.add(new Hit(x, y, PILL_W, PILL_H,
                () -> client.setScreen(new MultiplayerScreen(this))));

        y += PILL_H + PILL_GAP;
        pillButton(context, "Jayver Menu", x, y, HALF_W, mouseX, mouseY);
        hits.add(new Hit(x, y, HALF_W, PILL_H,
                () -> client.setScreen(new JayverOverlayScreen())));
        pillButton(context, "HUD Editor", x + HALF_W + 8, y, HALF_W, mouseX, mouseY);
        hits.add(new Hit(x + HALF_W + 8, y, HALF_W, PILL_H,
                () -> client.setScreen(new JayverHudEditorScreen(this))));

        y += PILL_H + PILL_GAP;
        pillButton(context, "Options", x, y, HALF_W, mouseX, mouseY);
        hits.add(new Hit(x, y, HALF_W, PILL_H,
                () -> client.setScreen(new OptionsScreen(this, client.options))));
        pillButton(context, "Realms", x + HALF_W + 8, y, HALF_W, mouseX, mouseY);
        hits.add(new Hit(x + HALF_W + 8, y, HALF_W, PILL_H,
                () -> client.setScreen(new RealmsMainScreen(this))));
    }

    /** Bottom quit pill + version footer. */
    private void drawFooter(DrawContext context, int mouseX, int mouseY) {
        int quitX = (width - 140) / 2;
        int quitY = height - 48;
        pillButton(context, "Quit", quitX, quitY, 140, mouseX, mouseY);
        hits.add(new Hit(quitX, quitY, 140, 28, client::scheduleStop));

        String footer = "Jayver Client " + JayverClientState.CLIENT_VERSION + " \u00b7 Fabric 1.21.11";
        int footerW = Theme.textRenderer().getWidth(footer);
        Theme.text(context, footer, (width - footerW) / 2, height - 16, FOOTER);
    }

    // ------------------------------------------------------------------
    // Input
    // ------------------------------------------------------------------

    @Override
    public boolean mouseClicked(Click click, boolean doubleClick) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (hit.contains(click.x(), click.y())) {
                hit.action().run();
                return true;
            }
        }
        return super.mouseClicked(click, doubleClick);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false; // root screen
    }

    // ------------------------------------------------------------------
    // Drawing helpers
    // ------------------------------------------------------------------

    private void pillButton(DrawContext context, String label, int x, int y, int w, int mouseX, int mouseY) {
        boolean hover = inside(mouseX, mouseY, x, y, w, PILL_H);
        context.fill(x, y, x + w, y + PILL_H, hover ? BTN_HOVER : BTN_FILL);
        context.fill(x, y, x + w, y + 1, PILL_SPECULAR);
        border(context, x, y, w, PILL_H, BTN_BORDER);
        int tw = Theme.textRenderer().getWidth(label);
        Theme.text(context, label, x + (w - tw) / 2, y + (PILL_H - 8) / 2,
                hover ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);
    }

    private void squareButton(DrawContext context, String letter, int x, int y, int mouseX, int mouseY) {
        boolean hover = inside(mouseX, mouseY, x, y, CORNER, CORNER);
        context.fill(x, y, x + CORNER, y + CORNER, hover ? BTN_HOVER : BTN_FILL);
        border(context, x, y, CORNER, CORNER, BTN_BORDER);
        int tw = Theme.textRenderer().getWidth(letter);
        Theme.text(context, letter, x + (CORNER - tw) / 2, y + (CORNER - 8) / 2,
                hover ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);
    }

    private static void border(DrawContext context, int x, int y, int w, int h, int color) {
        context.fill(x, y, x + w, y + 1, color);
        context.fill(x, y + h - 1, x + w, y + h, color);
        context.fill(x, y, x + 1, y + h, color);
        context.fill(x + w - 1, y, x + w, y + h, color);
    }

    /** Procedural diamond ring built from horizontal row fills. */
    private static void diamond(DrawContext context, int cx, int cy, int size, int color, int hole) {
        int half = size / 2;
        for (int i = 0; i < size; i++) {
            int halfW = half - Math.abs(i - half);
            if (halfW > 0) {
                context.fill(cx - halfW, cy + i, cx + halfW, cy + i + 1, color);
            }
        }
        int inner = Math.max(4, size / 3);
        int ihalf = inner / 2;
        int innerTop = cy + (size - inner) / 2;
        for (int i = 0; i < inner; i++) {
            int halfW = ihalf - Math.abs(i - ihalf);
            if (halfW > 0) {
                context.fill(cx - halfW, innerTop + i, cx + halfW, innerTop + i + 1, hole);
            }
        }
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
