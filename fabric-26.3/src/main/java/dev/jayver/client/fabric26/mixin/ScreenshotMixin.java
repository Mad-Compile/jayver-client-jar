package dev.jayver.client.fabric26.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.modules.ScreenshotPlusModule;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.util.function.Consumer;

/**
 * Screenshot Plus (MC 26.3): collision-safe filenames, clean toast, and exact
 * post-{@code writeToFile} clipboard copy (works whether {@code cleanFilename}
 * is enabled or disabled).
 */
@Mixin(Screenshot.class)
public abstract class ScreenshotMixin {

    @ModifyVariable(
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
    private static void jayver$screenshotToast(File gameDirectory, String name, RenderTarget target,
                                               int downscaleFactor, Consumer<Component> callback,
                                               CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        ScreenshotPlusModule mod = state.screenshotPlusModule();
        if (mod.isEnabled() && mod.cleanToast()) {
            state.showNotice(mod.copyToClipboard()
                    ? "Screenshot saved & copied"
                    : "Screenshot saved");
        }
    }

    @Inject(method = "lambda$grab$3",
            at = @At(value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/platform/NativeImage;writeToFile(Ljava/io/File;)V",
                    shift = At.Shift.AFTER),
            require = 0)
    private static void jayver$copyWrittenScreenshot(NativeImage image, File file,
                                                     Consumer<Component> callback, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || file == null) {
            return;
        }
        ScreenshotPlusModule mod = state.screenshotPlusModule();
        if (mod.copyToClipboard()) {
            mod.copyFileAsync(file);
        }
    }
}
