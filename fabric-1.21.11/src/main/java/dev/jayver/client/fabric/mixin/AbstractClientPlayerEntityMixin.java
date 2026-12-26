package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dynamic FOV Control (Yarn 1.21.11).
 */
@Mixin(AbstractClientPlayerEntity.class)
public abstract class AbstractClientPlayerEntityMixin {

    @Inject(method = "getFovMultiplier", at = @At("RETURN"), cancellable = true, require = 0)
    private void jayver$dynamicFov(boolean firstPerson, float effectScale, CallbackInfoReturnable<Float> cir) {
        JayverClientState state = JayverClientMod.state();
        if (state == null || !state.dynamicFovModule().isEnabled()) {
            return;
        }
        AbstractClientPlayerEntity self = (AbstractClientPlayerEntity) (Object) this;
        boolean sprinting = self.isSprinting();
        boolean hasSpeed = self.hasStatusEffect(StatusEffects.SPEED);
        boolean usingBow = self.isUsingItem()
                && (self.getActiveItem().getItem() instanceof BowItem
                || self.getActiveItem().getItem() instanceof CrossbowItem);
        boolean flying = self.getAbilities().flying;
        cir.setReturnValue(state.dynamicFovModule().filterModifier(
                cir.getReturnValueF(), sprinting, hasSpeed, usingBow, flying));
    }
}
