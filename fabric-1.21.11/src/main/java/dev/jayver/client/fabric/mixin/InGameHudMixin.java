package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * In-game HUD hook (Yarn 1.21.11): telemetry sampling, Jayver HUD rendering,
 * Custom Crosshair (preserving vanilla attack cooldown bar), and Visual Clarity
 * clutter toggles (preserving Blindness/Darkness fog).
 */
@Mixin(InGameHud.class)
public abstract class InGameHudMixin {

    @Inject(method = "render", at = @At("HEAD"))
    private void jayver$sampleFrame(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        if (state != null) {
            state.frameTick();
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void jayver$renderWidgets(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        if (state == null) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden) {
            return;
        }
        state.renderHud(context, client);
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$customCrosshair(DrawContext g, RenderTickCounter tickCounter, CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        if (state == null || !state.customCrosshairModule().isEnabled()) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.currentScreen != null || !client.options.getPerspective().isFirstPerson()) {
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
                && client.crosshairTarget instanceof EntityHitResult ehr
                && ehr.getEntity() instanceof LivingEntity living
                && !living.isInvisible()) {
            color = s.getColor("targetColor");
        }

        int cx = g.getScaledWindowWidth() / 2;
        int cy = g.getScaledWindowHeight() / 2;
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
            default -> {
                drawRect(g, cx - gap - size, cy - half, size, thick, color, outline);
                drawRect(g, cx + gap + 1, cy - half, size, thick, color, outline);
                drawRect(g, cx - half, cy - gap - size, thick, size, color, outline);
                drawRect(g, cx - half, cy + gap + 1, thick, size, color, outline);
            }
        }

        float strength = client.player.getAttackCooldownProgress(0.0f);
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

    private static void drawRect(DrawContext g, int x, int y, int w, int h, int color, boolean outline) {
        if (outline) {
            g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xCC000000);
        }
        g.fill(x, y, x + w, y + h, color);
    }

    @Inject(method = "renderVignetteOverlay", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$hideVignette(DrawContext g, Entity entity, CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        if (state != null && state.visualClarityModule().hideVignette()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderPortalOverlay", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$hidePortal(DrawContext g, float alpha, CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        if (state != null && state.visualClarityModule().hideNauseaPortal()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderNauseaOverlay", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$hideNausea(DrawContext g, float strength, CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        if (state != null && state.visualClarityModule().hideNauseaPortal()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderOverlay", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$hidePumpkin(DrawContext g, Identifier texture, float alpha, CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        if (state != null && state.visualClarityModule().hidePumpkin()
                && texture != null && texture.getPath().contains("pumpkinblur")) {
            ci.cancel();
        }
    }
}
