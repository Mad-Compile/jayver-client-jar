package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

/**
 * F3-free crisp chunk boundary grid and optional spawnable light-level overlay
 * rendered via native MC 26.3 {@code Gizmos}.
 */
public final class ChunkOverlayModule extends ClientModule {

    public ChunkOverlayModule() {
        super("chunk_overlay", "Chunk & Light Grid",
                "Shows clean F3-free chunk boundaries and optional spawnable block light-level markers.",
                ModuleCategory.VISUAL);
        settings().defineBoolean("chunkBorders", true);
        settings().defineBoolean("lightOverlay", false);
        settings().defineInt("lightRadius", 10, 4, 16);
        settings().defineColor("borderColor", 0xAA38BDF8);
        settings().defineColor("subBorderColor", 0x66FACC15);
    }

    public boolean showChunkBorders() {
        return settings().getBoolean("chunkBorders");
    }

    public boolean showLightOverlay() {
        return settings().getBoolean("lightOverlay");
    }

    public int lightRadius() {
        return settings().getInt("lightRadius");
    }

    public int borderColor() {
        return settings().getColor("borderColor");
    }

    public int subBorderColor() {
        return settings().getColor("subBorderColor");
    }
}
