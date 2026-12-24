package dev.jayver.client.fabric.screen;

import dev.jayver.client.core.ui.BackgroundPool;
import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Multi-background pool manager (Yarn 1.21.11): auto-discovers static
 * {@code assets/jayver/textures/gui/client-bg*.png} assets plus
 * {@code textures/ui/menu_bg.png}, randomly picks one per session without
 * repeating the previous launch's pick, and renders it cover-cropped with
 * vignette across both {@link JayverTitleScreen} and all loading screens.
 */
public final class JayverBackgrounds {

    public static final Identifier VIGNETTE = Identifier.of("jayver", "textures/ui/title_vignette.png");
    public static final Identifier ANIMATED_JVF = Identifier.of("jayver", "textures/ui/title_bg.jvf");
    public static final Identifier ANIMATED_TEX = Identifier.of("jayver", "dynamic/title_bg_jvf");
    private static final Identifier MENU_BG = Identifier.of("jayver", "textures/ui/menu_bg.png");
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

        Map<Identifier, Resource> found = rm.findResources("textures/gui", id ->
                "jayver".equals(id.getNamespace())
                        && id.getPath().startsWith("textures/gui/client-bg")
                        && id.getPath().endsWith(".png"));

        List<Identifier> sorted = new ArrayList<>(found.keySet());
        sorted.sort(Comparator.comparing(Identifier::getPath));
        for (Identifier id : sorted) {
            staticPool.put(keyFromId(id), id);
        }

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

    public static synchronized boolean wantsAnimated(MinecraftClient mc) {
        if (mc == null) {
            return false;
        }
        ensureDiscovered(mc.getResourceManager());
        JayverClientState state = JayverClientMod.state();
        String mode = state == null ? BackgroundPool.MODE_RANDOM : state.config().client.backgroundMode;
        return hasAnimated && BackgroundPool.MODE_ANIMATED.equalsIgnoreCase(mode);
    }

    public static synchronized Identifier activeStaticTexture(MinecraftClient mc) {
        if (mc == null) {
            return MENU_BG;
        }
        ensureDiscovered(mc.getResourceManager());
        if (staticPool.isEmpty()) {
            return MENU_BG;
        }
        JayverClientState state = JayverClientMod.state();
        String mode = state == null ? BackgroundPool.MODE_RANDOM : state.config().client.backgroundMode;
        if (mode == null || mode.isBlank()) {
            mode = BackgroundPool.MODE_RANDOM;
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

    public static synchronized int[] textureSize(MinecraftClient mc, Identifier tex) {
        int[] cached = dimensions.get(tex.toString());
        if (cached != null) {
            return cached;
        }
        int[] size = new int[]{1280, 720};
        if (mc != null) {
            var res = mc.getResourceManager().getResource(tex);
            if (res.isPresent()) {
                try (var in = res.get().getInputStream(); NativeImage img = NativeImage.read(in)) {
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
        JayverClientState state = JayverClientMod.state();
        if (state != null) {
            state.config().client.backgroundMode = (mode == null || mode.isBlank()) ? BackgroundPool.MODE_RANDOM : mode;
            state.save();
        }
    }

    public static synchronized String cycleMode(MinecraftClient mc) {
        ensureDiscovered(mc.getResourceManager());
        JayverClientState state = JayverClientMod.state();
        String current = state == null ? BackgroundPool.MODE_RANDOM : state.config().client.backgroundMode;
        String next = BackgroundPool.nextMode(new ArrayList<>(staticPool.keySet()), hasAnimated, current);
        selectMode(next);
        return BackgroundPool.displayName(next);
    }

    public static void drawCover(DrawContext context, Identifier tex,
                                 int srcW, int srcH, int screenW, int screenH) {
        if (screenW <= 0 || screenH <= 0 || srcW <= 0 || srcH <= 0) {
            return;
        }
        float scale = Math.max((float) screenW / srcW, (float) screenH / srcH);
        int drawW = Math.max(screenW, Math.round(srcW * scale));
        int drawH = Math.max(screenH, Math.round(srcH * scale));
        int drawX = (screenW - drawW) / 2;
        int drawY = (screenH - drawH) / 2;
        context.drawTexture(RenderPipelines.GUI_TEXTURED, tex,
                drawX, drawY, 0F, 0F, drawW, drawH,
                srcW, srcH, srcW, srcH);
    }

    public static void drawVignetteAndScrim(DrawContext context, int width, int height) {
        context.drawTexture(RenderPipelines.GUI_TEXTURED, VIGNETTE,
                0, 0, 0F, 0F, width, height,
                VIGNETTE_SRC, VIGNETTE_SRC, VIGNETTE_SRC, VIGNETTE_SRC);
        int band = Math.max(24, height / 6);
        context.fillGradient(0, 0, width, band, 0x2A060709, 0x00060709);
        context.fillGradient(0, height - band, width, height, 0x00060709, 0x36060709);
    }
}
