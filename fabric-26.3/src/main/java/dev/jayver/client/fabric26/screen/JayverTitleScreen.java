package dev.jayver.client.fabric26.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.realmsclient.RealmsMainScreen;
import dev.jayver.client.core.ui.Ease;
import dev.jayver.client.core.ui.HoverEase;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.JayverIcons;
import dev.jayver.client.fabric26.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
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
 * Jayver's FastClient-grade matte obsidian title screen (MC 26.3): plays the
 * bundled {@code title_bg.jvf} video (or {@code title_bg.png}) with live native
 * GPU blur (respecting {@code titleBackgroundBlur}) and zero cursor parallax,
 * framed by compact 20px matte obsidian
 * chrome, crisp 4x-supersampled thin-stroke icons ({@link JayverIcons}), an
 * offline-aware Realms/Mods button, and Material 3 eased hover transitions.
 */
public final class JayverTitleScreen extends Screen {

    private static final Identifier TITLE_BG_JVF = Identifier.fromNamespaceAndPath("jayver", "textures/ui/title_bg.jvf");
    private static final Identifier TITLE_BG_JVF_TEX = Identifier.fromNamespaceAndPath("jayver", "dynamic/title_bg_jvf");
    private static final Identifier TITLE_BG = Identifier.fromNamespaceAndPath("jayver", "textures/ui/title_bg.png");
    private static final Identifier TITLE_VIGNETTE = Identifier.fromNamespaceAndPath("jayver", "textures/ui/title_vignette.png");
    private static final Identifier LOGO = Identifier.fromNamespaceAndPath("jayver", "textures/gui/logo_mark.png");

    private static final int VIGNETTE_SRC = 256;
    private static final int MARK_SRC = 256;

    // Palette.
    private static final int ACCOUNT_TEXT = 0xFFF4F4F6;
    private static final int CAPTION = 0x70FFFFFF;
    private static final int BTN_TEXT = 0xFFE5E7EB;
    private static final int BTN_TEXT_HOVER = 0xFFFFFFFF;
    private static final int ICON_IDLE = 0xB8FFFFFF;
    private static final int ICON_HOVER = 0xFFFFFFFF;
    private static final int QUIT_IDLE = 0xFFC5CBD4;

    private final List<Hit> hits = new ArrayList<>();
    private final HoverEase ease = new HoverEase(Ease.STANDARD);

    private JvfBackgroundPlayer jvfPlayer;
    private boolean bgChecked;
    private boolean hasStaticBg;
    private int staticBgW = 1920;
    private int staticBgH = 1080;

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    public JayverTitleScreen() {
        super(Component.literal("Jayver"));
    }

    @Override
    protected void init() {
        super.init();
        if (minecraft == null) {
            return;
        }
        if (jvfPlayer == null) {
            jvfPlayer = JvfBackgroundPlayer.open(minecraft.getResourceManager(), minecraft.getTextureManager(), TITLE_BG_JVF, TITLE_BG_JVF_TEX);
        }
        if (!bgChecked) {
            bgChecked = true;
            var res = minecraft.getResourceManager().getResource(TITLE_BG);
            if (res.isPresent()) {
                try (var in = res.get().open(); NativeImage img = NativeImage.read(in)) {
                    staticBgW = Math.max(1, img.getWidth());
                    staticBgH = Math.max(1, img.getHeight());
                    hasStaticBg = true;
                } catch (Exception ignored) {
                    hasStaticBg = false;
                }
            }
        }
    }

    @Override
    public void removed() {
        if (jvfPlayer != null) {
            jvfPlayer.close();
            jvfPlayer = null;
        }
        super.removed();
    }

    // ------------------------------------------------------------------
    // Background: title_bg.jvf -> title_bg.png -> vanilla panorama,
    // with live native GPU blur (when titleBackgroundBlur is enabled) + vignette.
    // ------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        boolean drewCustom = false;
        if (jvfPlayer != null) {
            boolean focused = minecraft == null || minecraft.isWindowActive();
            jvfPlayer.setPaused(!focused);
            Identifier frameTex = jvfPlayer.updateAndGetTexture();
            if (frameTex != null) {
                drawCover(context, frameTex, jvfPlayer.width(), jvfPlayer.height());
                drewCustom = true;
            } else {
                context.fill(0, 0, width, height, 0xFF06070A);
                drewCustom = true;
            }
        }
        if (!drewCustom && hasStaticBg) {
            drawCover(context, TITLE_BG, staticBgW, staticBgH);
            drewCustom = true;
        }
        if (!drewCustom) {
            extractPanorama(context, delta);
        }

        // Advance to a fresh stratum so Minecraft's native blur pass blurs the backdrop itself.
        context.nextStratum();
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || state.config().client.titleBackgroundBlur) {
            extractBlurredBackground(context);
        }
        context.blit(RenderPipelines.GUI_TEXTURED, TITLE_VIGNETTE,
                0, 0, 0F, 0F, width, height,
                VIGNETTE_SRC, VIGNETTE_SRC, VIGNETTE_SRC, VIGNETTE_SRC);
        drawSubtleEdgeScrim(context);
    }

    private void drawCover(GuiGraphicsExtractor context, Identifier tex, int srcW, int srcH) {
        float scale = Math.max((float) width / srcW, (float) height / srcH);
        int drawW = Math.max(width, Math.round(srcW * scale));
        int drawH = Math.max(height, Math.round(srcH * scale));
        int drawX = (width - drawW) / 2;
        int drawY = (height - drawH) / 2;
        context.blit(RenderPipelines.GUI_TEXTURED, tex,
                drawX, drawY, 0F, 0F, drawW, drawH,
                srcW, srcH, srcW, srcH);
    }

    /** Whisper-light top & bottom edge scrim so corner chrome stays readable. */
    private void drawSubtleEdgeScrim(GuiGraphicsExtractor context) {
        int band = Math.max(24, height / 6);
        context.fillGradient(0, 0, width, band, 0x2A060709, 0x00060709);
        context.fillGradient(0, height - band, width, height, 0x00060709, 0x36060709);
    }

    // ------------------------------------------------------------------
    // Content
    // ------------------------------------------------------------------

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        hits.clear();
        long now = System.currentTimeMillis();
        super.extractRenderState(context, mouseX, mouseY, delta);

        int margin = Math.max(8, Math.min(14, width / 56));
        int corner = 20;
        int cornerGap = 4;

        drawTopBar(context, mouseX, mouseY, now, margin, corner, cornerGap);

        boolean tight = height < 280;
        int pillH = 20;
        int pillGap = 4;
        int stackW = Math.min(168, Math.max(144, width - 32));
        int halfGap = 4;
        int halfW = (stackW - halfGap) / 2;

        int logoSize = tight ? 18 : 22;
        int brandTextGap = 7;
        float wordScale = tight ? 1.35F : 1.5F;
        int heroH = Math.max(logoSize, Math.round(9 * wordScale));
        int heroToStack = tight ? 14 : 18;
        int stackH = pillH * 3 + pillGap * 2;
        int groupH = heroH + heroToStack + stackH;

        int topLimit = margin + corner + 12;
        int quitH = 20;
        int bottomCaptionH = 11;
        int bottomLimit = height - margin - quitH - bottomCaptionH - 12;
        int groupTop = Math.max(topLimit, Math.min(bottomLimit - groupH, (height - groupH) / 2 - 4));

        drawBrandHero(context, groupTop, logoSize, brandTextGap, wordScale);
        drawMenuStack(context, groupTop + heroH + heroToStack, stackW, halfW, halfGap, pillH, pillGap,
                mouseX, mouseY, now);
        drawFooter(context, margin, quitH, mouseX, mouseY, now);
    }

    /** Top bar: left [Mods, HUD Editor]; right [Account, Language, Settings]. */
    private void drawTopBar(GuiGraphicsExtractor context, int mouseX, int mouseY, long now,
                            int margin, int corner, int gap) {
        int y = margin;
        int iconSize = 11;

        // Top-left: Mods + HUD Editor.
        iconSquare(context, "top:mods", JayverIcons.grid(), margin, y, corner, iconSize, mouseX, mouseY, now,
                () -> minecraft.gui.setScreen(new JayverOverlayScreen()));
        iconSquare(context, "top:hud", JayverIcons.layout(), margin + corner + gap, y, corner, iconSize,
                mouseX, mouseY, now,
                () -> minecraft.gui.setScreen(new JayverHudEditorScreen(this)));

        // Top-right: [Account] [Language] [Settings].
        int settingsX = width - margin - corner;
        int langX = settingsX - gap - corner;

        iconSquare(context, "top:settings", JayverIcons.sliders(), settingsX, y, corner, iconSize,
                mouseX, mouseY, now,
                () -> minecraft.gui.setScreen(new JayverSettingsScreen(this)));
        iconSquare(context, "top:lang", JayverIcons.globe(), langX, y, corner, iconSize,
                mouseX, mouseY, now,
                () -> minecraft.gui.setScreen(new LanguageSelectScreen(this, minecraft.options,
                        minecraft.getLanguageManager())));

        String rawUser = minecraft.getUser().getName();
        String user = rawUser == null || rawUser.isBlank() ? "Player" : rawUser;
        int leftEnd = margin + (corner + gap) * 2 + 12;
        int maxPillW = Math.max(56, langX - gap - leftEnd);
        int headSize = 12;
        int padL = 5;
        int headGap = 5;
        int padR = 7;
        int maxTextW = Math.max(16, maxPillW - padL - headSize - headGap - padR);
        String shownUser = trimUi(user, maxTextW);
        int pillW = padL + headSize + headGap + Theme.uiWidth(shownUser) + padR;
        int pillX = langX - gap - pillW;

        boolean pillHover = inside(mouseX, mouseY, pillX, y, pillW, corner);
        float pt = ease.progress("top:account", pillHover, now);
        Theme.pillEased(context, pillX, y, pillW, corner, pt);
        PlayerAvatarCache.draw(context, minecraft, pillX + padL, y + (corner - headSize) / 2, headSize);
        int nameColor = Ease.lerpColor(ACCOUNT_TEXT, BTN_TEXT_HOVER, pt);
        Theme.ui(context, shownUser, pillX + padL + headSize + headGap, y + (corner - 8) / 2, nameColor);
    }

    /** Crisp inline hero: 22x22 white J emblem + 1.5x Inter SemiBold JAYVER. */
    private void drawBrandHero(GuiGraphicsExtractor context, int topY, int logoSize, int gap, float wordScale) {
        String word = "JAYVER";
        int wordW = Math.round(Theme.uiSemiWidth(word) * wordScale);
        int totalW = logoSize + gap + wordW;
        int startX = (width - totalW) / 2;

        int heroH = Math.max(logoSize, Math.round(9 * wordScale));
        int logoY = topY + (heroH - logoSize) / 2;
        context.blit(RenderPipelines.GUI_TEXTURED, LOGO,
                startX, logoY, 0F, 0F, logoSize, logoSize,
                MARK_SRC, MARK_SRC, MARK_SRC, MARK_SRC, 0xFFFFFFFF);

        int wordX = startX + logoSize + gap;
        float wordY = topY + (heroH - 8 * wordScale) / 2.0F;
        var matrices = context.pose();
        matrices.pushMatrix();
        matrices.translate((float) wordX, wordY);
        matrices.scale(wordScale, wordScale);
        Theme.uiSemi(context, word, 0, 0, 0xFFF8FAFC);
        matrices.popMatrix();
    }

    /** Centered stack: Singleplayer, Multiplayer, [Options | Realms or Mods]. */
    private void drawMenuStack(GuiGraphicsExtractor context, int startY, int stackW, int halfW, int halfGap,
                               int pillH, int pillGap, int mouseX, int mouseY, long now) {
        int x = (width - stackW) / 2;
        int y = startY;

        menuPill(context, "btn:sp", JayverIcons.person(), "Singleplayer", x, y, stackW, pillH,
                mouseX, mouseY, now, () -> minecraft.gui.setScreen(new SelectWorldScreen(this)));

        y += pillH + pillGap;
        menuPill(context, "btn:mp", JayverIcons.persons(), "Multiplayer", x, y, stackW, pillH,
                mouseX, mouseY, now, () -> minecraft.gui.setScreen(new JoinMultiplayerScreen(this)));

        y += pillH + pillGap;
        menuPill(context, "btn:opt", JayverIcons.gear(), "Options", x, y, halfW, pillH,
                mouseX, mouseY, now, () -> minecraft.gui.setScreen(new OptionsScreen(this, minecraft.options)));

        if (isOfflineSession()) {
            menuPill(context, "btn:mods", JayverIcons.grid(), "Mods", x + halfW + halfGap, y, halfW, pillH,
                    mouseX, mouseY, now, () -> minecraft.gui.setScreen(new JayverOverlayScreen()));
        } else {
            menuPill(context, "btn:realms", JayverIcons.crown(), "Realms", x + halfW + halfGap, y, halfW, pillH,
                    mouseX, mouseY, now, () -> minecraft.gui.setScreen(new RealmsMainScreen(this)));
        }
    }

    /** Compact centered Quit Game pill + subtle 0.75x version caption below. */
    private void drawFooter(GuiGraphicsExtractor context, int margin, int quitH,
                            int mouseX, int mouseY, long now) {
        String caption = "Jayver " + JayverClientState.CLIENT_VERSION + " · Fabric " + JayverClientState.MC_VERSION;
        float capScale = 0.75F;
        int capW = Math.round(Theme.uiWidth(caption) * capScale);
        int capY = height - margin - 6;

        int quitW = 86;
        int quitX = (width - quitW) / 2;
        int quitY = capY - quitH - 6;
        boolean hover = inside(mouseX, mouseY, quitX, quitY, quitW, quitH);
        float t = ease.progress("btn:quit", hover, now);
        Theme.pillEased(context, quitX, quitY, quitW, quitH, t);

        int iconSize = 10;
        int labelGap = 5;
        String label = "Quit Game";
        int contentW = iconSize + labelGap + Theme.uiWidth(label);
        int contentX = quitX + (quitW - contentW) / 2;
        int iconColor = Ease.lerpColor(ICON_IDLE, ICON_HOVER, t);
        int textColor = Ease.lerpColor(QUIT_IDLE, BTN_TEXT_HOVER, t);
        drawIcon(context, JayverIcons.power(), contentX, quitY + (quitH - iconSize) / 2, iconSize, iconColor);
        Theme.ui(context, label, contentX + iconSize + labelGap, quitY + (quitH - 8) / 2, textColor);
        hits.add(new Hit(quitX, quitY, quitW, quitH, () -> minecraft.stop()));

        var matrices = context.pose();
        matrices.pushMatrix();
        matrices.translate((width - capW) / 2.0F, (float) capY);
        matrices.scale(capScale, capScale);
        Theme.ui(context, caption, 0, 0, CAPTION);
        matrices.popMatrix();
    }

    // ------------------------------------------------------------------
    // Drawing primitives
    // ------------------------------------------------------------------

    private void menuPill(GuiGraphicsExtractor context, String key, Identifier icon, String label,
                          int x, int y, int w, int h, int mouseX, int mouseY, long now, Runnable action) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        float t = ease.progress(key, hover, now);
        Theme.pillEased(context, x, y, w, h, t);

        int iconSize = 10;
        int gap = 5;
        int lw = Theme.uiSemiWidth(label);
        int totalW = iconSize + gap + lw;
        int startX = x + (w - totalW) / 2;
        int iconColor = Ease.lerpColor(ICON_IDLE, ICON_HOVER, t);
        int textColor = Ease.lerpColor(BTN_TEXT, BTN_TEXT_HOVER, t);
        drawIcon(context, icon, startX, y + (h - iconSize) / 2, iconSize, iconColor);
        Theme.uiSemi(context, label, startX + iconSize + gap, y + (h - 8) / 2, textColor);
        hits.add(new Hit(x, y, w, h, action));
    }

    private void iconSquare(GuiGraphicsExtractor context, String key, Identifier icon,
                            int x, int y, int size, int iconSize,
                            int mouseX, int mouseY, long now, Runnable action) {
        boolean hover = inside(mouseX, mouseY, x, y, size, size);
        float t = ease.progress(key, hover, now);
        Theme.pillEased(context, x, y, size, size, t);
        int color = Ease.lerpColor(ICON_IDLE, ICON_HOVER, t);
        drawIcon(context, icon, x + (size - iconSize) / 2, y + (size - iconSize) / 2, iconSize, color);
        hits.add(new Hit(x, y, size, size, action));
    }

    private static void drawIcon(GuiGraphicsExtractor context, Identifier icon, int x, int y, int size, int argb) {
        context.blit(RenderPipelines.GUI_TEXTURED, icon,
                x, y, 0F, 0F, size, size,
                JayverIcons.SRC_SIZE, JayverIcons.SRC_SIZE,
                JayverIcons.SRC_SIZE, JayverIcons.SRC_SIZE, argb);
    }

    private boolean isOfflineSession() {
        if (minecraft == null || minecraft.getUser() == null) {
            return true;
        }
        String token = minecraft.getUser().getAccessToken();
        return token == null || token.isBlank() || token.length() < 16
                || "0".equals(token)
                || "null".equalsIgnoreCase(token)
                || "offline".equalsIgnoreCase(token);
    }

    private static String trimUi(String text, int maxW) {
        if (Theme.uiWidth(text) <= maxW) {
            return text;
        }
        String out = text;
        while (out.length() > 1 && Theme.uiWidth(out + "…") > maxW) {
            out = out.substring(0, out.length() - 1);
        }
        return out + "…";
    }

    // ------------------------------------------------------------------
    // Input & lifecycle
    // ------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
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
        return false;
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
