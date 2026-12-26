package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * In-game HUD hook (MC 26.3): telemetry sampling, Jayver HUD rendering,
 * Custom Crosshair (preserving vanilla attack cooldown bar), and Visual Clarity
 * clutter toggles (preserving Blindness/Darkness fog).
 */
@Mixin(Hud.class)
public abstract class HudMixin {

    @Shadow
    public abstract boolean isHidden();

    @Inject(method = "extractRenderState", at = @At("HEAD"), require = 0)
    private void jayver$sampleFrame(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null) {
            state.frameTick();
        }
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"), require = 0)
    private void jayver$renderWidgets(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || this.isHidden()) {
            return;
        }
        jayver$renderScreenOverlays(graphics, client, state);
        state.renderHud(graphics, client);
    }

    @org.spongepowered.asm.mixin.Unique
    private static long jayver$lastBlurNanos;

    @org.spongepowered.asm.mixin.Unique
    private static void jayver$renderScreenOverlays(GuiGraphicsExtractor g, Minecraft client, JayverClientState state) {
        if (client.gui.screen() != null) {
            jayver$lastBlurNanos = 0L;
            return;
        }
        int sw = g.guiWidth();
        int sh = g.guiHeight();

        // Low Health Vignette
        var dmg = state.damageVignetteModule();
        if (dmg.isEnabled() && client.player != null) {
            float hp = client.player.getHealth();
            int thresh = dmg.thresholdHp();
            if (hp > 0.0f && hp <= thresh) {
                float severity = 1.0f - (hp / Math.max(1.0f, thresh));
                float pulseMul = dmg.pulse()
                        ? 0.65f + 0.35f * (float) Math.sin(System.currentTimeMillis() / 220.0)
                        : 1.0f;
                int alpha = Math.min(180, Math.round(severity * dmg.intensity() * pulseMul * 165.0f));
                if (alpha > 2) {
                    int col = (alpha << 24) | dmg.colorRgb();
                    int thick = Math.max(12, Math.min(sw, sh) / 10);
                    g.fill(0, 0, sw, thick, col);
                    g.fill(0, sh - thick, sw, sh, col);
                    g.fill(0, thick, thick, sh - thick, col);
                    g.fill(sw - thick, thick, sw, sh - thick, col);
                }
            }
        }

        // Totem Pop Flash
        var bow = state.bowIndicatorModule();
        float totemAlpha = bow.totemFlashAlpha();
        if (totemAlpha > 0.01f) {
            int a = Math.round(totemAlpha * 90.0f);
            g.fill(0, 0, sw, sh, (a << 24) | 0xFCD34D);
        }

        // Motion Blur (Vulkan-safe velocity veil; real dt, auto-disabled under low FPS)
        var blur = state.motionBlurModule();
        if (blur.isEnabled() && client.player != null) {
            long nowNs = System.nanoTime();
            float dtSec = jayver$lastBlurNanos == 0L ? 0.016f : (nowNs - jayver$lastBlurNanos) * 1.0e-9f;
            jayver$lastBlurNanos = nowNs;
            if (dtSec < 0.001f) dtSec = 0.001f;
            if (dtSec > 0.1f) dtSec = 0.1f;

            double fps = state.telemetry().snapshot().fps();
            if (fps <= 0.0 || fps >= blur.minFps()) {
                float vel = blur.updateVelocity(client.player.getYRot(), client.player.getXRot(), dtSec);
                if (vel > 0.14f) {
                    int a = Math.min(64, (int) Math.round((vel - 0.14f) * blur.strength() * 92.0));
                    if (a > 1) {
                        int edge = Math.max(10, sw / 16);
                        int col = (a << 24) | 0x0A0C12;
                        g.fill(0, 0, edge, sh, col);
                        g.fill(sw - edge, 0, sw, sh, col);
                    }
                }
            }
        } else {
            jayver$lastBlurNanos = 0L;
            blur.reset();
        }

        // Combat Indicators near crosshair (bow charge bar + arrow count + shield cooldown)
        if (bow.isEnabled() && client.player != null && client.options.getCameraType().isFirstPerson()) {
            int cx = sw / 2;
            int cy = sh / 2;
            int accent = bow.accentColor();
            if (bow.bowChargeArc() && client.player.isUsingItem()
                    && client.player.getUseItem().is(net.minecraft.world.item.Items.BOW)) {
                int used = client.player.getTicksUsingItem();
                float charge = Math.min(1.0f, used / 20.0f);
                int bw = 24;
                int bx = cx - bw / 2;
                int by = cy + 16;
                g.fill(bx - 1, by - 1, bx + bw + 1, by + 3, 0xAA000000);
                int fw = Math.round(bw * charge);
                g.fill(bx, by, bx + fw, by + 2, charge >= 1.0f ? accent : 0xFFFACC15);
                if (bow.arrowCount()) {
                    String txt = state.hudRenderer().cachedArrowText();
                    var font = client.font;
                    g.text(font, txt, cx - font.width(txt) / 2, by + 5, 0xFFFFFFFF, true);
                }
            }
            float shieldPct = state.hudRenderer().cachedShieldCooldownPct();
            if (bow.shieldCooldown() && shieldPct > 0.0f) {
                int bw = 24;
                int bx = cx - bw / 2;
                int by = cy + 28;
                g.fill(bx - 1, by - 1, bx + bw + 1, by + 3, 0xAA000000);
                g.fill(bx, by, bx + Math.round(bw * (1.0f - shieldPct)), by + 2, 0xFFF87171);
            }
        }
    }

    @Inject(method = "extractCrosshair", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$customCrosshair(GuiGraphicsExtractor g, DeltaTracker deltaTracker, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || !state.customCrosshairModule().isEnabled()) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.gui.screen() != null || !client.options.getCameraType().isFirstPerson()) {
            return;
        }
        var s = state.customCrosshairModule().settings();
        String style = s.getString("style");
        int size = s.getInt("size");
        int thick = s.getInt("thickness");
        int gap = s.getInt("gap");
        boolean outline = s.getBoolean("outline");
        int color = s.getColor("color");

        if (s.getBoolean("targetHighlight")
                && client.hitResult instanceof EntityHitResult ehr
                && ehr.getEntity() instanceof LivingEntity living
                && !living.isInvisible()) {
            color = s.getColor("targetColor");
        }

        int cx = g.guiWidth() / 2;
        int cy = g.guiHeight() / 2;
        int half = thick / 2;

        switch (style) {
            case "Dot" -> drawRect(g, cx - half, cy - half, thick, thick, color, outline);
            case "T-Shape" -> {
                drawRect(g, cx - gap - size, cy - half, size, thick, color, outline);
                drawRect(g, cx + gap + 1, cy - half, size, thick, color, outline);
                drawRect(g, cx - half, cy + gap + 1, thick, size, color, outline);
            }
            case "Circle" -> {
                int r = Math.max(2, size + gap / 2);
                int steps = 16;
                for (int i = 0; i < steps; i++) {
                    double a = (Math.PI * 2.0 * i) / steps;
                    int px = cx + (int) Math.round(Math.cos(a) * r);
                    int py = cy + (int) Math.round(Math.sin(a) * r);
                    drawRect(g, px, py, thick, thick, color, outline);
                }
            }
            default -> { // Cross
                drawRect(g, cx - gap - size, cy - half, size, thick, color, outline);
                drawRect(g, cx + gap + 1, cy - half, size, thick, color, outline);
                drawRect(g, cx - half, cy - gap - size, thick, size, color, outline);
                drawRect(g, cx - half, cy + gap + 1, thick, size, color, outline);
            }
        }

        // Preserve vanilla crosshair attack cooldown indicator below crosshair.
        float strength = client.player.getAttackStrengthScale(0.0f);
        if (strength < 1.0f) {
            int bw = 16;
            int bx = cx - bw / 2;
            int by = cy + gap + size + 4;
            g.fill(bx, by, bx + bw, by + 2, 0x99000000);
            int fw = Math.round(bw * strength);
            if (fw > 0) {
                g.fill(bx, by, bx + fw, by + 2, 0xFFFFFFFF);
            }
        }

        ci.cancel();
    }

    private static void drawRect(GuiGraphicsExtractor g, int x, int y, int w, int h, int color, boolean outline) {
        if (outline) {
            g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xCC000000);
        }
        g.fill(x, y, x + w, y + h, color);
    }

    @Inject(method = "extractVignette", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$hideVignette(GuiGraphicsExtractor g, Entity entity, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && state.visualClarityModule().hideVignette()) {
            ci.cancel();
        }
    }

    @Inject(method = "extractPortalOverlay", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$hidePortal(GuiGraphicsExtractor g, float alpha, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && (state.visualClarityModule().hideNauseaPortal()
                || state.cleanScreenModule().hidePortalNausea())) {
            ci.cancel();
        }
    }

    @Inject(method = "extractConfusionOverlay", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$hideConfusion(GuiGraphicsExtractor g, float strength, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && (state.visualClarityModule().hideNauseaPortal()
                || state.cleanScreenModule().hidePortalNausea())) {
            ci.cancel();
        }
    }

    @Inject(method = "extractTextureOverlay", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$hidePumpkin(GuiGraphicsExtractor g, Identifier texture, float alpha, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && (state.visualClarityModule().hidePumpkin()
                || state.cleanScreenModule().hidePumpkin())
                && texture != null && texture.getPath().contains("pumpkinblur")) {
            ci.cancel();
        }
    }

    @Inject(method = "extractSpyglassOverlay", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$hideSpyglass(GuiGraphicsExtractor g, float scale, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && state.cleanScreenModule().hideSpyglass()) {
            ci.cancel();
        }
    }

    @org.spongepowered.asm.mixin.injection.Redirect(
            method = "displayScoreboardSidebar",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/scores/Objective;numberFormatOrDefault(Lnet/minecraft/network/chat/numbers/NumberFormat;)Lnet/minecraft/network/chat/numbers/NumberFormat;"),
            require = 0)
    private net.minecraft.network.chat.numbers.NumberFormat jayver$hideScoreboardNumbers(
            net.minecraft.world.scores.Objective objective,
            net.minecraft.network.chat.numbers.NumberFormat fallback) {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && state.cleanScreenModule().hideScoreboardNumbers()) {
            return net.minecraft.network.chat.numbers.BlankFormat.INSTANCE;
        }
        return objective.numberFormatOrDefault(fallback);
    }
}
