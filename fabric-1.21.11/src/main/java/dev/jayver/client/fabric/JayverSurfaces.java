package dev.jayver.client.fabric;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.io.ByteArrayInputStream;
import java.util.Base64;

/**
 * Dense matte obsidian 9-slice surfaces (4x supersampled SDF, zero glass glare,
 * crisp 1px subtle border) registered lazily once on the render thread.
 */
public final class JayverSurfaces {

    public static final int PILL_TEX = 32;
    public static final int PILL_TEX_R = 8;
    public static final int PILL_R = 5;

    public static final int CARD_TEX = 40;
    public static final int CARD_TEX_R = 10;
    public static final int CARD_R = 7;

    public static final int HUD_TEX = 24;
    public static final int HUD_TEX_R = 6;
    public static final int HUD_R = 4;

    private static final String B64_PILL_IDLE = "iVBORw0KGgoAAAANSUhEUgAAACAAAAAgCAYAAABzenr0AAABMElEQVR42u3XMU4CURAG4H9m3u6SRQwmGg+AYOQglsYr2Bha"
            + "ekt6W2JjvIGnwQhyAmOgYeO6781YgImVlbs0709e/X+ZV/0EgAFob3BxTUS3GrQPWIJaQhULL8zsYTl/eQbABABng+HYe39X"
            + "FJtP78OXmVot9cTknKR53m455yZv89k99c6HV6Hyj+v1ah1UTZgZNSaoqjBTt3vUlcTdMAGjotiUTZQDgDBzULWi2JQEjFhD"
            + "6HsfyibKfyO8D6WG0GcASV1//ld2nQljz4mACIiACIiACIiACIiACGAAFdF2ITWZXWfFLLJwTrKgqk2VB1V1TjIWWbAB0zxv"
            + "Z8JMTSB+plmetzMDprL6eH89Pjmt0jS7hBmZQbcnon9/zEJZmrY6ncMD59xkOZ890b7n+TcR64+HTke02QAAAABJRU5ErkJg"
            + "gg==";
    private static final String B64_PILL_HOVER = "iVBORw0KGgoAAAANSUhEUgAAACAAAAAgCAYAAABzenr0AAABX0lEQVR42u3XsWoVURAG4H/mzPHscq8gdwVRRBuR61tIMKCk"
            + "Nc8haU0d22DpM6QWBYP6FJpCFMXSvdjtrmfOjE26FGnukub88Nf/V0wzBIAB2M7u3r5beZFVHwGImCc5inwlDq8/fnh7AoAJ"
            + "AB4/efZyGqejP/1mGodxcrgDtOVtB4GoaZt0s1ul1KTDz6fvXtHO7tPnw/Dv5Oev339zVguBA2ZMKVZiFL5/7+6Ntr22z2Y4"
            + "6PvNpKoWowQiwpyNUYKqWt9vJjMcsKquh2GcmDm4O+aOu4OZwzCMk6quGUB0YP7lCxcBBxAZV5wKqIAKqIAKqIAKqIAKqAAG"
            + "kGn7b9ClOd/MLCJnbdskMytE8zuICGZW2rZJInLGzDjuulUSEc5Zi7tjzuasRUS461aJGcfhx/dvXx48XOflYrFnbuxmhZnA"
            + "HMDMWywhcKDl9UV75/atZWrS4afT92/oqt/z/6me3A9Tor/1AAAAAElFTkSuQmCC";
    private static final String B64_CARD_IDLE = "iVBORw0KGgoAAAANSUhEUgAAACgAAAAoCAYAAACM/rhtAAABhklEQVR42u3ZMWobQRgF4Pf+0Y53iwipsElcC4GTSmcImLQ5"
            + "hMEHSJEjuHZl4kOk9yVUGYMjyAESWUIutDvy/i+FA3YTXATWW8ybbqqPx1RvCIAABACTyYdj0k9a95mEIToMiU0wm0t2uVhc"
            + "Xz1dAwbAJtOjs116OKmbraWUtnJ5p0CjxRircq/yIg4uF7c3XwF4AKDJ9P1ZSunLer26Syk1kgCAQnfH3T2lVDdNvSuK4nj/"
            + "4F11t/x1xen06GOTHr6v1qt7yY0k8YqRJNJ8PBq/2YuDz9YKp3W9hXuL18Y9PjrSvUVdb9EKp6ZWs7RLNUlDT0LS0i7VajUz"
            + "QUO5vA/tPW9RLhc07E1r/0oGZmAGZmAGZmAGZmAGZmAGZmAGZmAGZuB/AAluaDT9HQX7EEmi0QhujIHzWMRS6nZRfQHosYgl"
            + "A+cWiIuyrGAW0IcWJcksoCwrBOIiLJe/f+4fvB0XxeBT0zT37u54XMDYNUySmxlGo9FhjPH8x+3Nt96P6ETPvyH+AKqVEQS7"
            + "bLLFAAAAAElFTkSuQmCC";
    private static final String B64_CARD_HOVER = "iVBORw0KGgoAAAANSUhEUgAAACgAAAAoCAYAAACM/rhtAAABrUlEQVR42u3ZQYoTQRQG4P+9V3EynXYm054gEUHX2UsQMhiY"
            + "k8wiA14gNxCMOCcRgw5KLpALiJPcoKdHOm3G1HvlIiO4ciOkI9S/rc3HT9XmLwJAAAIADAZnQ4Wde7/pmVl7e7SLBDBz4Vxj"
            + "LuDLq6v30/sDovF4zLPZjOVB+vrHujq/yQspq2ptqoodhkUkTZLmSdbWw2ZyqT/LV/1+3wgAXpwO31TVerRYLr+rN4gwh93V"
            + "t60KCKpm4hjdTucoSZqTL5+mFzR4eXa6Wq2m14tlGQKYmclCQB1hIphZIII97nbSVqs1ZFUd5XlB3hvqxAGAbRsi7w15XpCq"
            + "jnjjfa+sqjsR5jpxfyJFmMuqutt43+Ng4dhUddd37u9vGmSqGiwcM/Y8ERiBERiBERiBERiBERiBERiBERiBERiB/wAkplsW"
            + "EbpfWfchBAQWEWK65YZz8zRJDlTNmGgPGiOomqVJctBwbs4iMsmydnCOYWahTuTvAdM5Rpa1g4hMZPHt6/WTp88epenD5zdF"
            + "sfZeAxNRHROw92osFLqdztFh0nz7+eOHd//FiL7X3xC/AG1S6mGem6UPAAAAAElFTkSuQmCC";
    private static final String B64_HUD_PILL = "iVBORw0KGgoAAAANSUhEUgAAABgAAAAYCAYAAADgdz34AAAA20lEQVR42u3WsUoDQRAG4P+f9bJhxICmEASbwxQBzVv5Dj6C"
            + "8RXyVrGwEFKms4lxyXrcjIWNlc3edfvDtPPB38wQANp2uQD7J3N/gHuDkpCdkK/w8Lzbvb2zbZcLR79JKd3knD8d8KL9AGOM"
            + "F6q6J8JjuLyav6SU7o/p6wOkOH6Fksnf+UjwejJpbsXcVqecDyKhrJo/EQnNKeeDua2kuPP/4t4IRk4FKlCBClRgGIDsRttO"
            + "diKU7TTGmVk/GGTWd9MYZ0LZnsFlrap3AAY7+qrnc1Xdw2XNsd+WH5Fvbvt29ForAAAAAElFTkSuQmCC";

    private static Identifier pillIdle;
    private static Identifier pillHover;
    private static Identifier cardIdle;
    private static Identifier cardHover;
    private static Identifier hudPill;

    private JayverSurfaces() {
    }

    public static Identifier pillIdle() {
        if (pillIdle == null) {
            pillIdle = register("dynamic/surface_pill_idle", "jayver_pill_idle", B64_PILL_IDLE);
        }
        return pillIdle;
    }

    public static Identifier pillHover() {
        if (pillHover == null) {
            pillHover = register("dynamic/surface_pill_hover", "jayver_pill_hover", B64_PILL_HOVER);
        }
        return pillHover;
    }

    public static Identifier cardIdle() {
        if (cardIdle == null) {
            cardIdle = register("dynamic/surface_card_idle", "jayver_card_idle", B64_CARD_IDLE);
        }
        return cardIdle;
    }

    public static Identifier cardHover() {
        if (cardHover == null) {
            cardHover = register("dynamic/surface_card_hover", "jayver_card_hover", B64_CARD_HOVER);
        }
        return cardHover;
    }

    public static Identifier hudPill() {
        if (hudPill == null) {
            hudPill = register("dynamic/surface_hud_pill", "jayver_hud_pill", B64_HUD_PILL);
        }
        return hudPill;
    }

    private static Identifier register(String path, String label, String b64) {
        Identifier id = Identifier.of("jayver", path);
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) {
            return id;
        }
        try (ByteArrayInputStream in = new ByteArrayInputStream(Base64.getDecoder().decode(b64))) {
            NativeImage img = NativeImage.read(in);
            client.getTextureManager().registerTexture(id, new LinearSurfaceTexture(label, img));
        } catch (Exception ignored) {
        }
        return id;
    }

    private static final class LinearSurfaceTexture extends NativeImageBackedTexture {
        LinearSurfaceTexture(String label, NativeImage image) {
            super(() -> label, image);
            this.sampler = RenderSystem.getSamplerCache().get(
                    AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
                    FilterMode.LINEAR, FilterMode.LINEAR, false);
        }
    }
}
