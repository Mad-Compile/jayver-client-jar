package dev.jayver.client.fabric26.freelook;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

/**
 * Runtime state for the Freelook camera orbit.
 *
 * <p>While active the mouse look input is cancelled (the player never turns),
 * the camera keeps the orbit yaw/pitch applied by the {@code Camera} mixin,
 * and the vanilla camera type is forced to third person so the camera pulls
 * back. {@link #end} restores the exact previous camera type.</p>
 */
public final class FreelookState {

    private static volatile boolean active;
    private static float yaw;
    private static float pitch;
    private static CameraType backup = CameraType.FIRST_PERSON;
    private static double sensitivity = 1.0;

    private FreelookState() {
    }

    public static boolean active() {
        return active;
    }

    public static float yaw() {
        return yaw;
    }

    public static float pitch() {
        return pitch;
    }

    public static void begin(Minecraft client, double moduleSensitivity) {
        if (active || client == null || client.player == null || client.options == null) {
            return;
        }
        backup = client.options.getCameraType();
        yaw = client.player.getYRot();
        pitch = client.player.getXRot();
        sensitivity = moduleSensitivity;
        active = true;
        client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
    }

    public static void end(Minecraft client) {
        if (!active) {
            return;
        }
        active = false;
        if (client != null && client.options != null) {
            client.options.setCameraType(backup);
        }
    }

    /**
     * Applies raw cursor deltas to the orbit while active. Called from the
     * {@code MouseHandler#handleAccumulatedMovement} mixin, which also zeroes
     * the accumulated deltas so no player rotation leaks through.
     */
    public static void applyLook(double deltaX, double deltaY, double mouseSensitivity) {
        if (!active) {
            return;
        }
        double k = (0.05 + mouseSensitivity * 0.13) * sensitivity;
        yaw += (float) (deltaX * k);
        pitch += (float) (deltaY * k);
        pitch = (float) Math.max(-90.0, Math.min(90.0, pitch));
        yaw = (float) (((yaw % 360.0) + 360.0) % 360.0);
    }
}
