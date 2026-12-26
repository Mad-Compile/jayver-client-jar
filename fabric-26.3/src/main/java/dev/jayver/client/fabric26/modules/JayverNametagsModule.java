package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

/**
 * Toggleable render module controlling Jayver head/tab badges, own nametag
 * visibility in third-person/inventory/menus, and color-coded player ping tags.
 */
public final class JayverNametagsModule extends ClientModule {

    public JayverNametagsModule() {
        super("jayver_nametags", "Jayver Nametags",
                "Jayver logo badge on head and tab nametags, own nametag visibility toggles, and color-coded player ping.",
                ModuleCategory.VISUAL);
        settings().defineBoolean("show_badge_head", true);
        settings().defineBoolean("show_badge_tab", true);
        settings().defineBoolean("own_nametag", true);
        settings().defineBoolean("own_third_person", true);
        settings().defineBoolean("own_inventory", true);
        settings().defineBoolean("own_menus", true);
        settings().defineBoolean("show_ping", true);
        settings().defineBoolean("own_ping", true);
        settings().defineBoolean("other_ping", true);
        setEnabled(true);
    }

    public boolean showBadgeHead() {
        return settings().getBoolean("show_badge_head");
    }

    public boolean showBadgeTab() {
        return settings().getBoolean("show_badge_tab");
    }

    public boolean ownNametag() {
        return settings().getBoolean("own_nametag");
    }

    public boolean ownThirdPerson() {
        return settings().getBoolean("own_third_person");
    }

    public boolean ownInventory() {
        return settings().getBoolean("own_inventory");
    }

    public boolean ownMenus() {
        return settings().getBoolean("own_menus");
    }

    public boolean showPing() {
        return settings().getBoolean("show_ping");
    }

    public boolean ownPing() {
        return settings().getBoolean("own_ping");
    }

    public boolean otherPing() {
        return settings().getBoolean("other_ping");
    }
}
