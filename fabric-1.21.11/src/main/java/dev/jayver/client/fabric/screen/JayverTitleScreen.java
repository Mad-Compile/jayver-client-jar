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
 * Jayver's quiet-luxury title screen: Minecraft's real rotating 3D panorama
 * under a smoked-obsidian scrim (~30% centre → ~62% edges), the real brand
 * mark/wordmark header, responsive smoked-glass pill menus laid out top-down
 * so they never collide even at ~270px virtual heights (GUI scale 4 on short
 * displays), Material 3 eased hover transitions on every control, crisp
 * custom icon corner buttons (gear / globe / power) with hover tooltips, the
 * account pill with a Minecraft player head, and whisper-quiet corner
 * footers.
 */
public final class JayverTitleScreen extends Screen {

    // ------------------------------------------------------------------
    // Brand art (bundled at assets/jayver/textures/gui/…)
    // ------------------------------------------------------------------

    private static final Identifier LOGO = Identifier.of("jayver", "textures/gui/logo_mark.png");
    private static final Identifier WORDMARK = Identifier.of("jayver", "textures/gui/wordmark.png");
    private static final Identifier ICON_GEAR = Identifier.of("jayver", "textures/gui/icon_gear.png");
    private static final Identifier ICON_GLOBE = Identifier.of("jayver", "textures/gui/icon_globe.png");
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

    private static final int KICKER = 0xFF8E96A4;
    private static final int QUIET = 0xFF94A3B8;

    // Smoked-obsidian glass buttons.
    private static final int BTN_IDLE = 0x9E0A0C10;       // rgba(10,12,16,0.62)
    private static final int BTN_HOVER = 0xCC12161C;      // rgba(18,22,28,0.80)
    private static final int BTN_EDGE = 0x1EFFFFFF;       // rgba(255,255,255,0.12)
    private static final int BTN_EDGE_HOVER = 0xCC34D399; // emerald accent
    private static final int BTN_TEXT = 0xFFF1F5F9;
    private static final int BTN_TEXT_HOVER = 0xFFFFFFFF;
    private static final int BTN_TOP_GLOW = 0x14FFFFFF;   // inner top highlight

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
            int edge, int corner,
            int pillH, int pillGap, int pillW, int halfW,
            int brandTop, int markSize,
            int wordY, int wordW, int wordH,
            int kickerY, int pillsTop, int footerY) {
    }

    public JayverTitleScreen() {
        super(Text.literal("Jayver"));
    }

    private Layout layout() {
        boolean compact = height < 330; // GUI scale 4 / short displays
        int edge = compact ? 10 : 16;
        int corner = compact ? 24 : 28;
        int pillH = compact ? 24 : 30;
        int pillGap = compact ? 4 : 8;
        int pillW = Math.min(220, Math.max(180, width - 96));
        // Leave room for the three corner icons + account pill on narrow screens.
        pillW = Math.min(pillW, width - 2 * edge - 3 * corner - 24);
        int halfW = (pillW - 8) / 2;

        int markSize = compact ? 24 : 36;
        int wordW = Math.min(compact ? 150 : 220, Math.max(120, (int) (width * 0.42)));
        int wordH = Math.max(14, Math.round(wordW * (float) WORD_SRC_H / WORD_SRC_W));

        int brandTop = edge + corner + (compact ? 8 : 22);
        int wordY = brandTop + markSize + (compact ? 8 : 14);
        int kickerY = wordY + wordH + (compact ? 4 : 12);
        int stackH = 4 * pillH + 3 * pillGap;
        int footerY = height - 14;
        // Keep the pill stack clear of the corner footers even in absurd
        // windows; at the spec'd ~270px+ heights this clamp never engages.
        int pillsTop = Math.min(kickerY + (compact ? 14 : 32),
                Math.max(edge + corner + 4, footerY - 4 - stackH));

        return new Layout(edge, corner, pillH, pillGap, pillW, halfW,
                brandTop, markSize, wordY, wordW, wordH,
                kickerY, pillsTop, footerY);
    }

    // ------------------------------------------------------------------
    // Background: real rotating panorama + smoked-obsidian scrim
    // ------------------------------------------------------------------

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // Minecraft's real rotating 3D world panorama (Screen#renderPanoramaBackground).
        renderPanoramaBackground(context, delta);
        // Smoked-obsidian atmospheric scrim: ~30% centre → ~62% edges so the
        // live world stays visible while the dark-glass buttons keep contrast.
        context.fill(0, 0, width, height, 0x4D000000);
        context.fillGradient(0, 0, width, Math.max(1, height / 4), 0x4D000000, 0x00000000);
        context.fillGradient(0, height - Math.max(1, height / 5), width, height,
                0x00000000, 0x59000000);
        context.fillGradient(0, 0, Math.max(1, width / 5), height, 0x66000000, 0x00000000);
        context.fillGradient(width - Math.max(1, width / 5), 0, width, height,
                0x00000000, 0x66000000);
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
        drawIdentityRow(context, l, mouseX, mouseY, now);
        drawBrand(context, l, mouseX, mouseY, now);
        drawMenuPills(context, l, mouseX, mouseY, now);
        drawFooter(context, l);
        drawTooltip(context);
    }

    /** Top-right: account pill (player head + name) + gear / globe / power icons. */
    private void drawIdentityRow(DrawContext context, Layout l,
                                 int mouseX, int mouseY, long now) {
        String user = client.getSession().getUsername();
        int textW = Theme.uiWidth(user);
        int pillW = 6 + 16 + 6 + textW + 10;

        int powerX = width - l.edge - l.corner;
        int globeX = powerX - 6 - l.corner;
        int gearX = globeX - 6 - l.corner;
        int pillX = gearX - 6 - pillW;
        int y = l.edge;

        // Account pill (kept quiet; the chip is now a Minecraft player head).
        boolean pillHover = inside(mouseX, mouseY, pillX, y, pillW, l.corner);
        float pt = hover.progress("account", pillHover, now);
        int bg = Ease.lerpColor(Theme.GLASS_PANEL, Theme.GLASS_PANEL_HOVER, pt);
        context.fill(pillX, y, pillX + pillW, y + l.corner, bg);
        context.fill(pillX, y, pillX + pillW, y + 1, Theme.GLASS_SPECULAR);
        border(context, pillX, y, pillW, l.corner);

        int chip = Math.min(16, l.corner - 6);
        int chipX = pillX + 6;
        int chipY = y + (l.corner - chip) / 2;
        context.drawTexture(RenderPipelines.GUI_TEXTURED, HEAD,
                chipX, chipY, 0.0f, 0.0f, chip, chip, HEAD_SRC, HEAD_SRC, HEAD_SRC, HEAD_SRC,
                0xFFFFFFFF);
        int textColor = Ease.lerpColor(Theme.TEXT_MUTED, Theme.TEXT_PRIMARY, pt);
        Theme.ui(context, user, chipX + chip + 6, y + (l.corner - 8) / 2, textColor);

        iconButton(context, "opts", ICON_GEAR, gearX, y, l.corner, "Options",
                mouseX, mouseY, now);
        hits.add(new Hit(gearX, y, l.corner, l.corner,
                () -> client.setScreen(new OptionsScreen(this, client.options))));

        iconButton(context, "lang", ICON_GLOBE, globeX, y, l.corner, "Language",
                mouseX, mouseY, now);
        hits.add(new Hit(globeX, y, l.corner, l.corner,
                () -> client.setScreen(new LanguageOptionsScreen(this, client.options,
                        client.getLanguageManager()))));

        iconButton(context, "quit", ICON_POWER, powerX, y, l.corner, "Quit",
                mouseX, mouseY, now);
        hits.add(new Hit(powerX, y, l.corner, l.corner, client::scheduleStop));
    }

    /** Crisp brand header: real logo mark, razor wordmark, geometric-sans kicker. */
    private void drawBrand(DrawContext context, Layout l,
                           int mouseX, int mouseY, long now) {
        int cx = width / 2;

        context.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO,
                cx - l.markSize / 2, l.brandTop, 0.0f, 0.0f, l.markSize, l.markSize,
                MARK_SRC, MARK_SRC, MARK_SRC, MARK_SRC, 0xFFFFFFFF);

        context.drawTexture(RenderPipelines.GUI_TEXTURED, WORDMARK,
                cx - l.wordW / 2, l.wordY, 0.0f, 0.0f, l.wordW, l.wordH,
                WORD_SRC_W, WORD_SRC_H, WORD_SRC_W, WORD_SRC_H, 0xFFFFFFFF);

        String kicker = "JAYVER CLIENT \u00b7 1.21.11";
        Theme.ui(context, kicker, cx - Theme.uiWidth(kicker) / 2, l.kickerY, KICKER);
    }

    /** Four centered pill rows: Singleplayer / Multiplayer / Menu+HUD / Options+Realms. */
    private void drawMenuPills(DrawContext context, Layout l,
                               int mouseX, int mouseY, long now) {
        int x = width / 2 - l.pillW / 2;
        int y = l.pillsTop;
        int gap = l.pillGap;

        pillButton(context, "Singleplayer", x, y, l.pillW, l, mouseX, mouseY, now);
        hits.add(new Hit(x, y, l.pillW, l.pillH,
                () -> client.setScreen(new SelectWorldScreen(this))));

        y += l.pillH + gap;
        pillButton(context, "Multiplayer", x, y, l.pillW, l, mouseX, mouseY, now);
        hits.add(new Hit(x, y, l.pillW, l.pillH,
                () -> client.setScreen(new MultiplayerScreen(this))));

        y += l.pillH + gap;
        pillButton(context, "Jayver Menu", x, y, l.halfW, l, mouseX, mouseY, now);
        hits.add(new Hit(x, y, l.halfW, l.pillH,
                () -> client.setScreen(new JayverOverlayScreen())));
        pillButton(context, "HUD Editor", x + l.halfW + 8, y, l.halfW, l, mouseX, mouseY, now);
        hits.add(new Hit(x + l.halfW + 8, y, l.halfW, l.pillH,
                () -> client.setScreen(new JayverHudEditorScreen(this))));

        y += l.pillH + gap;
        pillButton(context, "Options", x, y, l.halfW, l, mouseX, mouseY, now);
        hits.add(new Hit(x, y, l.halfW, l.pillH,
                () -> client.setScreen(new OptionsScreen(this, client.options))));
        pillButton(context, "Realms", x + l.halfW + 8, y, l.halfW, l, mouseX, mouseY, now);
        hits.add(new Hit(x + l.halfW + 8, y, l.halfW, l.pillH,
                () -> client.setScreen(new RealmsMainScreen(this))));
    }

    /** Whisper-quiet corner footers (MC client standard). */
    private void drawFooter(DrawContext context, Layout l) {
        String ver = "Jayver Client " + JayverClientState.CLIENT_VERSION + " \u00b7 Fabric 1.21.11";
        Theme.ui(context, ver, l.edge, l.footerY, QUIET);

        String legal = "Not affiliated with Mojang AB.";
        Theme.ui(context, legal, width - l.edge - Theme.uiWidth(legal), l.footerY, QUIET);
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

    private void pillButton(DrawContext context, String label, int x, int y, int w,
                            Layout l, int mouseX, int mouseY, long now) {
        boolean hoverState = inside(mouseX, mouseY, x, y, w, l.pillH);
        float t = hover.progress(label, hoverState, now);
        glassRect(context, x, y, w, l.pillH, t);
        int tw = Theme.uiSemiWidth(label);
        int textColor = Ease.lerpColor(BTN_TEXT, BTN_TEXT_HOVER, t);
        Theme.uiSemi(context, label, x + (w - tw) / 2, y + (l.pillH - 8) / 2, textColor);
    }

    /** Crisp custom icon button with a hover tooltip. */
    private void iconButton(DrawContext context, String key, Identifier icon,
                            int x, int y, int size, String tip,
                            int mouseX, int mouseY, long now) {
        boolean hoverState = inside(mouseX, mouseY, x, y, size, size);
        float t = hover.progress(key, hoverState, now);
        glassRect(context, x, y, size, size, t);
        int is = size - 12;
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
        glassRect(context, tx, tipY, tw + 16, 18, 0F);
        Theme.uiSemi(context, tipText, tx + 8, tipY + 5, BTN_TEXT);
    }

    /**
     * Smoked-obsidian translucent glass: 1px corner bevel (the four corner
     * pixels stay transparent), hairline specular border that eases to
     * emerald on hover, subtle top inner highlight, eased background.
     */
    private static void glassRect(DrawContext context, int x, int y, int w, int h, float t) {
        int bg = Ease.lerpColor(BTN_IDLE, BTN_HOVER, t);
        int edge = Ease.lerpColor(BTN_EDGE, BTN_EDGE_HOVER, t);
        context.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);
        context.fill(x + 1, y + 1, x + w - 1, y + 2, BTN_TOP_GLOW);
        context.fill(x + 1, y, x + w - 1, y + 1, edge);
        context.fill(x + 1, y + h - 1, x + w - 1, y + h, edge);
        context.fill(x, y + 1, x + 1, y + h - 1, edge);
        context.fill(x + w - 1, y + 1, x + w, y + h - 1, edge);
    }

    private static void border(DrawContext context, int x, int y, int w, int h) {
        context.fill(x, y, x + w, y + 1, Theme.GLASS_BORDER);
        context.fill(x, y + h - 1, x + w, y + h, Theme.GLASS_BORDER);
        context.fill(x, y, x + 1, y + h, Theme.GLASS_BORDER);
        context.fill(x + w - 1, y, x + w, y + h, Theme.GLASS_BORDER);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
