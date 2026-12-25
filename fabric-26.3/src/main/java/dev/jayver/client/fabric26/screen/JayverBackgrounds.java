package dev.jayver.client.fabric26.screen;

import com.mojang.blaze3d.platform.NativeImage;
import dev.jayver.client.core.ui.BackgroundPool;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Multi-background pool manager (MC 26.3): auto-discovers static
 * {@code assets/jayver/textures/gui/client-bg*.png} assets plus
 * {@code textures/ui/menu_bg.png}, randomly picks one per session without
 * repeating the previous launch's pick, and renders it cover-cropped with
 * vignette across both {@link JayverTitleScreen} and all loading screens.
 */
public final class JayverBackgrounds {

    public static final Identifier VIGNETTE = Identifier.fromNamespaceAndPath("jayver", "textures/ui/title_vignette.png");
    public static final Identifier ANIMATED_JVF = Identifier.fromNamespaceAndPath("jayver", "textures/ui/title_bg.jvf");
    public static final Identifier ANIMATED_TEX = Identifier.fromNamespaceAndPath("jayver", "dynamic/title_bg_jvf");
    private static final Identifier MENU_BG = Identifier.fromNamespaceAndPath("jayver", "textures/ui/menu_bg.png");
    private static final int VIGNETTE_SRC = 256;

    private static final Random RNG = new Random();
    private static boolean discovered;
    private static boolean hasAnimated;
    private static final Map<String, Identifier> staticPool = new LinkedHashMap<>();
    private static final Map<String, int[]> dimensions = new LinkedHashMap<>();

    private static String activeStaticKey;
    private static String appliedMode;

    private JayverBackgrounds() {
    }

    public static synchronized void ensureDiscovered(ResourceManager rm) {
        if (discovered || rm == null) {
            return;
        }
        discovered = true;
        staticPool.clear();
        dimensions.clear();

        hasAnimated = rm.getResource(ANIMATED_JVF).isPresent();

        Map<Identifier, Resource> found = rm.listResources("textures/gui", id ->
                "jayver".equals(id.getNamespace())
                        && id.getPath().startsWith("textures/gui/client-bg")
                        && id.getPath().endsWith(".png"));

        List<Identifier> sorted = new ArrayList<>(found.keySet());
        sorted.sort(Comparator.comparing(Identifier::getPath));
        for (Identifier id : sorted) {
            String key = keyFromId(id);
            staticPool.put(key, id);
        }

        // Also include the existing menu_bg.png so the pool always has >= 2 scenes out of the box.
        if (rm.getResource(MENU_BG).isPresent()) {
            staticPool.put("menu_bg", MENU_BG);
        }
    }

    private static String keyFromId(Identifier id) {
        String path = id.getPath();
        int slash = path.lastIndexOf('/');
        String file = slash >= 0 ? path.substring(slash + 1) : path;
        return file.endsWith(".png") ? file.substring(0, file.length() - 4) : file;
    }

    public static synchronized List<String> staticKeys(ResourceManager rm) {
        ensureDiscovered(rm);
        return new ArrayList<>(staticPool.keySet());
    }

    public static synchronized boolean hasAnimated(ResourceManager rm) {
        ensureDiscovered(rm);
        return hasAnimated;
    }

    /** Returns the active static background Identifier, resolving random selection once per session. */
    public static synchronized Identifier activeStaticTexture(Minecraft mc) {
        if (mc == null) {
            return MENU_BG;
        }
        ensureDiscovered(mc.getResourceManager());
        if (staticPool.isEmpty()) {
            return MENU_BG;
        }
        JayverClientState state = JayverClient26Mod.state();
        String mode = state == null ? BackgroundPool.MODE_RANDOM : state.config().client.backgroundMode;
        if (mode == null || mode.isBlank() || "Animated".equalsIgnoreCase(mode)) {
            mode = BackgroundPool.MODE_RANDOM;
            if (state != null && "Animated".equalsIgnoreCase(state.config().client.backgroundMode)) {
                state.config().client.backgroundMode = BackgroundPool.MODE_RANDOM;
                state.save();
            }
        }

        if (activeStaticKey == null || !mode.equalsIgnoreCase(appliedMode)) {
            String last = state == null ? "" : state.config().client.lastRandomBackground;
            String picked = BackgroundPool.pickStatic(new ArrayList<>(staticPool.keySet()), mode, last, RNG);
            activeStaticKey = picked;
            appliedMode = mode;
            if (state != null && BackgroundPool.MODE_RANDOM.equalsIgnoreCase(mode)
                    && picked != null && !picked.equalsIgnoreCase(last)) {
                state.config().client.lastRandomBackground = picked;
                state.save();
            }
        }
        return staticPool.getOrDefault(activeStaticKey, MENU_BG);
    }

    public static synchronized int[] textureSize(Minecraft mc, Identifier tex) {
        int[] cached = dimensions.get(tex.toString());
        if (cached != null) {
            return cached;
        }
        int[] size = new int[]{1280, 720};
        if (mc != null) {
            var res = mc.getResourceManager().getResource(tex);
            if (res.isPresent()) {
                try (var in = res.get().open(); NativeImage img = NativeImage.read(in)) {
                    size = new int[]{Math.max(1, img.getWidth()), Math.max(1, img.getHeight())};
                } catch (Exception ignored) {
                }
            }
        }
        dimensions.put(tex.toString(), size);
        return size;
    }

    public static synchronized void selectMode(String mode) {
        appliedMode = null;
        activeStaticKey = null;
        JayverClientState state = JayverClient26Mod.state();
        if (state != null) {
            state.config().client.backgroundMode = (mode == null || mode.isBlank() || "Animated".equalsIgnoreCase(mode))
                    ? BackgroundPool.MODE_RANDOM : mode;
            state.save();
        }
    }

    /** Cycles the persisted static menu/loading background mode and returns its human-readable name. */
    public static synchronized String cycleMode(Minecraft mc) {
        ensureDiscovered(mc.getResourceManager());
        JayverClientState state = JayverClient26Mod.state();
        String current = state == null ? BackgroundPool.MODE_RANDOM : state.config().client.backgroundMode;
        String next = BackgroundPool.nextMode(new ArrayList<>(staticPool.keySet()), current);
        selectMode(next);
        return BackgroundPool.displayName(next);
    }

    public static void drawCover(GuiGraphicsExtractor context, Identifier tex,
                                 int srcW, int srcH, int screenW, int screenH) {
        drawCover(context, tex, srcW, srcH, screenW, screenH, 0xFFFFFFFF);
    }

    public static void drawCover(GuiGraphicsExtractor context, Identifier tex,
                                 int srcW, int srcH, int screenW, int screenH, int argb) {
        if (screenW <= 0 || screenH <= 0 || srcW <= 0 || srcH <= 0 || (argb >>> 24) == 0) {
            return;
        }
        float scale = Math.max((float) screenW / srcW, (float) screenH / srcH);
        int drawW = Math.max(screenW, Math.round(srcW * scale));
        int drawH = Math.max(screenH, Math.round(srcH * scale));
        int drawX = (screenW - drawW) / 2;
        int drawY = (screenH - drawH) / 2;
        context.blit(RenderPipelines.GUI_TEXTURED, tex,
                drawX, drawY, 0F, 0F, drawW, drawH,
                srcW, srcH, srcW, srcH, argb);
    }

    public static void drawVignetteAndScrim(GuiGraphicsExtractor context, int width, int height) {
        context.blit(RenderPipelines.GUI_TEXTURED, VIGNETTE,
                0, 0, 0F, 0F, width, height,
                VIGNETTE_SRC, VIGNETTE_SRC, VIGNETTE_SRC, VIGNETTE_SRC);
        int band = Math.max(24, height / 6);
        context.fillGradient(0, 0, width, band, 0x2A060709, 0x00060709);
        context.fillGradient(0, height - band, width, height, 0x00060709, 0x36060709);
    }
}
