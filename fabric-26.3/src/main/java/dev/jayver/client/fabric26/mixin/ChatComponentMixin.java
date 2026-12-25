package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Chat QoL (MC 26.3): optional compact timestamps {@code [HH:mm]} and
 * consecutive duplicate message tagging {@code [xN]}.
 */
@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {

    @ModifyVariable(method = "addMessage", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private Component jayver$formatChat(Component original) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || original == null) {
            return original;
        }
        String plain = original.getString();
        state.autoGgModule().onChatMessage(plain);
        if (!state.chatTabQolModule().isEnabled()) {
            return original;
        }
        var mod = state.chatTabQolModule();
        boolean addTime = mod.chatTimestamps();
        boolean stack = mod.stackDuplicates();
        if (!addTime && !stack) {
            return original;
        }
        var out = Component.empty();
        if (addTime) {
            out.append(Component.literal("\u00a78" + mod.timestampPrefix() + "\u00a7r"));
        }
        out.append(original);
        if (stack) {
            int count = mod.recordMessage(plain);
            if (count > 1) {
                out.append(Component.literal(" \u00a77[x" + count + "]"));
            }
        }
        return out;
    }
}
