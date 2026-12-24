package dev.jayver.client.fabric26.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.realmsclient.RealmsMainScreen;
import dev.jayver.client.core.ui.Ease;
import dev.jayver.client.core.ui.MotionState;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.Theme;
import dev.jayver.client.fabric26.ui.JayverFx;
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
 * Jayver Client title screen (MC 26.3): random/selected multi-background pool
 * (or optional animated {@code title_bg.jvf}) with live native GPU blur and
 * vignette, clean-room physical-pixel {@link JayverFx} tactile buttons,
 * Material Symbols Rounded vector icons, and nanosecond exponential motion.
 */
public final class JayverTitleScreen extends Screen {

    private static final Identifier LOGO = Identifier.fromNamespaceAndPath("jayver", "textures/gui/logo_mark.png");
    private static final int MARK_SRC = 256;

    private static final int ACCOUNT_TEXT = 0xFFF4F4F6;
    private static final int CAPTION = 0x80FFFFFF;
    private static final int BTN_TEXT = 0xFFE8EBF0;
    private static final int BTN_TEXT_HOVER = 0xFFFFFFFF;
    private static final int ICON_IDLE = 0xB8FFFFFF;
    private static final int ICON_HOVER = 0xFFFFFFFF;
    private static final int QUIT_IDLE = 0xFFC5CBD4;

    private final List<Hit> hits = new ArrayList<>();
    private final MotionState motion = new MotionState();
    private JvfBackgroundPlayer jvfPlayer;
    private String pressedKey;

    private record Hit(String key, int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    public JayverTitleScreen() {
        super(Component.literal("Jayver Client"));
    }

    @Override
    protected void init() {
        super.init();
        if (minecraft == null) {
            return;
        }
        JayverBackgrounds.ensureDiscovered(minecraft.getResourceManager());
        syncAnimatedPlayer();
    }

    private void syncAnimatedPlayer() {
        if (minecraft == null) {
            return;
        }
        boolean wantAnim = JayverBackgrounds.wantsAnimated(minecraft);
        if (wantAnim && jvfPlayer == null) {
            jvfPlayer = JvfBackgroundPlayer.open(
                    minecraft.getResourceManager(),
                    minecraft.getTextureManager(),
                    JayverBackgrounds.ANIMATED_JVF,
                    JayverBackgrounds.ANIMATED_TEX);
        } else if (!wantAnim && jvfPlayer != null) {
            jvfPlayer.close();
            jvfPlayer = null;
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

    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        syncAnimatedPlayer();
        boolean drew = false;
        if (jvfPlayer != null) {
            boolean focused = minecraft == null || minecraft.isWindowActive();
            jvfPlayer.setPaused(!focused);
            Identifier frameTex = jvfPlayer.updateAndGetTexture();
            if (frameTex != null) {
                JayverBackgrounds.drawCover(context, frameTex, jvfPlayer.width(), jvfPlayer.height(), width, height);
            } else {
                context.fill(0, 0, width, height, 0xFF06070A);
            }
            drew = true;
        }
        if (!drew && minecraft != null) {
            Identifier staticTex = JayverBackgrounds.activeStaticTexture(minecraft);
            int[] sz = JayverBackgrounds.textureSize(minecraft, staticTex);
            JayverBackgrounds.drawCover(context, staticTex, sz[0], sz[1], width, height);
            drew = true;
        }
        if (!drew) {
            extractPanorama(context, delta);
        }

        // Advance stratum so Minecraft's native GPU blur softens the background itself.
        context.nextStratum();
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || state.config().client.titleBackgroundBlur) {
            extractBlurredBackground(context);
        }
        JayverBackgrounds.drawVignetteAndScrim(context, width, height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        hits.clear();
        long nowNs = System.nanoTime();
        super.extractRenderState(context, mouseX, mouseY, delta);

        boolean ultraTight = height < 210;
        boolean tight = height < 280;
        int margin = ultraTight ? 6 : Math.max(8, Math.min(14, width / 56));
        int corner = ultraTight ? 18 : 20;
        int cornerGap = 4;

        drawTopBar(context, mouseX, mouseY, nowNs, margin, corner, cornerGap);

        int pillH = ultraTight ? 18 : 21;
        int pillGap = ultraTight ? 3 : 5;
        int stackW = Math.min(176, Math.max(140, width - 24));
        int halfGap = ultraTight ? 3 : 5;
        int halfW = (stackW - halfGap) / 2;

        int logoSize = ultraTight ? 16 : (tight ? 18 : 22);
        int brandTextGap = ultraTight ? 5 : 7;
        float wordScale = ultraTight ? 1.05F : (tight ? 1.18F : 1.32F);
        int heroH = Math.max(logoSize, Math.round(9 * wordScale));
        int heroToStack = ultraTight ? 8 : (tight ? 12 : 18);
        int stackH = pillH * 3 + pillGap * 2;
        int groupH = heroH + heroToStack + stackH;

        int quitH = ultraTight ? 17 : 20;
        int bottomCaptionH = 10;
        int topLimit = margin + corner + (ultraTight ? 4 : 10);
        int bottomLimit = height - margin - quitH - bottomCaptionH - (ultraTight ? 6 : 10);
        int groupTop = Math.max(topLimit, Math.min(bottomLimit - groupH, (height - groupH) / 2 - 4));

        drawBrandHero(context, groupTop, logoSize, brandTextGap, wordScale);
        drawMenuStack(context, groupTop + heroH + heroToStack, stackW, halfW, halfGap, pillH, pillGap,
                mouseX, mouseY, nowNs);
        drawFooter(context, margin, quitH, ultraTight, mouseX, mouseY, nowNs);
    }

    private void drawTopBar(GuiGraphicsExtractor context, int mouseX, int mouseY, long nowNs,
                            int margin, int corner, int gap) {
        int y = margin;
        iconSquare(context, "top:mods", JayverFx.ICON_GRID, margin, y, corner, mouseX, mouseY, nowNs,
                () -> minecraft.gui.setScreen(new JayverOverlayScreen()));
        iconSquare(context, "top:hud", JayverFx.ICON_DASHBOARD, margin + corner + gap, y, corner,
                mouseX, mouseY, nowNs,
                () -> minecraft.gui.setScreen(new JayverHudEditorScreen(this)));

        int settingsX = width - margin - corner;
        int langX = settingsX - gap - corner;

        iconSquare(context, "top:settings", JayverFx.ICON_TUNE, settingsX, y, corner,
                mouseX, mouseY, nowNs,
                () -> minecraft.gui.setScreen(new JayverSettingsScreen(this)));
        iconSquare(context, "top:lang", JayverFx.ICON_PUBLIC, langX, y, corner,
                mouseX, mouseY, nowNs,
                () -> minecraft.gui.setScreen(new LanguageSelectScreen(this, minecraft.options,
                        minecraft.getLanguageManager())));

        String rawUser = minecraft.getUser().getName();
        String user = rawUser == null || rawUser.isBlank() ? "Player" : rawUser;
        int leftEnd = margin + (corner + gap) * 2 + 8;
        int maxPillW = Math.max(52, langX - gap - leftEnd);
        int headSize = corner >= 20 ? 12 : 10;
        int padL = 5;
        int headGap = 5;
        int padR = 7;
        int maxTextW = Math.max(16, maxPillW - padL - headSize - headGap - padR);
        String shownUser = trimUi(user, maxTextW);
        int pillW = padL + headSize + headGap + Theme.uiWidth(shownUser) + padR;
        int pillX = langX - gap - pillW;

        boolean pillHover = inside(mouseX, mouseY, pillX, y, pillW, corner);
        float ht = motion.hover("top:account", pillHover, nowNs);
        float pt = motion.press("top:account", "top:account".equals(pressedKey), nowNs);
        JayverFx.tactileButton(context, pillX, y, pillW, corner, 5.5f, ht, pt);
        PlayerAvatarCache.draw(context, minecraft, pillX + padL, y + (corner - headSize) / 2, headSize);
        int nameColor = Ease.lerpColor(ACCOUNT_TEXT, BTN_TEXT_HOVER, ht);
        Theme.ui(context, shownUser, pillX + padL + headSize + headGap, y + (corner - 8) / 2, nameColor);
    }

    private void drawBrandHero(GuiGraphicsExtractor context, int topY, int logoSize, int gap, float wordScale) {
        String word = "JAYVER CLIENT";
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

    private void drawMenuStack(GuiGraphicsExtractor context, int startY, int stackW, int halfW, int halfGap,
                               int pillH, int pillGap, int mouseX, int mouseY, long nowNs) {
        int x = (width - stackW) / 2;
        int y = startY;

        menuButton(context, "btn:sp", JayverFx.ICON_PERSON, "Singleplayer", x, y, stackW, pillH,
                mouseX, mouseY, nowNs, () -> minecraft.gui.setScreen(new SelectWorldScreen(this)));

        y += pillH + pillGap;
        menuButton(context, "btn:mp", JayverFx.ICON_GROUP, "Multiplayer", x, y, stackW, pillH,
                mouseX, mouseY, nowNs, () -> minecraft.gui.setScreen(new JoinMultiplayerScreen(this)));

        y += pillH + pillGap;
        menuButton(context, "btn:opt", JayverFx.ICON_SETTINGS, "Options", x, y, halfW, pillH,
                mouseX, mouseY, nowNs, () -> minecraft.gui.setScreen(new OptionsScreen(this, minecraft.options)));

        if (isOfflineSession()) {
            menuButton(context, "btn:mods", JayverFx.ICON_GRID, "Modules", x + halfW + halfGap, y, halfW, pillH,
                    mouseX, mouseY, nowNs, () -> minecraft.gui.setScreen(new JayverOverlayScreen()));
        } else {
            menuButton(context, "btn:realms", JayverFx.ICON_CROWN, "Realms", x + halfW + halfGap, y, halfW, pillH,
                    mouseX, mouseY, nowNs, () -> minecraft.gui.setScreen(new RealmsMainScreen(this)));
        }
    }

    private void drawFooter(GuiGraphicsExtractor context, int margin, int quitH, boolean ultraTight,
                            int mouseX, int mouseY, long nowNs) {
        String caption = "Jayver Client " + JayverClientState.CLIENT_VERSION + " \u00b7 Fabric " + JayverClientState.MC_VERSION;
        float capScale = ultraTight ? 0.72F : 0.78F;
        int capW = Math.round(Theme.uiWidth(caption) * capScale);
        int capY = height - margin - 6;

        int quitW = ultraTight ? 78 : 88;
        int quitX = (width - quitW) / 2;
        int quitY = capY - quitH - (ultraTight ? 4 : 6);
        boolean hover = inside(mouseX, mouseY, quitX, quitY, quitW, quitH);
        float ht = motion.hover("btn:quit", hover, nowNs);
        float pt = motion.press("btn:quit", "btn:quit".equals(pressedKey), nowNs);
        JayverFx.tactileButton(context, quitX, quitY, quitW, quitH, 5.5f, ht, pt);

        int iconW = 10;
        int labelGap = 4;
        String label = "Quit Game";
        int contentW = iconW + labelGap + Theme.uiWidth(label);
        int contentX = quitX + (quitW - contentW) / 2;
        JayverFx.icon(context, JayverFx.ICON_POWER, contentX, quitY + (quitH - 8) / 2,
                Ease.lerpColor(ICON_IDLE, ICON_HOVER, ht));
        Theme.ui(context, label, contentX + iconW + labelGap, quitY + (quitH - 8) / 2,
                Ease.lerpColor(QUIT_IDLE, BTN_TEXT_HOVER, ht));
        hits.add(new Hit("btn:quit", quitX, quitY, quitW, quitH, () -> minecraft.stop()));

        var matrices = context.pose();
        matrices.pushMatrix();
        matrices.translate((width - capW) / 2.0F, (float) capY);
        matrices.scale(capScale, capScale);
        Theme.ui(context, caption, 0, 0, CAPTION);
        matrices.popMatrix();
    }

    private void menuButton(GuiGraphicsExtractor context, String key, String iconGlyph, String label,
                            int x, int y, int w, int h, int mouseX, int mouseY, long nowNs, Runnable action) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        float ht = motion.hover(key, hover, nowNs);
        float pt = motion.press(key, key.equals(pressedKey), nowNs);
        JayverFx.tactileButton(context, x, y, w, h, 5.5f, ht, pt);

        int iconW = 10;
        int gap = 5;
        int lw = Theme.uiSemiWidth(label);
        int startX = x + (w - (iconW + gap + lw)) / 2;
        int ty = y + (h - 8) / 2;
        JayverFx.icon(context, iconGlyph, startX, ty, Ease.lerpColor(ICON_IDLE, ICON_HOVER, ht));
        Theme.uiSemi(context, label, startX + iconW + gap, ty, Ease.lerpColor(BTN_TEXT, BTN_TEXT_HOVER, ht));
        hits.add(new Hit(key, x, y, w, h, action));
    }

    private void iconSquare(GuiGraphicsExtractor context, String key, String iconGlyph,
                            int x, int y, int size, int mouseX, int mouseY, long nowNs, Runnable action) {
        boolean hover = inside(mouseX, mouseY, x, y, size, size);
        float ht = motion.hover(key, hover, nowNs);
        float pt = motion.press(key, key.equals(pressedKey), nowNs);
        JayverFx.tactileButton(context, x, y, size, size, 5.5f, ht, pt);
        JayverFx.iconCentered(context, iconGlyph, x, y, size, size, Ease.lerpColor(ICON_IDLE, ICON_HOVER, ht));
        hits.add(new Hit(key, x, y, size, size, action));
    }

    private boolean isOfflineSession() {
        if (minecraft == null || minecraft.getUser() == null) {
            return true;
        }
        String token = minecraft.getUser().getAccessToken();
        return token == null || token.isBlank() || token.length() < 16
                || "0".equals(token) || "null".equalsIgnoreCase(token) || "offline".equalsIgnoreCase(token);
    }

    private static String trimUi(String text, int maxW) {
        if (Theme.uiWidth(text) <= maxW) {
            return text;
        }
        String out = text;
        while (out.length() > 1 && Theme.uiWidth(out + "\u2026") > maxW) {
            out = out.substring(0, out.length() - 1);
        }
        return out + "\u2026";
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (hit.contains(event.x(), event.y())) {
                pressedKey = hit.key();
                hit.action().run();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        pressedKey = null;
        return super.mouseReleased(event);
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
