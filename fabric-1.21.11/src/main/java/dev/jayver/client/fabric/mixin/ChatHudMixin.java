package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Chat QoL (Yarn 1.21.11): optional compact timestamps {@code [HH:mm]} and
 * consecutive duplicate message tagging {@code [xN]}.
 */
@Mixin(ChatHud.class)
public abstract class ChatHudMixin {

    @ModifyVariable(
            method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0,
            require = 0
    )
    private Text jayver$formatChat(Text original) {
        JayverClientState state = JayverClientMod.state();
        if (state == null || original == null || !state.chatTabQolModule().isEnabled()) {
            return original;
        }
        var mod = state.chatTabQolModule();
        boolean addTime = mod.chatTimestamps();
        boolean stack = mod.stackDuplicates();
        if (!addTime && !stack) {
            return original;
        }
        String plain = original.getString();
        var out = Text.empty();
        if (addTime) {
            out.append(Text.literal("\u00a78" + mod.timestampPrefix() + "\u00a7r"));
        }
        out.append(original);
        if (stack) {
            int count = mod.recordMessage(plain);
            if (count > 1) {
                out.append(Text.literal(" \u00a77[x" + count + "]"));
            }
        }
        return out;
    }
}
