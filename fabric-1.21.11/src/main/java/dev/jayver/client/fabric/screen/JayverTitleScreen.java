package dev.jayver.client.fabric.screen;

import dev.jayver.client.core.ui.Ease;
import dev.jayver.client.core.ui.HoverEase;
import dev.jayver.client.fabric.JayverClientState;
import dev.jayver.client.fabric.Theme;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Jayver's clean, compact title screen: Minecraft's real rotating 3D
 * panorama full-bleed under one uniform smoked-obsidian tint
 * ({@code rgba(6,7,9,0.28)}) — no sidebars, no hard edges. Compact rounded
 * dark-glass icon buttons in the top corners (Jayver Menu / HUD Editor /
 * Settings on the left; account pill + Realms / Language / More on the
 * right), the real brand mark + wordmark hero, a tight 204px pill stack
 * (Singleplayer / Multiplayer / Options + Realms), and a centered
 * {@code Quit Game} pill with a tiny quiet version caption beneath it.
 * Every surface is an anti-aliased 9-slice rounded rect (see {@link Theme})
 * with eased hover transitions.
 */
public final class JayverTitleScreen extends Screen {

    // ------------------------------------------------------------------
    // Brand art (bundled at assets/jayver/textures/gui/…)
    // ------------------------------------------------------------------

    private static final Identifier LOGO = Identifier.of("jayver", "textures/gui/logo_mark.png");
    private static final Identifier WORDMARK = Identifier.of("jayver", "textures/gui/wordmark.png");
    private static final Identifier ICON_GRID = Identifier.of("jayver", "textures/gui/icon_grid.png");
    private static final Identifier ICON_LAYOUT = Identifier.of("jayver", "textures/gui/icon_layout.png");
    private static final Identifier ICON_SLIDERS = Identifier.of("jayver", "textures/gui/icon_sliders.png");
    private static final Identifier ICON_GEAR = Identifier.of("jayver", "textures/gui/icon_gear.png");
    private static final Identifier ICON_GLOBE = Identifier.of("jayver", "textures/gui/icon_globe.png");
    private static final Identifier ICON_CROWN = Identifier.of("jayver", "textures/gui/icon_crown.png");
    private static final Identifier ICON_DOTS = Identifier.of("jayver", "textures/gui/icon_dots.png");
    private static final Identifier ICON_PERSON = Identifier.of("jayver", "textures/gui/icon_person.png");
    private static final Identifier ICON_PERSONS = Identifier.of("jayver", "textures/gui/icon_persons.png");
    private static final Identifier ICON_POWER = Identifier.of("jayver", "textures/gui/icon_power.png");
    private static final Identifier HEAD = Identifier.of("jayver", "textures/gui/player_head.png");

    // Source dimensions of the brand art (for correct aspect maths).
    private static final int MARK_SRC = 256;
    private static final int WORD_SRC_W = 440;
    private static final int WORD_SRC_H = 73;
    private static final int ICON_SRC = 64;
    private static final int HEAD_SRC = 16;

    // ------------------------------------------------------------------
    // Palette
    // ------------------------------------------------------------------

    /** Uniform panorama tint: rgba(6,7,9,0.28). */
    private static final int PANO_TINT = 0x47060709;
    /** Bright account name: #F4F4F6. */
    private static final int ACCOUNT_TEXT = 0xFFF4F4F6;
    /** Quiet caption under Quit Game (low opacity). */
    private static final int CAPTION = 0x59FFFFFF;
    private static final int BTN_TEXT = 0xFFF1F5F9;
    private static final int BTN_TEXT_HOVER = 0xFFFFFFFF;

    private final List<Hit> hits = new ArrayList<>();
    private final HoverEase hover = new HoverEase(Ease.STANDARD);

    // Hover tooltip for the corner icons (rendered last, once per frame).
    private String tipText;
    private int tipX;
    private int tipY;

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    /** Responsive metrics resolved once per frame from the current size. */
    private record Layout(
            int edge, int corner, int cornerGap,
            int pillH, int pillGap, int stackW, int halfW,
            int brandTop, int markSize,
            int wordY, int wordW, int wordH,
            int stackTop, int quitY) {
    }

    public JayverTitleScreen() {
        super(Text.literal("Jayver"));
    }

    private Layout layout() {
        boolean compact = height < 480; // GUI scale 4 / short displays
        int edge = compact ? 10 : 16;
        int corner = 24;
        int cornerGap = 6;
        int pillH = compact ? 24 : 28;
        int pillGap = 6;
        int stackW = 204;
        int halfW = (stackW - pillGap) / 2;

        int markSize = compact ? 24 : 36;
        int wordW = compact ? 150 : 210;
        int wordH = Math.max(14, Math.round(wordW * (float) WORD_SRC_H / WORD_SRC_W));

        int brandTop = compact ? 44 : 56;
        int wordY = brandTop + markSize + 6;
        int stackTop = compact ? 113 : 159;
        int quitY = height - 44;

        return new Layout(edge, corner, cornerGap, pillH, pillGap, stackW, halfW,
                brandTop, markSize, wordY, wordW, wordH, stackTop, quitY);
    }

    // ------------------------------------------------------------------
    // Background: real rotating panorama + one uniform tint
    // ------------------------------------------------------------------

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // Minecraft's real rotating 3D world panorama (Screen#renderPanoramaBackground).
        renderPanoramaBackground(context, delta);
        // One smooth, uniform smoked-obsidian tint — no bands, no hard edges.
        context.fill(0, 0, width, height, PANO_TINT);
    }

    // ------------------------------------------------------------------
    // Content
    // ------------------------------------------------------------------

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        hits.clear();
        tipText = null;
        super.render(context, mouseX, mouseY, delta);

        Layout l = layout();
        long now = System.currentTimeMillis();
        drawTopLeft(context, l, mouseX, mouseY, now);
        drawTopRight(context, l, mouseX, mouseY, now);
        drawBrand(context, l);
        drawMenuPills(context, l, mouseX, mouseY, now);
        drawQuit(context, l, mouseX, mouseY, now);
        drawTooltip(context);
    }

    /** Top-left: Jayver Menu / HUD Editor / Settings icon buttons. */
    private void drawTopLeft(DrawContext context, Layout l,
                             int mouseX, int mouseY, long now) {
        int x = l.edge();
        int y = l.edge();

        iconButton(context, "menu", ICON_GRID, x, y, l.corner(), "Jayver Menu",
                mouseX, mouseY, now);
        hits.add(new Hit(x, y, l.corner(), l.corner(),
                () -> client.setScreen(new JayverOverlayScreen())));

        x += l.corner() + l.cornerGap();
        iconButton(context, "hud", ICON_LAYOUT, x, y, l.corner(), "HUD Editor",
                mouseX, mouseY, now);
        hits.add(new Hit(x, y, l.corner(), l.corner(),
                () -> client.setScreen(new JayverHudEditorScreen(this))));

        x += l.corner() + l.cornerGap();
        iconButton(context, "settings", ICON_SLIDERS, x, y, l.corner(), "Options",
                mouseX, mouseY, now);
        hits.add(new Hit(x, y, l.corner(), l.corner(),
                () -> client.setScreen(new OptionsScreen(this, client.options))));
    }

    /** Top-right: account pill (skin head + bright name) + Realms / Language / More. */
    private void drawTopRight(DrawContext context, Layout l,
                              int mouseX, int mouseY, long now) {
        String user = client.getSession().getUsername();
        int textW = Theme.uiWidth(user);
        int pillH = 26;
        int pillW = 6 + 16 + 6 + textW + 10;

        int dotsX = width - l.edge() - l.corner();
        int globeX = dotsX - l.cornerGap() - l.corner();
        int crownX = globeX - l.cornerGap() - l.corner();
        int pillX = crownX - l.cornerGap() - pillW;
        int y = l.edge();

        // Account pill: 9-slice glass, skin head, bright crisp name.
        boolean pillHover = inside(mouseX, mouseY, pillX, y, pillW, pillH);
        float pt = hover.progress("account", pillHover, now);
        Theme.pillEased(context, pillX, y, pillW, pillH, pt);

        int chip = 16;
        int chipX = pillX + 6;
        int chipY = y + (pillH - chip) / 2;
        context.drawTexture(RenderPipelines.GUI_TEXTURED, HEAD,
                chipX, chipY, 0.0f, 0.0f, chip, chip, HEAD_SRC, HEAD_SRC, HEAD_SRC, HEAD_SRC,
                0xFFFFFFFF);
        Theme.ui(context, user, chipX + chip + 6, y + (pillH - 8) / 2, ACCOUNT_TEXT);

        iconButton(context, "realms", ICON_CROWN, crownX, y, l.corner(), "Realms",
                mouseX, mouseY, now);
        hits.add(new Hit(crownX, y, l.corner(), l.corner(),
                () -> client.setScreen(new RealmsMainScreen(this))));

        iconButton(context, "lang", ICON_GLOBE, globeX, y, l.corner(), "Language",
                mouseX, mouseY, now);
        hits.add(new Hit(globeX, y, l.corner(), l.corner(),
                () -> client.setScreen(new LanguageOptionsScreen(this, client.options,
                        client.getLanguageManager()))));

        iconButton(context, "more", ICON_DOTS, dotsX, y, l.corner(), "More",
                mouseX, mouseY, now);
        hits.add(new Hit(dotsX, y, l.corner(), l.corner(),
                () -> client.setScreen(new OptionsScreen(this, client.options))));
    }

    /** Center hero: real J mark + wordmark, cleanly scaled. */
    private void drawBrand(DrawContext context, Layout l) {
        int cx = width / 2;

        context.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO,
                cx - l.markSize() / 2, l.brandTop(), 0.0f, 0.0f, l.markSize(), l.markSize(),
                MARK_SRC, MARK_SRC, MARK_SRC, MARK_SRC, 0xFFFFFFFF);

        context.drawTexture(RenderPipelines.GUI_TEXTURED, WORDMARK,
                cx - l.wordW() / 2, l.wordY(), 0.0f, 0.0f, l.wordW(), l.wordH(),
                WORD_SRC_W, WORD_SRC_H, WORD_SRC_W, WORD_SRC_H, 0xFFFFFFFF);
    }

    /** Tight pill stack: Singleplayer / Multiplayer / Options + Realms. */
    private void drawMenuPills(DrawContext context, Layout l,
                               int mouseX, int mouseY, long now) {
        int x = width / 2 - l.stackW() / 2;
        int y = l.stackTop();
        int gap = l.pillGap();

        pillButton(context, "Singleplayer", ICON_PERSON, x, y, l.stackW(), l, mouseX, mouseY, now);
        hits.add(new Hit(x, y, l.stackW(), l.pillH(),
                () -> client.setScreen(new SelectWorldScreen(this))));

        y += l.pillH() + gap;
        pillButton(context, "Multiplayer", ICON_PERSONS, x, y, l.stackW(), l, mouseX, mouseY, now);
        hits.add(new Hit(x, y, l.stackW(), l.pillH(),
                () -> client.setScreen(new MultiplayerScreen(this))));

        y += l.pillH() + gap;
        pillButton(context, "Options", ICON_GEAR, x, y, l.halfW(), l, mouseX, mouseY, now);
        hits.add(new Hit(x, y, l.halfW(), l.pillH(),
                () -> client.setScreen(new OptionsScreen(this, client.options))));
        pillButton(context, "Realms", ICON_CROWN, x + l.halfW() + gap, y, l.halfW(), l,
                mouseX, mouseY, now);
        hits.add(new Hit(x + l.halfW() + gap, y, l.halfW(), l.pillH(),
                () -> client.setScreen(new RealmsMainScreen(this))));
    }

    /** Bottom center: sleek Quit Game pill + tiny quiet version caption. */
    private void drawQuit(DrawContext context, Layout l,
                          int mouseX, int mouseY, long now) {
        String label = "Quit Game";
        int iconSize = 14;
        int w = 10 + iconSize + 6 + Theme.uiSemiWidth(label) + 10;
        int x = width / 2 - w / 2;
        int y = l.quitY();

        boolean hoverState = inside(mouseX, mouseY, x, y, w, l.pillH());
        float t = hover.progress("quit", hoverState, now);
        Theme.pillEased(context, x, y, w, l.pillH(), t);
        int tint = Ease.lerpColor(0xFFD1D5DB, 0xFFFFFFFF, t);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, ICON_POWER,
                x + 10, y + (l.pillH() - iconSize) / 2, 0.0f, 0.0f, iconSize, iconSize,
                ICON_SRC, ICON_SRC, ICON_SRC, ICON_SRC, tint);
        int textColor = Ease.lerpColor(BTN_TEXT, BTN_TEXT_HOVER, t);
        Theme.uiSemi(context, label, x + 10 + iconSize + 6,
                y + (l.pillH() - 8) / 2, textColor);
        hits.add(new Hit(x, y, w, l.pillH(), client::scheduleStop));

        String caption = "Jayver Client " + JayverClientState.CLIENT_VERSION + " \u00b7 Fabric 1.21.11";
        Theme.ui(context, caption, width / 2 - Theme.uiWidth(caption) / 2, height - 12, CAPTION);
    }

    // ------------------------------------------------------------------
    // Input
    // ------------------------------------------------------------------

    @Override
    public boolean mouseClicked(Click click, boolean doubleClick) {
        if (click.button() != 0) {
            return super.mouseClicked(click, doubleClick);
        }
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

    /** Rounded dark-glass pill with a small crisp icon + centered label. */
    private void pillButton(DrawContext context, String label, Identifier icon,
                            int x, int y, int w, Layout l, int mouseX, int mouseY, long now) {
        boolean hoverState = inside(mouseX, mouseY, x, y, w, l.pillH());
        float t = hover.progress(label, hoverState, now);
        Theme.pillEased(context, x, y, w, l.pillH(), t);

        int iconSize = 14;
        int tw = Theme.uiSemiWidth(label);
        int groupW = iconSize + 6 + tw;
        int gx = x + (w - groupW) / 2;
        int tint = Ease.lerpColor(0xFFD1D5DB, 0xFFFFFFFF, t);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, icon,
                gx, y + (l.pillH() - iconSize) / 2, 0.0f, 0.0f, iconSize, iconSize,
                ICON_SRC, ICON_SRC, ICON_SRC, ICON_SRC, tint);
        int textColor = Ease.lerpColor(BTN_TEXT, BTN_TEXT_HOVER, t);
        Theme.uiSemi(context, label, gx + iconSize + 6, y + (l.pillH() - 8) / 2, textColor);
    }

    /** Crisp custom icon button with a hover tooltip. */
    private void iconButton(DrawContext context, String key, Identifier icon,
                            int x, int y, int size, String tip,
                            int mouseX, int mouseY, long now) {
        boolean hoverState = inside(mouseX, mouseY, x, y, size, size);
        float t = hover.progress(key, hoverState, now);
        Theme.pillEased(context, x, y, size, size, t);
        int is = size - 10;
        int tint = Ease.lerpColor(0xFFD1D5DB, 0xFFFFFFFF, t);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, icon,
                x + (size - is) / 2, y + (size - is) / 2, 0.0f, 0.0f, is, is,
                ICON_SRC, ICON_SRC, ICON_SRC, ICON_SRC, tint);
        if (hoverState) {
            tipText = tip;
            tipX = x + size / 2;
            tipY = y + size + 4;
        }
    }

    private void drawTooltip(DrawContext context) {
        if (tipText == null) {
            return;
        }
        int tw = Theme.uiSemiWidth(tipText);
        int tx = Math.max(4, Math.min(width - 4 - tw - 16, tipX - tw / 2 - 8));
        Theme.pill(context, tx, tipY, tw + 16, 18, false);
        Theme.uiSemi(context, tipText, tx + 8, tipY + 5, BTN_TEXT);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
