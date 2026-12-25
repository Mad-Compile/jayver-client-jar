package dev.jayver.client.fabric26.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.modules.ScreenshotPlusModule;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.util.function.Consumer;

/**
 * Screenshot Plus (MC 26.3): shows a clean non-intrusive toast and optionally
 * copies the captured screenshot to the system clipboard on a daemon thread.
 */
@Mixin(Screenshot.class)
public abstract class ScreenshotMixin {

    @org.spongepowered.asm.mixin.injection.ModifyVariable(
            method = "grab(Ljava/io/File;Ljava/lang/String;Lcom/mojang/blaze3d/pipeline/RenderTarget;ILjava/util/function/Consumer;)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private static String jayver$cleanScreenshotName(String name) {
        if (name != null) {
            return name;
        }
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && state.screenshotPlusModule().cleanFilename()) {
            return state.screenshotPlusModule().formatFilename();
        }
        return null;
    }

    @Inject(method = "grab(Ljava/io/File;Ljava/lang/String;Lcom/mojang/blaze3d/pipeline/RenderTarget;ILjava/util/function/Consumer;)V",
            at = @At("HEAD"), require = 0)
    private static void jayver$screenshotPlus(File gameDirectory, String name, RenderTarget target,
                                              int downscaleFactor, Consumer<Component> callback,
                                              CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        ScreenshotPlusModule mod = state.screenshotPlusModule();
        if (!mod.isEnabled()) {
            return;
        }
        if (mod.cleanToast()) {
            state.showNotice(mod.copyToClipboard()
                    ? "Screenshot saved & copied"
                    : "Screenshot saved");
        }
        if (mod.copyToClipboard() && gameDirectory != null && name != null && !name.isBlank()) {
            File dir = new File(gameDirectory, "screenshots");
            mod.copyFileAsync(new File(dir, name));
        }
    }
}
