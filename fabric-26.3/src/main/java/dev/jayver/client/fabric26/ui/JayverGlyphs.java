package dev.jayver.client.fabric26.ui;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.freetype.FT_Bitmap;
import org.lwjgl.util.freetype.FT_Face;
import org.lwjgl.util.freetype.FT_GlyphSlot;
import org.lwjgl.util.freetype.FT_Size;
import org.lwjgl.util.freetype.FT_Size_Metrics;
import org.lwjgl.util.freetype.FT_Vector;
import org.lwjgl.util.freetype.FreeType;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.Optional;

/**
 * Clean-room LWJGL FreeType rasterizer for crisp 1:1 physical-pixel text and
 * Material Symbols vector icons (MC 26.3 / FreeType 2.15.0).
 *
 * <ul>
 *   <li>Rasterizes glyphs at exact integer physical framebuffer pixel heights.</li>
 *   <li>Supports 4 horizontal subpixel phases ({@code 0.00, 0.25, 0.50, 0.75} px)
 *       via {@code FT_Set_Transform} fractional delta for even stem spacing.</li>
 *   <li>Applies precomputed alpha gamma firming ({@code pow(a/255, 0.62)}) so
 *       light glyphs on dark obsidian surfaces stay solid with zero thin dropped stems.</li>
 *   <li>Caches FreeType metrics, ASCII glyph indices/advances, and pair kerning
 *       in flat primitive arrays (zero boxing or allocations in draw/measure loops).</li>
 * </ul>
 */
public final class JayverGlyphs {

    public static final int FACE_MEDIUM = 0;
    public static final int FACE_SEMIBOLD = 1;
    public static final int FACE_BOLD = 2;
    public static final int FACE_ICONS = 3;
    public static final int FACE_COUNT = 4;

    private static final int ASCII_MIN = 32;
    private static final int ASCII_MAX = 127;
    private static final int ASCII_SPAN = ASCII_MAX - ASCII_MIN + 1;

    private static final String[] FONT_PATHS = {
            "font/inter-medium.ttf",
            "font/inter-semibold-game.ttf",
            "font/inter-bold-game.ttf",
            "font/material-symbols-rounded.ttf"
    };

    // Precomputed alpha gamma firming LUT: pow(a / 255.0, 0.62) -> [0..255].
    private static final byte[] GAMMA_LUT = new byte[256];

    static {
        GAMMA_LUT[0] = 0;
        for (int i = 1; i < 255; i++) {
            double v = Math.pow(i / 255.0, 0.62);
            GAMMA_LUT[i] = (byte) Math.max(1, Math.min(255, (int) Math.round(v * 255.0)));
        }
        GAMMA_LUT[255] = (byte) 255;
    }

    /** Cached FreeType metrics and primitive ASCII kerning/advance tables per (faceId, physicalPx). */
    public static final class SizeMetrics {
        public final int faceId;
        public final int physicalPx;
        public final float ascentPx;
        public final float descentPx;
        public final float lineHeightPx;
        public final float capHeightPx;
        public final float iconCenterYOffsetPx;
        public final boolean hasKerning;
        public final float[] asciiAdvance = new float[ASCII_SPAN];
        public final boolean[] asciiAdvanceLoaded = new boolean[ASCII_SPAN];
        public final int[] asciiGlyphIdx = new int[ASCII_SPAN];
        public final float[] asciiKern; // null when face has no kerning table

        SizeMetrics(int faceId, int physicalPx, float ascentPx, float descentPx,
                    float lineHeightPx, float capHeightPx, float iconCenterYOffsetPx,
                    boolean hasKerning) {
            this.faceId = faceId;
            this.physicalPx = physicalPx;
            this.ascentPx = ascentPx;
            this.descentPx = descentPx;
            this.lineHeightPx = lineHeightPx;
            this.capHeightPx = capHeightPx;
            this.iconCenterYOffsetPx = iconCenterYOffsetPx;
            this.hasKerning = hasKerning;
            this.asciiKern = hasKerning ? new float[ASCII_SPAN * ASCII_SPAN] : null;
        }
    }

    /** Reusable output container populated by {@link #rasterize} (zero per-glyph allocations). */
    public static final class RasterOut {
        public boolean ok;
        public boolean missing;
        public int width;
        public int height;
        public int bearingX;
        public int bearingY;
        public float advanceX;
        public byte[] alpha = new byte[4096];

        void ensureCapacity(int needed) {
            if (alpha.length < needed) {
                alpha = new byte[Math.max(needed, alpha.length * 2)];
            }
        }
    }

    private static long ftLibrary;
    private static boolean initAttempted;
    private static boolean available;

    private static final FT_Face[] FACES = new FT_Face[FACE_COUNT];
    private static final ByteBuffer[] FONT_BUFFERS = new ByteBuffer[FACE_COUNT];
    private static final boolean[] FACE_HAS_KERN = new boolean[FACE_COUNT];
    private static final int[] LAST_PIXEL_PX = new int[FACE_COUNT];
    private static final int[] LAST_PHASE = new int[FACE_COUNT];
    private static final Long2ObjectOpenHashMap<SizeMetrics> METRICS_CACHE = new Long2ObjectOpenHashMap<>(32);

    private JayverGlyphs() {
    }

    public static boolean isAvailable() {
        ensureInit();
        return available;
    }

    public static boolean ensureInit() {
        if (initAttempted) {
            return available;
        }
        initAttempted = true;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getResourceManager() == null) {
            initAttempted = false;
            return false;
        }
        ResourceManager rm = mc.getResourceManager();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer libPtr = stack.mallocPointer(1);
            if (FreeType.FT_Init_FreeType(libPtr) != 0) {
                return false;
            }
            ftLibrary = libPtr.get(0);

            int loaded = 0;
            for (int i = 0; i < FACE_COUNT; i++) {
                Identifier id = Identifier.fromNamespaceAndPath("jayver", FONT_PATHS[i]);
                Optional<Resource> res = rm.getResource(id);
                if (res.isEmpty()) {
                    continue;
                }
                byte[] bytes;
                try (InputStream in = res.get().open()) {
                    bytes = in.readAllBytes();
                }
                ByteBuffer buf = MemoryUtil.memAlloc(bytes.length);
                buf.put(bytes).flip();
                PointerBuffer facePtr = stack.mallocPointer(1);
                if (FreeType.FT_New_Memory_Face(ftLibrary, buf, 0L, facePtr) != 0) {
                    MemoryUtil.memFree(buf);
                    continue;
                }
                FT_Face face = FT_Face.create(facePtr.get(0));
                FONT_BUFFERS[i] = buf;
                FACES[i] = face;
                FACE_HAS_KERN[i] = (face.face_flags() & FreeType.FT_FACE_FLAG_KERNING) != 0L;
                LAST_PIXEL_PX[i] = -1;
                LAST_PHASE[i] = -1;
                loaded++;
            }
            available = loaded > 0;
            if (!available) {
                shutdown();
            }
            return available;
        } catch (Throwable ignored) {
            shutdown();
            return false;
        }
    }

    /** Returns cached metrics and ASCII kerning/advance tables for {@code (faceId, physicalPx)}. */
    public static SizeMetrics metrics(int faceId, int physicalPx) {
        if (!isAvailable()) {
            return null;
        }
        int clampedFace = clampFace(faceId);
        int px = Math.max(5, Math.min(256, physicalPx));
        long key = (((long) clampedFace) << 16) | (px & 0xFFFFL);
        SizeMetrics cached = METRICS_CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        FT_Face face = resolveFace(clampedFace);
        if (face == null) {
            return null;
        }
        int actualFace = resolveFaceId(clampedFace);
        setPixelSize(actualFace, face, px);
        FT_Size size = face.size();
        FT_Size_Metrics m = size.metrics();
        float asc = m.ascender() / 64.0f;
        float desc = -m.descender() / 64.0f;
        float lineH = m.height() / 64.0f;
        float capH = asc * 0.72f;
        float iconCenterOff = asc * 0.45f;

        if (actualFace == FACE_ICONS) {
            int gi = FreeType.FT_Get_Char_Index(face, 0xE8B8); // settings gear as representative icon bbox
            if (gi != 0) {
                setPhase(actualFace, face, 0);
                if (FreeType.FT_Load_Glyph(face, gi, FreeType.FT_LOAD_DEFAULT | FreeType.FT_LOAD_NO_BITMAP | FreeType.FT_LOAD_RENDER) == 0) {
                    FT_GlyphSlot slot = face.glyph();
                    int top = slot.bitmap_top();
                    int rows = slot.bitmap().rows();
                    if (rows > 0) {
                        // Distance upward from baseline to bitmap vertical center.
                        iconCenterOff = top - rows * 0.5f;
                    }
                }
            }
        } else {
            int hIdx = FreeType.FT_Get_Char_Index(face, 'H');
            if (hIdx != 0) {
                setPhase(actualFace, face, 0);
                if (FreeType.FT_Load_Glyph(face, hIdx, FreeType.FT_LOAD_DEFAULT | FreeType.FT_LOAD_NO_BITMAP | FreeType.FT_LOAD_RENDER) == 0) {
                    int top = face.glyph().bitmap_top();
                    if (top > 0) {
                        capH = top;
                    }
                }
            }
        }

        boolean hasKern = FACE_HAS_KERN[actualFace];
        SizeMetrics created = new SizeMetrics(actualFace, px, asc, desc, lineH, capH, iconCenterOff, hasKern);

        // Pre-populate ASCII glyph indices and advances (and kerning matrix when available).
        setPhase(actualFace, face, 0);
        for (int cp = ASCII_MIN; cp <= ASCII_MAX; cp++) {
            int i = cp - ASCII_MIN;
            int gi = FreeType.FT_Get_Char_Index(face, cp);
            created.asciiGlyphIdx[i] = gi;
            if (gi != 0 && FreeType.FT_Load_Glyph(face, gi, FreeType.FT_LOAD_DEFAULT | FreeType.FT_LOAD_NO_BITMAP) == 0) {
                created.asciiAdvance[i] = face.glyph().advance().x() / 64.0f;
                created.asciiAdvanceLoaded[i] = true;
            }
        }
        if (hasKern && created.asciiKern != null) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                FT_Vector kernVec = FT_Vector.malloc(stack);
                for (int a = 0; a < ASCII_SPAN; a++) {
                    int gA = created.asciiGlyphIdx[a];
                    if (gA == 0) continue;
                    int row = a * ASCII_SPAN;
                    for (int b = 0; b < ASCII_SPAN; b++) {
                        int gB = created.asciiGlyphIdx[b];
                        if (gB == 0) continue;
                        if (FreeType.FT_Get_Kerning(face, gA, gB, FreeType.FT_KERNING_DEFAULT, kernVec) == 0) {
                            created.asciiKern[row + b] = kernVec.x() / 64.0f;
                        }
                    }
                }
            }
        }

        METRICS_CACHE.put(key, created);
        return created;
    }

    /** Zero-allocation pair kerning lookup in physical pixels. */
    public static float kerningPx(SizeMetrics m, int prevCp, int cp) {
        if (m == null || !m.hasKerning || prevCp <= 0 || cp <= 0) {
            return 0.0f;
        }
        if (prevCp >= ASCII_MIN && prevCp <= ASCII_MAX && cp >= ASCII_MIN && cp <= ASCII_MAX) {
            return m.asciiKern[(prevCp - ASCII_MIN) * ASCII_SPAN + (cp - ASCII_MIN)];
        }
        FT_Face face = FACES[m.faceId];
        if (face == null) {
            return 0.0f;
        }
        int gA = FreeType.FT_Get_Char_Index(face, prevCp);
        int gB = FreeType.FT_Get_Char_Index(face, cp);
        if (gA == 0 || gB == 0) {
            return 0.0f;
        }
        setPixelSize(m.faceId, face, m.physicalPx);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FT_Vector kernVec = FT_Vector.malloc(stack);
            if (FreeType.FT_Get_Kerning(face, gA, gB, FreeType.FT_KERNING_DEFAULT, kernVec) == 0) {
                return kernVec.x() / 64.0f;
            }
        }
        return 0.0f;
    }

    /** Fast ASCII advance lookup in physical pixels (returns -1 if uncached / non-ASCII). */
    public static float asciiAdvancePx(SizeMetrics m, int cp) {
        if (m != null && cp >= ASCII_MIN && cp <= ASCII_MAX) {
            int i = cp - ASCII_MIN;
            if (m.asciiAdvanceLoaded[i]) {
                return m.asciiAdvance[i];
            }
        }
        return -1.0f;
    }

    /**
     * Rasterizes a single glyph at {@code (faceId, codepoint, physicalPx, phase)}
     * into {@code out} with gamma-firmed 8-bit alpha.
     */
    public static void rasterize(int faceId, int codepoint, int physicalPx, int phase, RasterOut out) {
        out.ok = false;
        out.missing = false;
        out.width = 0;
        out.height = 0;
        out.bearingX = 0;
        out.bearingY = 0;
        out.advanceX = 0.0f;

        if (!isAvailable()) {
            out.missing = true;
            return;
        }
        int targetFaceId = resolveFaceId(clampFace(faceId));
        FT_Face face = FACES[targetFaceId];
        if (face == null) {
            out.missing = true;
            return;
        }
        int glyphIdx = FreeType.FT_Get_Char_Index(face, codepoint);
        // Fallback across bundled Inter weights if a rare punctuation glyph is missing.
        if (glyphIdx == 0 && targetFaceId != FACE_ICONS && targetFaceId != FACE_MEDIUM && FACES[FACE_MEDIUM] != null) {
            int fbIdx = FreeType.FT_Get_Char_Index(FACES[FACE_MEDIUM], codepoint);
            if (fbIdx != 0) {
                targetFaceId = FACE_MEDIUM;
                face = FACES[FACE_MEDIUM];
                glyphIdx = fbIdx;
            }
        }
        if (glyphIdx == 0) {
            out.missing = true;
            return;
        }

        int px = Math.max(5, Math.min(256, physicalPx));
        int p = phase & 3;
        setPixelSize(targetFaceId, face, px);
        setPhase(targetFaceId, face, p);

        int flags = FreeType.FT_LOAD_DEFAULT | FreeType.FT_LOAD_NO_BITMAP | FreeType.FT_LOAD_RENDER;
        if (FreeType.FT_Load_Glyph(face, glyphIdx, flags) != 0) {
            out.missing = true;
            return;
        }

        FT_GlyphSlot slot = face.glyph();
        out.advanceX = slot.advance().x() / 64.0f;
        out.bearingX = slot.bitmap_left();
        out.bearingY = slot.bitmap_top();

        FT_Bitmap bmp = slot.bitmap();
        int w = bmp.width();
        int h = bmp.rows();
        int pitch = bmp.pitch();
        if (w <= 0 || h <= 0) {
            out.ok = true;
            return;
        }

        int absPitch = Math.abs(pitch);
        ByteBuffer src = bmp.buffer(h * absPitch);
        if (src == null) {
            out.ok = true;
            return;
        }

        out.width = w;
        out.height = h;
        out.ensureCapacity(w * h);
        byte mode = bmp.pixel_mode();
        byte[] dst = out.alpha;

        for (int row = 0; row < h; row++) {
            int srcRow = pitch >= 0 ? row * pitch : (h - 1 - row) * absPitch;
            int dstRow = row * w;
            if (mode == FreeType.FT_PIXEL_MODE_GRAY) {
                for (int col = 0; col < w; col++) {
                    int raw = src.get(srcRow + col) & 0xFF;
                    dst[dstRow + col] = GAMMA_LUT[raw];
                }
            } else {
                // 1-bit monochrome fallback.
                for (int col = 0; col < w; col++) {
                    int b = src.get(srcRow + (col >> 3)) & 0xFF;
                    int bit = (b >> (7 - (col & 7))) & 1;
                    dst[dstRow + col] = bit != 0 ? (byte) 255 : 0;
                }
            }
        }
        out.ok = true;
    }

    /** Releases all FreeType faces, library handle, and off-heap TTF buffers. */
    public static void shutdown() {
        METRICS_CACHE.clear();
        for (int i = 0; i < FACE_COUNT; i++) {
            if (FACES[i] != null) {
                try {
                    FreeType.FT_Done_Face(FACES[i]);
                } catch (Throwable ignored) {
                }
                FACES[i] = null;
            }
            if (FONT_BUFFERS[i] != null) {
                try {
                    MemoryUtil.memFree(FONT_BUFFERS[i]);
                } catch (Throwable ignored) {
                }
                FONT_BUFFERS[i] = null;
            }
            FACE_HAS_KERN[i] = false;
            LAST_PIXEL_PX[i] = -1;
            LAST_PHASE[i] = -1;
        }
        if (ftLibrary != 0L) {
            try {
                FreeType.FT_Done_FreeType(ftLibrary);
            } catch (Throwable ignored) {
            }
            ftLibrary = 0L;
        }
        available = false;
        initAttempted = false;
    }

    private static void setPixelSize(int faceId, FT_Face face, int px) {
        if (LAST_PIXEL_PX[faceId] != px) {
            FreeType.FT_Set_Pixel_Sizes(face, 0, px);
            LAST_PIXEL_PX[faceId] = px;
        }
    }

    private static void setPhase(int faceId, FT_Face face, int phase) {
        if (LAST_PHASE[faceId] != phase) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                FT_Vector delta = FT_Vector.malloc(stack);
                delta.set((phase & 3) * 16L, 0L); // 16 = 0.25 px in 26.6 fixed point
                FreeType.FT_Set_Transform(face, null, delta);
            }
            LAST_PHASE[faceId] = phase;
        }
    }

    private static int clampFace(int faceId) {
        return Math.max(0, Math.min(FACE_COUNT - 1, faceId));
    }

    private static int resolveFaceId(int faceId) {
        if (FACES[faceId] != null) {
            return faceId;
        }
        for (int i = 0; i < FACE_COUNT; i++) {
            if (FACES[i] != null) {
                return i;
            }
        }
        return faceId;
    }

    private static FT_Face resolveFace(int faceId) {
        return FACES[resolveFaceId(faceId)];
    }
}
