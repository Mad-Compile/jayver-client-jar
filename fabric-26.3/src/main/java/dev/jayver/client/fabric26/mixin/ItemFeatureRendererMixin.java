package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.perf.RenderPerfState;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Strips expensive enchantment glint passes on distant world items and entities
 * while always preserving first-person and GUI item glints.
 */
@Mixin(ItemFeatureRenderer.class)
public abstract class ItemFeatureRendererMixin {

    @ModifyVariable(method = "prepareMainSubmit", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private ItemFeatureRenderer.Submit jayver$cullDistantGlint(ItemFeatureRenderer.Submit submit) {
        if (submit == null || submit.foilType() == ItemStackRenderState.FoilType.NONE) {
            return submit;
        }
        ItemDisplayContext ctx = submit.displayContext();
        if (ctx == ItemDisplayContext.GUI
                || ctx == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || ctx == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND) {
            return submit;
        }
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return submit;
        }
        RenderPerfState perf = state.perf();
        if (!perf.distantGlintCull || submit.distanceToCameraSq() <= perf.maxGlintDistSq) {
            return submit;
        }
        return new ItemFeatureRenderer.Submit(
                submit.pose(),
                submit.displayContext(),
                submit.lightCoords(),
                submit.overlayCoords(),
                submit.outlineColor(),
                submit.tintLayers(),
                submit.quads(),
                ItemStackRenderState.FoilType.NONE
        );
    }
}
