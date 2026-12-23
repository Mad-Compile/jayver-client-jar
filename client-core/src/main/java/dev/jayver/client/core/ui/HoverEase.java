package dev.jayver.client.core.ui;

import java.util.HashMap;
import java.util.Map;

/**
 * Per-key, time-based hover progress with cubic-bezier easing: a key's value
 * glides between 0 and 1 whenever its hovered state flips, independent of
 * frame rate. Keys are stable identities (button labels, widget ids).
 *
 * <p>Typical use: keep one instance per screen, call
 * {@link #progress(String, boolean, long)} every frame while drawing, and
 * feed the result into a colour lerp.</p>
 */
public final class HoverEase {

    private static final class Track {
        float value;
        float from;
        long startMs;
        boolean target;
        boolean initialised;
    }

    private final Ease ease;
    private final Map<String, Track> tracks = new HashMap<>();

    public HoverEase(Ease ease) {
        if (ease == null) {
            throw new NullPointerException("ease");
        }
        this.ease = ease;
    }

    /**
     * @param key     stable identity of the control
     * @param hovered whether the pointer is over the control this frame
     * @param nowMs   monotonic time (e.g. {@link System#nanoTime()}/1_000_000)
     * @return eased hover progress in 0..1 (0 = resting, 1 = hovered)
     */
    public float progress(String key, boolean hovered, long nowMs) {
        Track track = tracks.get(key);
        if (track == null) {
            track = new Track();
            tracks.put(key, track);
        }
        if (!track.initialised || track.target != hovered) {
            track.from = track.value;
            track.target = hovered;
            track.startMs = nowMs;
            track.initialised = true;
        }
        float elapsed = (nowMs - track.startMs) / (float) ease.durationMs();
        if (elapsed >= 1f) {
            track.value = track.target ? 1f : 0f;
        } else {
            float target = track.target ? 1f : 0f;
            track.value = track.from + (target - track.from) * ease.apply(elapsed);
        }
        return track.value;
    }

    /** Current (un-eased-transition) value without advancing time — for hit tests. */
    public float current(String key) {
        Track track = tracks.get(key);
        return track == null ? 0f : track.value;
    }
}
