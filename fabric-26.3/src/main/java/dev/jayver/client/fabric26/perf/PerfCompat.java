package dev.jayver.client.fabric26.perf;

import net.fabricmc.loader.api.FabricLoader;

/**
 * Runtime compatibility detection so Jayver Client's performance engine yields
 * cleanly whenever a specialized external optimization mod owns a hook.
 */
public final class PerfCompat {

    public static final boolean HAS_SODIUM;
    public static final boolean HAS_IMMEDIATELY_FAST;
    public static final boolean HAS_ENTITY_CULLING;
    public static final boolean HAS_LITHIUM;
    public static final boolean HAS_DYNAMIC_FPS;

    static {
        FabricLoader loader = FabricLoader.getInstance();
        HAS_SODIUM = loader.isModLoaded("sodium");
        HAS_IMMEDIATELY_FAST = loader.isModLoaded("immediatelyfast");
        HAS_ENTITY_CULLING = loader.isModLoaded("entityculling");
        HAS_LITHIUM = loader.isModLoaded("lithium");
        HAS_DYNAMIC_FPS = loader.isModLoaded("dynamic_fps");
    }

    private PerfCompat() {
    }

    public static boolean shouldRunOcclusionCulling() {
        return !HAS_ENTITY_CULLING;
    }

    public static boolean shouldManageAnimations() {
        return !HAS_SODIUM;
    }

    public static boolean shouldManageChunkBudget() {
        return !HAS_SODIUM;
    }

    public static boolean shouldCapIdleFps() {
        return !HAS_DYNAMIC_FPS;
    }
}
