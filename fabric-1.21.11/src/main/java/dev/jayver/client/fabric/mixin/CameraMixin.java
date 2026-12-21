package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.freelook.FreelookState;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies the freelook orbit rotation after vanilla has updated the camera
 * from the player, so the camera orbits independently while the player stays
 * still.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("RETURN"))
    private void jayver$freelookRotation(World area, Entity focusedEntity, boolean thirdPerson,
                                         boolean inverseView, float tickProgress, CallbackInfo ci) {
        if (!FreelookState.active()) {
            return;
        }
        setRotation(FreelookState.yaw(), FreelookState.pitch());
    }
}
