package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.AtmosphericFogModifier;
import net.minecraft.client.render.fog.FogData;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pushes atmospheric/terrain haze out when {@code disableTerrainFog} is
 * enabled. Never touches Blindness, Darkness, Water, Lava, or Powder Snow fog.
 */
@Mixin(AtmosphericFogModifier.class)
public abstract class AtmosphericFogModifierMixin {

    private static final float NO_FOG_DISTANCE = 1_000_000.0F;

    @Inject(method = "applyStartEndModifier", at = @At("TAIL"), require = 0)
    private void jayver$disableTerrainFog(FogData data, Camera camera, ClientWorld world,
                                          float viewDistance, RenderTickCounter tickCounter, CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        if (state == null || !state.config().client.disableTerrainFog) {
            return;
        }
        if (camera != null && camera.getFocusedEntity() instanceof LivingEntity living) {
            if (living.hasStatusEffect(StatusEffects.BLINDNESS) || living.hasStatusEffect(StatusEffects.DARKNESS)) {
                return;
            }
        }
        data.environmentalStart = NO_FOG_DISTANCE;
        data.environmentalEnd = NO_FOG_DISTANCE;
        data.renderDistanceStart = NO_FOG_DISTANCE;
        data.renderDistanceEnd = NO_FOG_DISTANCE;
    }
}
