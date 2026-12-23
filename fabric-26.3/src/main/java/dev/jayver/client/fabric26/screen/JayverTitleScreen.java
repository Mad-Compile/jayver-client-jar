package dev.jayver.client.fabric26.screen;

import dev.jayver.client.core.ui.Ease;
import dev.jayver.client.core.ui.HoverEase;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import com.mojang.realmsclient.RealmsMainScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Jayver's quiet-luxury title screen: a full-bleed, cover-scaled
 * {@code title_bg.png} with a soft vignette (no panorama, no bitmap fonts),
 * the crisp logo/wordmark brand header, responsive smoked-glass pill menus
 * laid out top-down so they never collide even at ~270px virtual heights
 * (GUI scale 4 on short displays), Material 3 eased hover transitions,
 * compact corner quick-launch icons, the account pill, and a clean footer.
 */
public final class JayverTitleScreen extends Screen {

    // ------------------------------------------------------------------
    // Brand art (bundled at assets/jayver/textures/gui/…)
    // ------------------------------------------------------------------

    private static final Identifier TITLE_BG =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/title_bg.png");
    private static final Identifier LOGO =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/logo_mark.png");
    private static final Identifier WORDMARK =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/wordmark.png");

    // Source dimensions of the brand art (for correct aspect maths).
    private static final int BG_W = 1920;
    private static final int BG_H = 1080;
    private static final int MARK_SRC = 256;
    private static final int WORD_SRC_W = 398;
    private static final int WORD_SRC_H = 60;

    // ------------------------------------------------------------------
    // Palette (theme tokens)
    // ------------------------------------------------------------------

    private static final int KICKER = 0xFF8E96A4;
    private static final int FOOTER = 0xFF889AA2;

    private final List<Hit> hits = new ArrayList<>();
    private final HoverEase hover = new HoverEase(Ease.STANDARD);

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    /** Responsive metrics resolved once per frame from the current size. */
    private record Layout(
            int edge, int corner,
            int pillH, int pillGap, int pillW, int halfW,
            int brandTop, int markSize,
            int wordY, int wordW, int wordH,
            int kickerY, int pillsTop, int quitY, int footerY, boolean showQuit) {
    }

    public JayverTitleScreen() {
        super(Component.literal("Jayver"));
    }

    private Layout layout() {
        boolean compact = height < 330; // GUI scale 4 / short displays
        int edge = compact ? 10 : 16;
        int corner = compact ? 24 : 28;
        int pillH = compact ? 24 : 30;
        int pillGap = compact ? 4 : 8;
        int pillW = Math.min(220, Math.max(180, width - 96));
        int halfW = (pillW - 8) / 2;

        int markSize = compact ? 24 : 36;
        int wordW = Math.min(compact ? 150 : 220, Math.max(120, (int) (width * 0.42)));
        int wordH = Math.max(14, Math.round(wordW * (float) WORD_SRC_H / WORD_SRC_W));

        int brandTop = edge + corner + (compact ? 8 : 22);
        int wordY = brandTop + markSize + (compact ? 8 : 12);
        int kickerY = wordY + wordH + (compact ? 4 : 8);
        int stackH = 4 * pillH + 3 * pillGap;
        int footerY = height - 14;
        // Keep the pill stack clear of the footer even in absurd windows;
        // at the spec'd ~270px+ heights this clamp never engages.
        int pillsTop = Math.min(kickerY + (compact ? 14 : 24),
                Math.max(edge + corner + 4, footerY - 4 - stackH));
        int pillsBottom = pillsTop + stackH;
        int quitY = Math.min(pillsBottom + (compact ? 6 : 12), footerY - pillH - 6);
        boolean showQuit = quitY >= pillsBottom + 2;

        return new Layout(edge, corner, pillH, pillGap, pillW, halfW,
                brandTop, markSize, wordY, wordW, wordH,
                kickerY, pillsTop, quitY, footerY, showQuit);
    }

    // ------------------------------------------------------------------
    // Background: cover-scaled title art + soft vignette
    // ------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        drawCover(context);
        // Soft vignette: darker top and edges, gentle lift at the bottom.
        context.fillGradient(0, 0, width, height / 3, 0x66060709, 0x00060709);
        context.fillGradient(0, 0, Math.max(1, width / 6), height, 0x4D060709, 0x00060709);
        context.fillGradient(width - Math.max(1, width / 6), 0, width, height, 0x4D060709, 0x00060709);
        context.fillGradient(0, height - Math.max(1, height / 5), width, height, 0x00060709, 0x59060709);
    }

    /** Aspect-fill (cover) the 16:9 background, centre-cropped. */
    private void drawCover(GuiGraphicsExtractor context) {
        float screenAspect = (float) width / Math.max(1, height);
        float texAspect = (float) BG_W / BG_H;
        int white = 0xFFFFFFFF;
        if (screenAspect > texAspect) {
            // Screen is wider than the art: crop top/bottom.
            int regionH = Math.max(1, (int) (BG_W / screenAspect));
            int v = (BG_H - regionH) / 2;
            context.blit(RenderPipelines.GUI_TEXTURED, TITLE_BG,
                    0, 0, 0F, v, width, height,
                    BG_W, regionH, BG_W, BG_H, white);
        } else {
            // Screen is taller/narrower: crop left/right.
            int regionW = Math.max(1, (int) (BG_H * screenAspect));
            int u = (BG_W - regionW) / 2;
            context.blit(RenderPipelines.GUI_TEXTURED, TITLE_BG,
                    0, 0, u, 0F, width, height,
                    regionW, BG_H, BG_W, BG_H, white);
        }
    }

    // ------------------------------------------------------------------
    // Content
    // ------------------------------------------------------------------

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        hits.clear();
        super.extractRenderState(context, mouseX, mouseY, delta);

        Layout l = layout();
        long now = System.currentTimeMillis();
        drawCornerButtons(context, l, mouseX, mouseY, now);
        drawIdentityRow(context, l, mouseX, mouseY, now);
        drawBrand(context, l, mouseX, mouseY, now);
        drawMenuPills(context, l, mouseX, mouseY, now);
        drawFooter(context, l, mouseX, mouseY, now);
    }

    /** Top-left: compact M / H / S quick launches. */
    private void drawCornerButtons(GuiGraphicsExtractor context, Layout l,
                                   int mouseX, int mouseY, long now) {
        String[] letters = {"M", "H", "S"};
        Runnable[] actions = {
                () -> minecraft.gui.setScreen(new JayverOverlayScreen()),
                () -> minecraft.gui.setScreen(new JayverHudEditorScreen(this)),
                () -> minecraft.gui.setScreen(new JayverSettingsScreen(this))
        };
        for (int i = 0; i < letters.length; i++) {
            int x = l.edge + i * (l.corner + 6);
            squareButton(context, letters[i], x, l.edge, l.corner, mouseX, mouseY, now);
            hits.add(new Hit(x, l.edge, l.corner, l.corner, actions[i]));
        }
    }

    /** Top-right: account pill (logo chip + name) + Options + Language. */
    private void drawIdentityRow(GuiGraphicsExtractor context, Layout l,
                                 int mouseX, int mouseY, long now) {
        String user = minecraft.getUser().getName();
        int textW = Theme.uiWidth(user);
        int pillW = 6 + 16 + 6 + textW + 10;

        int languageX = width - l.edge - l.corner;
        int optionsX = languageX - 6 - l.corner;
        int pillX = optionsX - 6 - pillW;
        int y = l.edge;

        boolean pillHover = inside(mouseX, mouseY, pillX, y, pillW, l.corner);
        float t = hover.progress("account", pillHover, now);
        int bg = Ease.lerpColor(Theme.GLASS_PANEL, Theme.GLASS_PANEL_HOVER, t);
        context.fill(pillX, y, pillX + pillW, y + l.corner, bg);
        context.fill(pillX, y, pillX + pillW, y + 1, Theme.GLASS_SPECULAR);
        border(context, pillX, y, pillW, l.corner);

        int chip = Math.min(16, l.corner - 6);
        int chipX = pillX + 6;
        int chipY = y + (l.corner - chip) / 2;
        context.blit(RenderPipelines.GUI_TEXTURED, LOGO,
                chipX, chipY, 0F, 0F, chip, chip, MARK_SRC, MARK_SRC, MARK_SRC, MARK_SRC,
                0xFFFFFFFF);
        int textColor = Ease.lerpColor(Theme.TEXT_MUTED, Theme.TEXT_PRIMARY, t);
        Theme.ui(context, user, chipX + chip + 6, y + (l.corner - 8) / 2, textColor);

        squareButton(context, "O", optionsX, y, l.corner, mouseX, mouseY, now);
        hits.add(new Hit(optionsX, y, l.corner, l.corner,
                () -> minecraft.gui.setScreen(new OptionsScreen(this, minecraft.options))));
        squareButton(context, "L", languageX, y, l.corner, mouseX, mouseY, now);
        hits.add(new Hit(languageX, y, l.corner, l.corner,
                () -> minecraft.gui.setScreen(new LanguageSelectScreen(this, minecraft.options,
                        minecraft.getLanguageManager()))));
    }

    /** Crisp brand header: logo mark, razor wordmark, geometric-sans kicker. */
    private void drawBrand(GuiGraphicsExtractor context, Layout l,
                           int mouseX, int mouseY, long now) {
        int cx = width / 2;

        context.blit(RenderPipelines.GUI_TEXTURED, LOGO,
                cx - l.markSize / 2, l.brandTop, 0F, 0F, l.markSize, l.markSize,
                MARK_SRC, MARK_SRC, MARK_SRC, MARK_SRC, 0xFFFFFFFF);

        context.blit(RenderPipelines.GUI_TEXTURED, WORDMARK,
                cx - l.wordW / 2, l.wordY, 0F, 0F, l.wordW, l.wordH,
                WORD_SRC_W, WORD_SRC_H, WORD_SRC_W, WORD_SRC_H, 0xFFFFFFFF);

        String kicker = "JAYVER CLIENT \u00b7 26.3";
        Theme.ui(context, kicker, cx - Theme.uiWidth(kicker) / 2, l.kickerY, KICKER);
    }

    /** Four centered pill rows: Singleplayer / Multiplayer / Menu+HUD / Options+Realms. */
    private void drawMenuPills(GuiGraphicsExtractor context, Layout l,
                               int mouseX, int mouseY, long now) {
        int x = width / 2 - l.pillW / 2;
        int y = l.pillsTop;
        int gap = l.pillGap;

        pillButton(context, "Singleplayer", x, y, l.pillW, l, mouseX, mouseY, now);
        hits.add(new Hit(x, y, l.pillW, l.pillH,
                () -> minecraft.gui.setScreen(new SelectWorldScreen(this))));

        y += l.pillH + gap;
        pillButton(context, "Multiplayer", x, y, l.pillW, l, mouseX, mouseY, now);
        hits.add(new Hit(x, y, l.pillW, l.pillH,
                () -> minecraft.gui.setScreen(new JoinMultiplayerScreen(this))));

        y += l.pillH + gap;
        pillButton(context, "Jayver Menu", x, y, l.halfW, l, mouseX, mouseY, now);
        hits.add(new Hit(x, y, l.halfW, l.pillH,
                () -> minecraft.gui.setScreen(new JayverOverlayScreen())));
        pillButton(context, "HUD Editor", x + l.halfW + 8, y, l.halfW, l, mouseX, mouseY, now);
        hits.add(new Hit(x + l.halfW + 8, y, l.halfW, l.pillH,
                () -> minecraft.gui.setScreen(new JayverHudEditorScreen(this))));

        y += l.pillH + gap;
        pillButton(context, "Options", x, y, l.halfW, l, mouseX, mouseY, now);
        hits.add(new Hit(x, y, l.halfW, l.pillH,
                () -> minecraft.gui.setScreen(new OptionsScreen(this, minecraft.options))));
        pillButton(context, "Realms", x + l.halfW + 8, y, l.halfW, l, mouseX, mouseY, now);
        hits.add(new Hit(x + l.halfW + 8, y, l.halfW, l.pillH,
                () -> minecraft.gui.setScreen(new RealmsMainScreen(this))));
    }

    /** Bottom quit pill + version footer. */
    private void drawFooter(GuiGraphicsExtractor context, Layout l,
                            int mouseX, int mouseY, long now) {
        if (l.showQuit) {
            int quitW = Math.min(140, width - 80);
            int quitX = (width - quitW) / 2;
            pillButton(context, "Quit", quitX, l.quitY, quitW, l, mouseX, mouseY, now);
            hits.add(new Hit(quitX, l.quitY, quitW, l.pillH, minecraft::stop));
        }

        String footer = "Jayver Client " + JayverClientState.CLIENT_VERSION + " \u00b7 Fabric 26.3";
        Theme.ui(context, footer, (width - Theme.uiWidth(footer)) / 2, l.footerY, FOOTER);
    }

    // ------------------------------------------------------------------
    // Input
    // ------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            for (int i = hits.size() - 1; i >= 0; i--) {
                Hit hit = hits.get(i);
                if (hit.contains(event.x(), event.y())) {
                    hit.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    protected boolean isPauseScreen() {
        return false;
    }

    @Override
    protected boolean shouldCloseOnEsc() {
        return false;
    }

    // ------------------------------------------------------------------
    // Drawing helpers
    // ------------------------------------------------------------------

    private void pillButton(GuiGraphicsExtractor context, String label, int x, int y, int w,
                            Layout l, int mouseX, int mouseY, long now) {
        boolean hoverState = inside(mouseX, mouseY, x, y, w, l.pillH);
        float t = hover.progress(label, hoverState, now);
        int bg = Ease.lerpColor(Theme.GLASS_PANEL, Theme.GLASS_PANEL_HOVER, t);
        context.fill(x, y, x + w, y + l.pillH, bg);
        context.fill(x, y, x + w, y + 1, Theme.GLASS_SPECULAR);
        border(context, x, y, w, l.pillH);
        int tw = Theme.uiWidth(label);
        int textColor = Ease.lerpColor(Theme.TEXT_MUTED, Theme.TEXT_PRIMARY, t);
        Theme.ui(context, label, x + (w - tw) / 2, y + (l.pillH - 8) / 2, textColor);
    }

    private void squareButton(GuiGraphicsExtractor context, String letter, int x, int y, int size,
                              int mouseX, int mouseY, long now) {
        boolean hoverState = inside(mouseX, mouseY, x, y, size, size);
        float t = hover.progress(letter, hoverState, now);
        int bg = Ease.lerpColor(Theme.GLASS_PANEL, Theme.GLASS_PANEL_HOVER, t);
        context.fill(x, y, x + size, y + size, bg);
        border(context, x, y, size, size);
        int tw = Theme.uiWidth(letter);
        int textColor = Ease.lerpColor(Theme.TEXT_MUTED, Theme.TEXT_PRIMARY, t);
        Theme.ui(context, letter, x + (size - tw) / 2, y + (size - 8) / 2, textColor);
    }

    private static void border(GuiGraphicsExtractor context, int x, int y, int w, int h) {
        context.fill(x, y, x + w, y + 1, Theme.GLASS_BORDER);
        context.fill(x, y + h - 1, x + w, y + h, Theme.GLASS_BORDER);
        context.fill(x, y, x + 1, y + h, Theme.GLASS_BORDER);
        context.fill(x + w - 1, y, x + w, y + h, Theme.GLASS_BORDER);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
