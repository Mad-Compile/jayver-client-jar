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
 * Re-applies the freelook orbit rotation after every vanilla {@code setRotation}
 * inside {@code Camera#update} — i.e. <em>before</em> the third-person
 * {@code moveBy} offsets the camera along its rotation planes. The camera
 * therefore orbits around the player instead of spinning in place at the
 * player's eyes.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/Camera;setRotation(FF)V",
            shift = At.Shift.AFTER))
    private void jayver$freelookRotation(World area, Entity focusedEntity, boolean thirdPerson,
                                         boolean inverseView, float tickProgress, CallbackInfo ci) {
        if (!FreelookState.active()) {
            return;
        }
        setRotation(FreelookState.yaw(), FreelookState.pitch());
    }
}
