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
        state.renderHud(graphics, client);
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
        if (state != null && state.visualClarityModule().hideNauseaPortal()) {
            ci.cancel();
        }
    }

    @Inject(method = "extractConfusionOverlay", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$hideConfusion(GuiGraphicsExtractor g, float strength, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && state.visualClarityModule().hideNauseaPortal()) {
            ci.cancel();
        }
    }

    @Inject(method = "extractTextureOverlay", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$hidePumpkin(GuiGraphicsExtractor g, Identifier texture, float alpha, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && state.visualClarityModule().hidePumpkin()
                && texture != null && texture.getPath().contains("pumpkinblur")) {
            ci.cancel();
        }
    }
}
