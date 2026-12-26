package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.screen.JayverOverlayScreen;
import dev.jayver.client.fabric26.ui.JayverFx;
import dev.jayver.client.fabric26.ui.JayverLogoCache;
import dev.jayver.client.fabric26.ui.JayverText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a sleek clickable Jayver Client watermark in the bottom-right corner
 * of {@link JoinMultiplayerScreen}, stacked cleanly as logo mark above
 * {@code JAYVER CLIENT}, hiding automatically if it would collide with the
 * centered {@code Refresh} / {@code Back} footer row.
 */
@Mixin(JoinMultiplayerScreen.class)
public abstract class JoinMultiplayerScreenMixin extends Screen {

    protected JoinMultiplayerScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"), require = 0)
    private void jayver$addMultiplayerWatermark(CallbackInfo ci) {
        this.addRenderableWidget(new JayverWatermarkWidget(this));
    }

    @Unique
    private static final class JayverWatermarkWidget extends AbstractWidget {
        private static final String LABEL = "JAYVER CLIENT";
        private static final float MARK_SIZE = 18.0f;
        private static final float LABEL_SIZE = 6.5f;
        private static final float GAP = 3.5f;
        private static final int MARGIN = 16;
        private static final int FOOTER_HALF_WIDTH = 154; // 4 * 74 + 3 * 4 = 308 -> half = 154

        private final Screen owner;
        private int cachedW = -1;
        private int cachedH = -1;
        private float cachedScale = -1.0f;
        private float cachedLabelW = 54.0f;
        private float hoverAnim;
        private long lastNs;

        JayverWatermarkWidget(Screen owner) {
            super(0, 0, 1, 1, Component.literal("Jayver Client"));
            this.owner = owner;
            updateLayout(Math.max(1.0f, JayverFx.guiScale()));
        }

        private void updateLayout(float scale) {
            if (owner.width == cachedW && owner.height == cachedH && Math.abs(scale - cachedScale) < 0.001f) {
                return;
            }
            cachedW = owner.width;
            cachedH = owner.height;
            cachedScale = scale;
            float labelW = JayverText.width(JayverText.BOLD, LABEL, LABEL_SIZE, scale);
            cachedLabelW = labelW > 1.0f ? labelW : 54.0f;
            int w = Math.max((int) Math.ceil(MARK_SIZE), (int) Math.ceil(cachedLabelW)) + 4;
            int h = (int) Math.ceil(MARK_SIZE + GAP + LABEL_SIZE + 2.0f);
            int x = owner.width - MARGIN - w;
            int y = owner.height - MARGIN - h;
            int footerRight = owner.width / 2 + FOOTER_HALF_WIDTH;
            boolean fits = x > footerRight + 10 && y > 40;
            this.visible = fits;
            this.active = fits;
            this.setPosition(x, y);
            this.setWidth(w);
            this.setHeight(h);
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            float scale = Math.max(1.0f, JayverFx.guiScale());
            updateLayout(scale);
            if (!this.visible) {
                return;
            }
            long now = System.nanoTime();
            float dt = lastNs == 0L ? (1.0f / 60.0f) : Math.min(0.05f, (now - lastNs) * 1.0e-9f);
            lastNs = now;

            boolean hovered = this.isHovered();
            float target = hovered ? 1.0f : 0.0f;
            hoverAnim += (target - hoverAnim) * (1.0f - (float) Math.exp(-dt / 0.065));

            float lift = -1.5f * hoverAnim;
            int alpha = Math.round(145.0f + 110.0f * hoverAnim);
            int color = (alpha << 24) | 0x00F4F6FA;

            JayverText.beginScale(scale);
            try {
                float markX = getX() + (getWidth() - MARK_SIZE) * 0.5f;
                float markY = getY() + lift;
                JayverLogoCache.drawMark(graphics, markX, markY, MARK_SIZE, color);

                float labelX = getX() + (getWidth() - cachedLabelW) * 0.5f;
                float baselineY = markY + MARK_SIZE + GAP + LABEL_SIZE * 0.78f;
                JayverText.draw(graphics, JayverText.BOLD, LABEL, labelX, baselineY, LABEL_SIZE, color);
            } finally {
                JayverText.endScale();
            }
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            if (!this.active || !this.visible) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc != null) {
                playButtonClickSound(mc.getSoundManager());
                mc.gui.setScreen(new JayverOverlayScreen(JayverOverlayScreen.Section.MODS, owner));
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }
}
