package dev.jayver.client.fabric26.screen;

import dev.jayver.client.core.ui.Ease;
import dev.jayver.client.core.ui.HoverEase;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.realmsclient.RealmsMainScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Jayver's quiet-luxury title screen: either an optional full-bleed
 * cover-cropped {@code assets/jayver/textures/ui/title_bg.png} with gentle
 * mouse parallax, or Minecraft's rotating 3D panorama softly blurred under
 * a smooth smoked-obsidian vignette + edge scrim. Top-bar chrome uses sleek
 * {@code 22×22} glass pills and a matching {@code 22px} account pill, framing
 * a tightly spaced brand hero, a balanced menu stack, and a quiet bottom
 * {@code Quit Game} pill + version caption.
 */
public final class JayverTitleScreen extends Screen {

    // ------------------------------------------------------------------
    // Brand art (bundled at assets/jayver/textures/gui/ & ui/)
    // ------------------------------------------------------------------

    private static final Identifier TITLE_BG_JVF =
            Identifier.fromNamespaceAndPath("jayver", "textures/ui/title_bg.jvf");
    private static final Identifier TITLE_BG_JVF_TEX =
            Identifier.fromNamespaceAndPath("jayver", "dynamic/title_bg_jvf");
    private static final Identifier TITLE_BG =
            Identifier.fromNamespaceAndPath("jayver", "textures/ui/title_bg.png");
    private static final Identifier TITLE_VIGNETTE =
            Identifier.fromNamespaceAndPath("jayver", "textures/ui/title_vignette.png");

    private static final Identifier LOGO =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/logo_mark.png");
    private static final Identifier WORDMARK =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/wordmark.png");
    private static final Identifier ICON_GRID =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/icon_grid.png");
    private static final Identifier ICON_LAYOUT =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/icon_layout.png");
    private static final Identifier ICON_SLIDERS =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/icon_sliders.png");
    private static final Identifier ICON_GEAR =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/icon_gear.png");
    private static final Identifier ICON_GLOBE =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/icon_globe.png");
    private static final Identifier ICON_CROWN =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/icon_crown.png");
    private static final Identifier ICON_DOTS =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/icon_dots.png");
    private static final Identifier ICON_PERSON =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/icon_person.png");
    private static final Identifier ICON_PERSONS =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/icon_persons.png");
    private static final Identifier ICON_POWER =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/icon_power.png");
    private static final Identifier HEAD =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/player_head.png");

    // Source dimensions of the brand art (for correct aspect maths).
    private static final int VIGNETTE_SRC = 256;
    private static final int MARK_SRC = 256;
    private static final int WORD_SRC_W = 440;
    private static final int WORD_SRC_H = 73;
    private static final int ICON_SRC = 64;
    private static final int HEAD_SRC = 16;

    // Gentle mouse parallax overscan (px).
    private static final int PARALLAX_PAD_X = 10;
    private static final int PARALLAX_PAD_Y = 7;

    // ------------------------------------------------------------------
    // Palette
    // ------------------------------------------------------------------

    /** Bright account name: #F4F4F6. */
    private static final int ACCOUNT_TEXT = 0xFFF4F4F6;
    /** Quiet caption under Quit Game (low opacity). */
    private static final int CAPTION = 0x52FFFFFF;
    private static final int BTN_TEXT = 0xFFE5E7EB;
    private static final int BTN_TEXT_HOVER = 0xFFFFFFFF;
    private static final int ICON_IDLE = 0xFFC7CDD6;
    private static final int ICON_HOVER = 0xFFFFFFFF;

    private final List<Hit> hits = new ArrayList<>();
    private final HoverEase hover = new HoverEase(Ease.STANDARD);

    // Animated JVF / static PNG backdrop state (resolved lazily after init / reload).
    private boolean bgChecked;
    private JvfBackgroundPlayer jvfPlayer;
    private boolean hasTitleBg;
    private int bgSrcW = 1920;
    private int bgSrcH = 1080;
    private float parallaxX;
    private float parallaxY;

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
            int stackTop, int quitH, int quitY) {
    }

    public JayverTitleScreen() {
        super(Component.literal("Jayver"));
    }

    @Override
    protected void init() {
        super.init();
        bgChecked = false;
        resolveBackground();
    }

    @Override
    public void removed() {
        releaseJvf();
        super.removed();
    }

    private void releaseJvf() {
        if (jvfPlayer != null) {
            jvfPlayer.close();
            jvfPlayer = null;
        }
    }

    private void resolveBackground() {
        if (bgChecked || minecraft == null) {
            return;
        }
        bgChecked = true;
        releaseJvf();
        var resources = minecraft.getResourceManager();
        jvfPlayer = JvfBackgroundPlayer.open(resources, minecraft.getTextureManager(),
                TITLE_BG_JVF, TITLE_BG_JVF_TEX);
        if (jvfPlayer != null) {
            hasTitleBg = false;
            return;
        }
        var resource = resources.getResource(TITLE_BG);
        if (resource.isEmpty()) {
            hasTitleBg = false;
            return;
        }
        try (var stream = resource.get().open();
             var image = NativeImage.read(stream)) {
            bgSrcW = Math.max(1, image.getWidth());
            bgSrcH = Math.max(1, image.getHeight());
            hasTitleBg = true;
        } catch (Exception ignored) {
            hasTitleBg = false;
        }
    }

    private Layout layout() {
        boolean tiny = height < 300;        // 720p@3x / 1080p@4x
        boolean compact = !tiny && height < 480;

        int edge = tiny ? 10 : (compact ? 14 : 16);
        int corner = 22;
        int cornerGap = 5;

        int pillH = tiny ? 22 : (compact ? 25 : 26);
        int pillGap = tiny ? 5 : (compact ? 5 : 6);
        int stackW = tiny ? 184 : 196;
        int halfW = (stackW - pillGap) / 2;

        int markSize = tiny ? 22 : (compact ? 30 : 34);
        int wordW = tiny ? 138 : (compact ? 180 : 204);
        int wordH = Math.max(14, Math.round(wordW * (float) WORD_SRC_H / WORD_SRC_W));
        // logo_mark.png carries ~12.5% transparent bottom padding, so keep the layout gap tight.
        int markWordGap = tiny ? 0 : (compact ? 1 : 2);

        int heroH = markSize + markWordGap + wordH;
        int stackH = pillH * 3 + pillGap * 2;
        int heroStackGap = tiny ? 12 : (compact ? 18 : 24);
        int totalH = heroH + heroStackGap + stackH;

        int quitH = tiny ? 20 : (compact ? 23 : 24);
        int quitY = height - (tiny ? 34 : (compact ? 42 : 48));

        int minBrandTop = edge + corner + (tiny ? 4 : (compact ? 10 : 16));
        int avail = Math.max(0, quitY - minBrandTop - totalH);
        int brandTop = minBrandTop + Math.round(avail * (tiny ? 0.48F : 0.44F));
        int wordY = brandTop + markSize + markWordGap;
        int stackTop = wordY + wordH + heroStackGap;

        return new Layout(edge, corner, cornerGap, pillH, pillGap, stackW, halfW,
                brandTop, markSize, wordY, wordW, wordH, stackTop, quitH, quitY);
    }

    // ------------------------------------------------------------------
    // Background: title_bg.jvf -> title_bg.png -> panorama, live blur + vignette
    // ------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        resolveBackground();
        Identifier jvfTex = jvfPlayer != null ? jvfPlayer.updateAndGetTexture() : null;
        if (jvfTex != null) {
            drawCoverParallax(context, jvfTex, jvfPlayer.width(), jvfPlayer.height(), mouseX, mouseY);
        } else if (hasTitleBg) {
            drawCoverParallax(context, TITLE_BG, bgSrcW, bgSrcH, mouseX, mouseY);
        } else if (jvfPlayer != null) {
            // Brief obsidian frame while frame 0 finishes decoding on the worker thread.
            context.fill(0, 0, width, height, 0xFF06070A);
        } else {
            extractPanorama(context, delta);
        }

        // Advance to a fresh stratum so the native blur pass blurs the backdrop itself.
        context.nextStratum();
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || state.config().client.titleBackgroundBlur) {
            extractBlurredBackground(context);
        }

        // Smooth radial vignette + subtle top/bottom scrim (zero banding).
        context.blit(RenderPipelines.GUI_TEXTURED, TITLE_VIGNETTE,
                0, 0, 0F, 0F, width, height,
                VIGNETTE_SRC, VIGNETTE_SRC, VIGNETTE_SRC, VIGNETTE_SRC, 0xFFFFFFFF);
    }

    private void drawCoverParallax(GuiGraphicsExtractor context, Identifier texture,
                                   int srcW, int srcH, int mouseX, int mouseY) {
        float nx = width > 0 ? Math.max(-0.5F, Math.min(0.5F, (float) mouseX / width - 0.5F)) : 0.0F;
        float ny = height > 0 ? Math.max(-0.5F, Math.min(0.5F, (float) mouseY / height - 0.5F)) : 0.0F;
        float targetX = -nx * (PARALLAX_PAD_X * 1.6F);
        float targetY = -ny * (PARALLAX_PAD_Y * 1.6F);
        parallaxX += (targetX - parallaxX) * 0.08F;
        parallaxY += (targetY - parallaxY) * 0.08F;

        int drawW = width + PARALLAX_PAD_X * 2;
        int drawH = height + PARALLAX_PAD_Y * 2;
        int drawX = Math.max(-PARALLAX_PAD_X * 2, Math.min(0, Math.round(parallaxX) - PARALLAX_PAD_X));
        int drawY = Math.max(-PARALLAX_PAD_Y * 2, Math.min(0, Math.round(parallaxY) - PARALLAX_PAD_Y));

        // Cover-crop source UV region so the backdrop never stretches or distorts.
        float srcAspect = (float) srcW / srcH;
        float dstAspect = (float) drawW / drawH;
        float u = 0.0F;
        float v = 0.0F;
        int regionW = srcW;
        int regionH = srcH;
        if (srcAspect > dstAspect) {
            regionW = Math.max(1, Math.round(srcH * dstAspect));
            u = (srcW - regionW) * 0.5F;
        } else if (srcAspect < dstAspect) {
            regionH = Math.max(1, Math.round(srcW / dstAspect));
            v = (srcH - regionH) * 0.5F;
        }

        context.blit(RenderPipelines.GUI_TEXTURED, texture,
                drawX, drawY, u, v, drawW, drawH,
                regionW, regionH, srcW, srcH, 0xFFFFFFFF);
    }

    // ------------------------------------------------------------------
    // Content
    // ------------------------------------------------------------------

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        hits.clear();
        tipText = null;
        super.extractRenderState(context, mouseX, mouseY, delta);

        Layout l = layout();
        long now = System.currentTimeMillis();
        drawTopLeft(context, l, mouseX, mouseY, now);
        drawTopRight(context, l, mouseX, mouseY, now);
        drawBrand(context, l);
        drawMenuPills(context, l, mouseX, mouseY, now);
        drawQuit(context, l, mouseX, mouseY, now);
        drawTooltip(context);
    }

    /** Top-left: sleek 22×22 Jayver Menu / HUD Editor / Options icon pills. */
    private void drawTopLeft(GuiGraphicsExtractor context, Layout l,
                             int mouseX, int mouseY, long now) {
        int x = l.edge();
        int y = l.edge();

        iconButton(context, "menu", ICON_GRID, x, y, l.corner(), "Jayver Menu",
                mouseX, mouseY, now);
        hits.add(new Hit(x, y, l.corner(), l.corner(),
                () -> minecraft.gui.setScreen(new JayverOverlayScreen())));

        x += l.corner() + l.cornerGap();
        iconButton(context, "hud", ICON_LAYOUT, x, y, l.corner(), "HUD Editor",
                mouseX, mouseY, now);
        hits.add(new Hit(x, y, l.corner(), l.corner(),
                () -> minecraft.gui.setScreen(new JayverHudEditorScreen(this))));

        x += l.corner() + l.cornerGap();
        iconButton(context, "settings", ICON_SLIDERS, x, y, l.corner(), "Options",
                mouseX, mouseY, now);
        hits.add(new Hit(x, y, l.corner(), l.corner(),
                () -> minecraft.gui.setScreen(new OptionsScreen(this, minecraft.options))));
    }

    /** Top-right: slim 22px account pill (skin head + name) + Realms / Language / More. */
    private void drawTopRight(GuiGraphicsExtractor context, Layout l,
                              int mouseX, int mouseY, long now) {
        String user = minecraft.getUser().getName();
        int textW = Theme.uiWidth(user);
        int pillH = l.corner();
        int chip = 14;
        int pillW = 4 + chip + 5 + textW + 8;

        int dotsX = width - l.edge() - l.corner();
        int globeX = dotsX - l.cornerGap() - l.corner();
        int crownX = globeX - l.cornerGap() - l.corner();
        int pillX = crownX - l.cornerGap() - pillW;
        int y = l.edge();

        boolean pillHover = inside(mouseX, mouseY, pillX, y, pillW, pillH);
        float pt = hover.progress("account", pillHover, now);
        Theme.pillEased(context, pillX, y, pillW, pillH, pt);

        int chipX = pillX + 4;
        int chipY = y + (pillH - chip) / 2;
        context.blit(RenderPipelines.GUI_TEXTURED, HEAD,
                chipX, chipY, 0F, 0F, chip, chip, HEAD_SRC, HEAD_SRC, HEAD_SRC, HEAD_SRC,
                0xFFFFFFFF);
        int nameColor = Ease.lerpColor(ACCOUNT_TEXT, 0xFFFFFFFF, pt);
        Theme.ui(context, user, chipX + chip + 5, y + (pillH - 8) / 2, nameColor);

        iconButton(context, "realms", ICON_CROWN, crownX, y, l.corner(), "Realms",
                mouseX, mouseY, now);
        hits.add(new Hit(crownX, y, l.corner(), l.corner(),
                () -> minecraft.gui.setScreen(new RealmsMainScreen(this))));

        iconButton(context, "lang", ICON_GLOBE, globeX, y, l.corner(), "Language",
                mouseX, mouseY, now);
        hits.add(new Hit(globeX, y, l.corner(), l.corner(),
                () -> minecraft.gui.setScreen(new LanguageSelectScreen(this, minecraft.options,
                        minecraft.getLanguageManager()))));

        iconButton(context, "more", ICON_DOTS, dotsX, y, l.corner(), "More",
                mouseX, mouseY, now);
        hits.add(new Hit(dotsX, y, l.corner(), l.corner(),
                () -> minecraft.gui.setScreen(new OptionsScreen(this, minecraft.options))));
    }

    /** Center hero: real J mark + wordmark, optically tightened. */
    private void drawBrand(GuiGraphicsExtractor context, Layout l) {
        int cx = width / 2;

        context.blit(RenderPipelines.GUI_TEXTURED, LOGO,
                cx - l.markSize() / 2, l.brandTop(), 0F, 0F, l.markSize(), l.markSize(),
                MARK_SRC, MARK_SRC, MARK_SRC, MARK_SRC, 0xFFFFFFFF);

        context.blit(RenderPipelines.GUI_TEXTURED, WORDMARK,
                cx - l.wordW() / 2, l.wordY(), 0F, 0F, l.wordW(), l.wordH(),
                WORD_SRC_W, WORD_SRC_H, WORD_SRC_W, WORD_SRC_H, 0xFFFFFFFF);
    }

    /** Balanced pill stack: Singleplayer / Multiplayer / Options | Realms. */
    private void drawMenuPills(GuiGraphicsExtractor context, Layout l,
                               int mouseX, int mouseY, long now) {
        int x = width / 2 - l.stackW() / 2;
        int y = l.stackTop();
        int gap = l.pillGap();

        pillButton(context, "Singleplayer", ICON_PERSON, x, y, l.stackW(), l.pillH(), mouseX, mouseY, now);
        hits.add(new Hit(x, y, l.stackW(), l.pillH(),
                () -> minecraft.gui.setScreen(new SelectWorldScreen(this))));

        y += l.pillH() + gap;
        pillButton(context, "Multiplayer", ICON_PERSONS, x, y, l.stackW(), l.pillH(), mouseX, mouseY, now);
        hits.add(new Hit(x, y, l.stackW(), l.pillH(),
                () -> minecraft.gui.setScreen(new JoinMultiplayerScreen(this))));

        y += l.pillH() + gap;
        pillButton(context, "Options", ICON_GEAR, x, y, l.halfW(), l.pillH(), mouseX, mouseY, now);
        hits.add(new Hit(x, y, l.halfW(), l.pillH(),
                () -> minecraft.gui.setScreen(new OptionsScreen(this, minecraft.options))));
        pillButton(context, "Realms", ICON_CROWN, x + l.halfW() + gap, y, l.halfW(), l.pillH(),
                mouseX, mouseY, now);
        hits.add(new Hit(x + l.halfW() + gap, y, l.halfW(), l.pillH(),
                () -> minecraft.gui.setScreen(new RealmsMainScreen(this))));
    }

    /** Bottom center: sleek Quit Game pill + quiet version caption. */
    private void drawQuit(GuiGraphicsExtractor context, Layout l,
                          int mouseX, int mouseY, long now) {
        String label = "Quit Game";
        int iconSize = 11;
        int pad = 10;
        int iconGap = 5;
        int w = pad + iconSize + iconGap + Theme.uiSemiWidth(label) + pad;
        int x = width / 2 - w / 2;
        int y = l.quitY();

        boolean hoverState = inside(mouseX, mouseY, x, y, w, l.quitH());
        float t = hover.progress("quit", hoverState, now);
        Theme.pillEased(context, x, y, w, l.quitH(), t);
        int tint = Ease.lerpColor(ICON_IDLE, ICON_HOVER, t);
        context.blit(RenderPipelines.GUI_TEXTURED, ICON_POWER,
                x + pad, y + (l.quitH() - iconSize) / 2, 0F, 0F, iconSize, iconSize,
                ICON_SRC, ICON_SRC, ICON_SRC, ICON_SRC, tint);
        int textColor = Ease.lerpColor(BTN_TEXT, BTN_TEXT_HOVER, t);
        Theme.uiSemi(context, label, x + pad + iconSize + iconGap,
                y + (l.quitH() - 8) / 2, textColor);
        hits.add(new Hit(x, y, w, l.quitH(), minecraft::stop));

        String caption = "Jayver Client " + JayverClientState.CLIENT_VERSION + " \u00b7 Fabric 26.3";
        Theme.ui(context, caption, width / 2 - Theme.uiWidth(caption) / 2, height - 13, CAPTION);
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
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    // ------------------------------------------------------------------
    // Drawing helpers
    // ------------------------------------------------------------------

    /** Rounded dark-glass pill with a crisp 11px icon + centered label. */
    private void pillButton(GuiGraphicsExtractor context, String label, Identifier icon,
                            int x, int y, int w, int h, int mouseX, int mouseY, long now) {
        boolean hoverState = inside(mouseX, mouseY, x, y, w, h);
        float t = hover.progress(label, hoverState, now);
        Theme.pillEased(context, x, y, w, h, t);

        int iconSize = 11;
        int iconGap = 5;
        int tw = Theme.uiSemiWidth(label);
        int groupW = iconSize + iconGap + tw;
        int gx = x + (w - groupW) / 2;
        int tint = Ease.lerpColor(ICON_IDLE, ICON_HOVER, t);
        context.blit(RenderPipelines.GUI_TEXTURED, icon,
                gx, y + (h - iconSize) / 2, 0F, 0F, iconSize, iconSize,
                ICON_SRC, ICON_SRC, ICON_SRC, ICON_SRC, tint);
        int textColor = Ease.lerpColor(BTN_TEXT, BTN_TEXT_HOVER, t);
        Theme.uiSemi(context, label, gx + iconSize + iconGap, y + (h - 8) / 2, textColor);
    }

    /** Sleek 22×22 glass icon pill with centered 10px icon and hover tooltip. */
    private void iconButton(GuiGraphicsExtractor context, String key, Identifier icon,
                            int x, int y, int size, String tip,
                            int mouseX, int mouseY, long now) {
        boolean hoverState = inside(mouseX, mouseY, x, y, size, size);
        float t = hover.progress(key, hoverState, now);
        Theme.pillEased(context, x, y, size, size, t);
        int is = 10;
        int tint = Ease.lerpColor(ICON_IDLE, ICON_HOVER, t);
        context.blit(RenderPipelines.GUI_TEXTURED, icon,
                x + (size - is) / 2, y + (size - is) / 2, 0F, 0F, is, is,
                ICON_SRC, ICON_SRC, ICON_SRC, ICON_SRC, tint);
        if (hoverState) {
            tipText = tip;
            tipX = x + size / 2;
            tipY = y + size + 4;
        }
    }

    private void drawTooltip(GuiGraphicsExtractor context) {
        if (tipText == null) {
            return;
        }
        int pad = 7;
        int h = 17;
        int tw = Theme.uiWidth(tipText);
        int tx = Math.max(4, Math.min(width - 4 - tw - pad * 2, tipX - tw / 2 - pad));
        Theme.pill(context, tx, tipY, tw + pad * 2, h, false);
        Theme.ui(context, tipText, tx + pad, tipY + (h - 8) / 2, BTN_TEXT);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
