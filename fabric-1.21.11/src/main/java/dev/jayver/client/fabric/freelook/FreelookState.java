package dev.jayver.client.fabric.freelook;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;

/**
 * Runtime state for Freelook camera orbit and Snaplook 180° rear view (Yarn 1.21.11).
 */
public final class FreelookState {

    private static volatile boolean freelookActive;
    private static volatile boolean snaplookActive;
    private static float yaw;
    private static float pitch;
    private static Perspective backup = Perspective.FIRST_PERSON;
    private static double sensitivity = 1.0;
    private static boolean invertY;

    private FreelookState() {
    }

    public static boolean active() {
        return freelookActive;
    }

    public static boolean snaplookActive() {
        return snaplookActive;
    }

    public static float yaw() {
        return yaw;
    }

    public static float pitch() {
        return pitch;
    }

    public static void begin(MinecraftClient client, double moduleSensitivity, boolean moduleInvertY) {
        if (freelookActive || client == null || client.player == null || client.options == null) {
            return;
        }
        if (snaplookActive) {
            endSnaplook(client);
        }
        backup = client.options.getPerspective();
        yaw = client.player.getYaw();
        pitch = client.player.getPitch();
        sensitivity = moduleSensitivity;
        invertY = moduleInvertY;
        freelookActive = true;
        client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
    }

    public static void end(MinecraftClient client) {
        if (!freelookActive) {
            return;
        }
        freelookActive = false;
        if (client != null && client.options != null) {
            client.options.setPerspective(backup);
        }
    }

    public static void beginSnaplook(MinecraftClient client) {
        if (snaplookActive || freelookActive || client == null || client.player == null || client.options == null) {
            return;
        }
        backup = client.options.getPerspective();
        snaplookActive = true;
        client.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
    }

    public static void endSnaplook(MinecraftClient client) {
        if (!snaplookActive) {
            return;
        }
        snaplookActive = false;
        if (client != null && client.options != null) {
            client.options.setPerspective(backup);
        }
    }

    public static void applyLook(double deltaX, double deltaY, double mouseSensitivity) {
        if (!freelookActive) {
            return;
        }
        double k = (0.05 + mouseSensitivity * 0.13) * sensitivity;
        yaw += (float) (deltaX * k);
        pitch += (float) ((invertY ? -deltaY : deltaY) * k);
        pitch = (float) Math.max(-90.0, Math.min(90.0, pitch));
        yaw = (float) (((yaw % 360.0) + 360.0) % 360.0);
    }
}
