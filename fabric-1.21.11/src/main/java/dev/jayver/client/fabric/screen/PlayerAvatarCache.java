package dev.jayver.client.fabric.screen;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Resolves the signed-in player's real face avatar (8×8 head + 8×8 hat overlay)
 * once per session for the title-screen Account Pill:
 * <ol>
 *   <li>Native {@link MinecraftClient#getSkinProvider()} lookup for the active
 *       {@link GameProfile}, rendered via {@link PlayerSkinDrawer}.</li>
 *   <li>If native resolution returns empty or a default offline skin,
 *       fetches {@code https://mc-heads.net/avatar/<username>/32} once on a
 *       daemon thread (3 s connect/read timeout, silent failure) and uploads
 *       it into a single cached {@link NativeImageBackedTexture}.</li>
 *   <li>Falls back cleanly to the bundled {@code player_head.png} (Steve).</li>
 * </ol>
 */
public final class PlayerAvatarCache {

    private static final Identifier FALLBACK_HEAD = Identifier.of("jayver", "textures/gui/player_head.png");
    private static final Identifier REMOTE_AVATAR_ID = Identifier.of("jayver", "dynamic/account_avatar");
    private static final int FALLBACK_SRC = 16;
    private static final int TIMEOUT_MS = 3000;

    private static final AtomicBoolean STARTED = new AtomicBoolean(false);
    private static volatile String resolvedForUser;
    private static volatile SkinTextures nativeSkin;
    private static volatile byte[] pendingRemotePng;
    private static volatile boolean remoteFailed;

    private static Identifier remoteTextureId;
    private static int remoteW = 32;
    private static int remoteH = 32;

    private PlayerAvatarCache() {
    }

    /** Draws the signed-in player's face (head + hat overlay) at {@code [x, y, size]}. */
    public static void draw(DrawContext context, MinecraftClient client, int x, int y, int size) {
        if (client == null || client.getSession() == null) {
            drawFallback(context, x, y, size);
            return;
        }
        String username = client.getSession().getUsername();
        ensureStarted(client, username);

        // 1. Prefer Minecraft's native skin (includes crisp 8×8 hat layer).
        SkinTextures skin = nativeSkin;
        if (skin != null) {
            PlayerSkinDrawer.draw(context, skin, x, y, size);
            return;
        }

        // 2. Upload remote mc-heads avatar once decoded bytes arrive (render thread).
        byte[] bytes = pendingRemotePng;
        if (bytes != null) {
            pendingRemotePng = null;
            uploadRemoteAvatar(client, bytes);
        }
        if (remoteTextureId != null) {
            context.drawTexture(RenderPipelines.GUI_TEXTURED, remoteTextureId,
                    x, y, 0.0f, 0.0f, size, size, remoteW, remoteH, remoteW, remoteH, 0xFFFFFFFF);
            return;
        }

        // 3. Offline / unreachable fallback.
        drawFallback(context, x, y, size);
    }

    private static void drawFallback(DrawContext context, int x, int y, int size) {
        context.drawTexture(RenderPipelines.GUI_TEXTURED, FALLBACK_HEAD,
                x, y, 0.0f, 0.0f, size, size, FALLBACK_SRC, FALLBACK_SRC, FALLBACK_SRC, FALLBACK_SRC, 0xFFFFFFFF);
    }

    private static void ensureStarted(MinecraftClient client, String username) {
        if (username == null || username.isEmpty()) {
            return;
        }
        if (username.equals(resolvedForUser) && STARTED.get()) {
            return;
        }
        if (!username.equals(resolvedForUser)) {
            resolvedForUser = username;
            nativeSkin = null;
            pendingRemotePng = null;
            remoteFailed = false;
            STARTED.set(false);
        }
        if (!STARTED.compareAndSet(false, true)) {
            return;
        }

        UUID uuid = client.getSession().getUuidOrNull();
        if (uuid == null) {
            uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + username).getBytes(StandardCharsets.UTF_8));
        }
        final UUID profileId = uuid;
        final GameProfile profile = new GameProfile(profileId, username);
        final Identifier defaultPath = DefaultSkinHelper.getSkinTextures(profileId).body().texturePath();

        client.getSkinProvider().fetchSkinTextures(profile).whenComplete((opt, err) -> {
            if (err == null && opt != null && opt.isPresent()) {
                SkinTextures skin = opt.get();
                if (!defaultPath.equals(skin.body().texturePath())) {
                    nativeSkin = skin;
                    return;
                }
            }
            // Default/offline skin or lookup failure -> fetch mc-heads once asynchronously.
            fetchRemoteOnce(username);
        });
    }

    private static void fetchRemoteOnce(String username) {
        if (remoteFailed) {
            return;
        }
        Thread t = new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                String encoded = URLEncoder.encode(username, StandardCharsets.UTF_8);
                URI uri = URI.create("https://mc-heads.net/avatar/" + encoded + "/32");
                conn = (HttpURLConnection) uri.toURL().openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(TIMEOUT_MS);
                conn.setReadTimeout(TIMEOUT_MS);
                conn.setRequestProperty("User-Agent", "JayverClient/0.1");
                if (conn.getResponseCode() == 200) {
                    try (InputStream in = conn.getInputStream()) {
                        byte[] data = in.readAllBytes();
                        if (data.length > 0 && data.length <= 262_144) {
                            pendingRemotePng = data;
                            return;
                        }
                    }
                }
            } catch (Exception ignored) {
                // Silent fallback to bundled Steve face.
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
            remoteFailed = true;
        }, "Jayver-Avatar-Fetch");
        t.setDaemon(true);
        t.start();
    }

    private static void uploadRemoteAvatar(MinecraftClient client, byte[] bytes) {
        try (InputStream in = new ByteArrayInputStream(bytes)) {
            NativeImage img = NativeImage.read(in);
            remoteW = img.getWidth();
            remoteH = img.getHeight();
            NativeImageBackedTexture tex = new LinearAvatarTexture("jayver_account_avatar", img);
            client.getTextureManager().registerTexture(REMOTE_AVATAR_ID, tex);
            remoteTextureId = REMOTE_AVATAR_ID;
        } catch (Exception ignored) {
            remoteFailed = true;
        }
    }

    private static final class LinearAvatarTexture extends NativeImageBackedTexture {
        LinearAvatarTexture(String label, NativeImage image) {
            super(() -> label, image);
            this.sampler = RenderSystem.getSamplerCache().get(
                    AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
                    FilterMode.LINEAR, FilterMode.LINEAR, false);
        }
    }
}
