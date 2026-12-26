package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.EntityEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Triggers the Combat Indicators totem pop flash when the local player pops a
 * Totem of Undying ({@link EntityEvent#PROTECTED_FROM_DEATH}, event id 35).
 */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {

    @Shadow
    private ClientLevel level;

    @Inject(method = "handleEntityEvent", at = @At("TAIL"), require = 0)
    private void jayver$onEntityEvent(ClientboundEntityEventPacket packet, CallbackInfo ci) {
        if (packet == null || this.level == null || packet.getEventId() != EntityEvent.PROTECTED_FROM_DEATH) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) {
            return;
        }
        if (packet.getEntity(this.level) == mc.player) {
            JayverClientState state = JayverClient26Mod.state();
            if (state != null) {
                state.bowIndicatorModule().triggerTotemFlash();
            }
        }
    }
}
