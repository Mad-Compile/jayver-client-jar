package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.screen.ServerPreviewWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a live debounced server preview row right below the Server Address field
 * on Add/Edit Server ({@link ManageServerScreen}), shifting lower controls down
 * cleanly to prevent overlap.
 */
@Mixin(ManageServerScreen.class)
public abstract class ManageServerScreenMixin extends Screen implements ServerPreviewWidget.Owner {

    @Unique private static final int JAYVER_PREVIEW_H = 38;
    @Unique private static final int JAYVER_PREVIEW_SHIFT = 44;

    @Shadow private EditBox nameEdit;
    @Shadow private EditBox ipEdit;

    @Unique private ServerPreviewWidget jayver$preview;
    @Unique private int jayver$appliedShift;

    protected ManageServerScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"), require = 0)
    private void jayver$shiftButtonsForPreview(CallbackInfo ci) {
        jayver$appliedShift = 0;
        if (this.ipEdit == null) {
            return;
        }
        if (jayver$preview == null) {
            jayver$preview = new ServerPreviewWidget();
        }
        int ipBottom = this.ipEdit.getY() + this.ipEdit.getHeight();
        int maxBottom = 0;
        for (GuiEventListener child : this.children()) {
            if (child instanceof AbstractWidget widget
                    && widget != this.nameEdit
                    && widget != this.ipEdit
                    && widget.getY() >= ipBottom) {
                int b = widget.getY() + widget.getHeight();
                if (b > maxBottom) {
                    maxBottom = b;
                }
            }
        }
        int shift = JAYVER_PREVIEW_SHIFT;
        if (maxBottom > 0 && maxBottom + shift > this.height - 4) {
            shift = Math.max(0, this.height - 4 - maxBottom);
        }
        jayver$appliedShift = shift;
        if (shift > 0) {
            for (GuiEventListener child : this.children()) {
                if (child instanceof AbstractWidget widget
                        && widget != this.nameEdit
                        && widget != this.ipEdit
                        && widget.getY() >= ipBottom) {
                    widget.setY(widget.getY() + shift);
                }
            }
        }
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"), require = 0)
    private void jayver$renderServerPreview(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                            float partialTick, CallbackInfo ci) {
        if (jayver$preview == null || this.ipEdit == null || jayver$appliedShift < JAYVER_PREVIEW_H + 4) {
            return;
        }
        int x = this.width / 2 - 100;
        int y = this.ipEdit.getY() + this.ipEdit.getHeight() + 6;
        String typedName = this.nameEdit != null ? this.nameEdit.getValue() : "";
        jayver$preview.render(graphics, this.font, x, y, 200, JAYVER_PREVIEW_H,
                mouseX, mouseY, typedName, this.ipEdit.getValue());
    }

    @Override
    public void jayver$closePreview() {
        if (jayver$preview != null) {
            jayver$preview.close();
            jayver$preview = null;
        }
    }
}
