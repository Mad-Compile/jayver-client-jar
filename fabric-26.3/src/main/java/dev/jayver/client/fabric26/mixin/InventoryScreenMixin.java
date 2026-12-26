package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.modules.JayverNametagsModule;
import dev.jayver.client.fabric26.nametags.JayverUserCache;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Renders the player's own decorated Jayver nametag (logo badge, name, and
 * color-coded latency) crisply above the inventory player preview model when
 * {@code own_nametag} and {@code own_inventory} are enabled.
 */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin extends AbstractContainerScreen<InventoryMenu> {

    protected InventoryScreenMixin(InventoryMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Inject(method = "extractBackground", at = @At("TAIL"), require = 0)
    private void jayver$drawInventoryNametag(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                             float partialTick, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        JayverNametagsModule mod = state.nametagsModule();
        if (mod == null || !mod.isEnabled() || !mod.ownNametag() || !mod.ownInventory()) {
            return;
        }
        Minecraft mc = this.minecraft;
        if (mc == null || mc.player == null) {
            return;
        }
        Component base = mc.player.getDisplayName();
        Component decorated = JayverUserCache.decoratePlayerNametag(mc, mc.player, base, mod);
        if (decorated == null) {
            return;
        }
        Font font = this.font;
        int tw = font.width(decorated);
        float scale = tw > 46 ? Math.max(0.40f, 45.0f / tw) : 0.72f;
        float cx = this.leftPos + 51.0f;
        float cy = this.topPos + 10.0f;

        graphics.enableScissor(this.leftPos + 26, this.topPos + 8, this.leftPos + 75, this.topPos + 78);
        try {
            graphics.pose().pushMatrix();
            graphics.pose().translate(cx, cy);
            graphics.pose().scale(scale, scale);
            int x0 = -tw / 2;
            graphics.fill(x0 - 2, -1, x0 + tw + 2, 9, 0x66000000);
            graphics.text(font, decorated, x0, 0, 0xFFFFFFFF, false);
            graphics.pose().popMatrix();
        } finally {
            graphics.disableScissor();
        }
    }
}
