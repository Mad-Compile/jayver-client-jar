package dev.jayver.client.fabric26.screen;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;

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
 *   <li>Native {@link Minecraft#getSkinManager()} lookup for the active
 *       {@link GameProfile}, rendered via {@link PlayerFaceExtractor}.</li>
 *   <li>If native resolution returns empty or a default offline skin,
 *       fetches {@code https://mc-heads.net/avatar/<username>/32} once on a
 *       daemon thread (3 s connect/read timeout, silent failure) and uploads
 *       it into a single cached {@link DynamicTexture}.</li>
 *   <li>Falls back cleanly to the bundled {@code player_head.png} (Steve).</li>
 * </ol>
 */
public final class PlayerAvatarCache {

    private static final Identifier FALLBACK_HEAD =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/player_head.png");
    private static final Identifier REMOTE_AVATAR_ID =
            Identifier.fromNamespaceAndPath("jayver", "dynamic/account_avatar");
    private static final int FALLBACK_SRC = 16;
    private static final int TIMEOUT_MS = 3000;

    private static final AtomicBoolean STARTED = new AtomicBoolean(false);
    private static volatile String resolvedForUser;
    private static volatile PlayerSkin nativeSkin;
    private static volatile byte[] pendingRemotePng;
    private static volatile boolean remoteFailed;

    private static Identifier remoteTextureId;
    private static int remoteW = 32;
    private static int remoteH = 32;

    private PlayerAvatarCache() {
    }

    /** Draws the signed-in player's face (head + hat overlay) at {@code [x, y, size]}. */
    public static void draw(GuiGraphicsExtractor context, Minecraft client, int x, int y, int size) {
        if (client == null || client.getUser() == null) {
            drawFallback(context, x, y, size);
            return;
        }
        String username = client.getUser().getName();
        ensureStarted(client, username);

        // 1. Prefer Minecraft's native skin (includes crisp 8×8 hat layer).
        PlayerSkin skin = nativeSkin;
        if (skin != null) {
            PlayerFaceExtractor.extractRenderState(context, skin, x, y, size);
            return;
        }

        // 2. Upload remote mc-heads avatar once decoded bytes arrive (render thread).
        byte[] bytes = pendingRemotePng;
        if (bytes != null) {
            pendingRemotePng = null;
            uploadRemoteAvatar(client, bytes);
        }
        if (remoteTextureId != null) {
            context.blit(RenderPipelines.GUI_TEXTURED, remoteTextureId,
                    x, y, 0F, 0F, size, size, remoteW, remoteH, remoteW, remoteH, 0xFFFFFFFF);
            return;
        }

        // 3. Offline / unreachable fallback.
        drawFallback(context, x, y, size);
    }

    private static void drawFallback(GuiGraphicsExtractor context, int x, int y, int size) {
        context.blit(RenderPipelines.GUI_TEXTURED, FALLBACK_HEAD,
                x, y, 0F, 0F, size, size, FALLBACK_SRC, FALLBACK_SRC, FALLBACK_SRC, FALLBACK_SRC, 0xFFFFFFFF);
    }

    private static void ensureStarted(Minecraft client, String username) {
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

        UUID uuid = client.getUser().getProfileId();
        if (uuid == null) {
            uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + username).getBytes(StandardCharsets.UTF_8));
        }
        final UUID profileId = uuid;
        final GameProfile profile = new GameProfile(profileId, username);
        final Identifier defaultPath = DefaultPlayerSkin.get(profileId).body().texturePath();

        client.getSkinManager().get(profile).whenComplete((opt, err) -> {
            if (err == null && opt != null && opt.isPresent()) {
                PlayerSkin skin = opt.get();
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

    private static void uploadRemoteAvatar(Minecraft client, byte[] bytes) {
        try (InputStream in = new ByteArrayInputStream(bytes)) {
            NativeImage img = NativeImage.read(in);
            remoteW = img.getWidth();
            remoteH = img.getHeight();
            DynamicTexture tex = new LinearAvatarTexture("jayver_account_avatar", img);
            client.getTextureManager().register(REMOTE_AVATAR_ID, tex);
            remoteTextureId = REMOTE_AVATAR_ID;
        } catch (Exception ignored) {
            remoteFailed = true;
        }
    }

    private static final class LinearAvatarTexture extends DynamicTexture {
        LinearAvatarTexture(String label, NativeImage image) {
            super(() -> label, image);
            this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }
}
