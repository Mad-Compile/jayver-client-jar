package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

/**
 * Async voxel-DDA occlusion culling & configurable distance limits for entities and block entities.
 */
public final class EntityCullingModule extends ClientModule {

    public EntityCullingModule() {
        super("entity_culling", "Entity Culling",
                "Skips occluded entities and block entities behind opaque walls using async voxel raycasting.",
                ModuleCategory.PERFORMANCE);
        settings().defineBoolean("cullEntities", true);
        settings().defineBoolean("cullBlockEntities", true);
        settings().defineInt("entityDistance", 72, 24, 128);
        settings().defineInt("blockEntityDistance", 48, 16, 96);
        settings().defineInt("itemStandDistance", 32, 12, 64);
        setEnabled(true);
    }

    public boolean cullEntities() {
        return settings().getBoolean("cullEntities");
    }

    public boolean cullBlockEntities() {
        return settings().getBoolean("cullBlockEntities");
    }

    public double entityDistance() {
        return settings().getInt("entityDistance");
    }

    public double blockEntityDistance() {
        return settings().getInt("blockEntityDistance");
    }

    public double itemStandDistance() {
        return settings().getInt("itemStandDistance");
    }
}
