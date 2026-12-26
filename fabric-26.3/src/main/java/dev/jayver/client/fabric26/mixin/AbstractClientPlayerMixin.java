package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dynamic FOV Control (MC 26.3).
 */
@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {

    @Inject(method = "getFieldOfViewModifier", at = @At("RETURN"), cancellable = true, require = 0)
    private void jayver$dynamicFov(boolean firstPerson, float effectScale, CallbackInfoReturnable<Float> cir) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || !state.dynamicFovModule().isEnabled()) {
            return;
        }
        AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
        boolean sprinting = self.isSprinting();
        boolean hasSpeed = self.hasEffect(MobEffects.SPEED);
        boolean usingBow = self.isUsingItem()
                && (self.getUseItem().getItem() instanceof BowItem || self.getUseItem().getItem() instanceof CrossbowItem);
        boolean flying = self.getAbilities().flying;
        cir.setReturnValue(state.dynamicFovModule().filterModifier(
                cir.getReturnValueF(), sprinting, hasSpeed, usingBow, flying));
    }
}
