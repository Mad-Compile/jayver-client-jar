package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.modules.JayverNametagsModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hit Color (MC 26.3) and own nametag visibility toggles for third-person F5
 * and open-menu views (inventory preview nametag is drawn cleanly by
 * {@link InventoryScreenMixin}).
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<T extends LivingEntity, S extends LivingEntityRenderState> {

    @Inject(method = "getModelTint", at = @At("RETURN"), cancellable = true, require = 0)
    private void jayver$hitColor(S state, CallbackInfoReturnable<Integer> cir) {
        JayverClientState jstate = JayverClient26Mod.state();
        if (jstate == null || !jstate.hitColorModule().isEnabled() || !state.hasRedOverlay) {
            return;
        }
        cir.setReturnValue(jstate.hitColorModule().tintArgb());
    }

    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$ownNametag(T entity, double distanceToCameraSq, CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || entity != mc.player) {
            return;
        }
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        JayverNametagsModule mod = state.nametagsModule();
        if (mod == null || !mod.isEnabled() || !mod.ownNametag()) {
            return;
        }
        if (mc.gui == null || mc.gui.hud == null || mc.gui.hud.isHidden() || entity.isInvisibleTo(mc.player)) {
            cir.setReturnValue(false);
            return;
        }
        var activeScreen = mc.gui.screen();
        if (activeScreen instanceof InventoryScreen) {
            // InventoryScreenMixin draws the unclipped 2D nametag above the preview model.
            cir.setReturnValue(false);
            return;
        }
        if (activeScreen != null) {
            cir.setReturnValue(mod.ownMenus());
            return;
        }
        if (mc.options.getCameraType().isFirstPerson()) {
            cir.setReturnValue(false);
            return;
        }
        cir.setReturnValue(mod.ownThirdPerson());
    }
}
