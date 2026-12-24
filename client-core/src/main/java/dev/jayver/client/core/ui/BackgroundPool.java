package dev.jayver.client.core.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Pure-Java multi-background selector for the Jayver Client random static
 * background pool. Avoids repeating the previous session's random pick when
 * two or more static backgrounds are available.
 */
public final class BackgroundPool {

    public static final String MODE_RANDOM = "Random";
    public static final String MODE_ANIMATED = "Animated";

    private BackgroundPool() {
    }

    /**
     * Resolves which static background id should be active for this session.
     *
     * @param candidates ordered list of discovered static background keys
     * @param mode       configured mode ({@code "Random"} or a specific key)
     * @param lastRandom previous session's randomly chosen key (may be blank/null)
     * @param rng        random source for deterministic testing
     * @return chosen background key, or {@code null} when {@code candidates} is empty
     */
    public static String pickStatic(List<String> candidates, String mode, String lastRandom, Random rng) {
        if (candidates == null || candidates.isEmpty()) {
            return null;
        }
        if (mode != null && !mode.isBlank()
                && !MODE_RANDOM.equalsIgnoreCase(mode)
                && !MODE_ANIMATED.equalsIgnoreCase(mode)) {
            for (String candidate : candidates) {
                if (candidate.equalsIgnoreCase(mode) || displayName(candidate).equalsIgnoreCase(mode)) {
                    return candidate;
                }
            }
        }
        if (candidates.size() == 1) {
            return candidates.get(0);
        }
        List<String> eligible = new ArrayList<>(candidates.size());
        for (String c : candidates) {
            if (!c.equalsIgnoreCase(lastRandom == null ? "" : lastRandom)) {
                eligible.add(c);
            }
        }
        List<String> source = eligible.isEmpty() ? candidates : eligible;
        return source.get(rng.nextInt(source.size()));
    }

    /** Cycles through {@code Random -> [Animated if present] -> each static background -> Random}. */
    public static String nextMode(List<String> candidates, boolean hasAnimated, String currentMode) {
        List<String> modes = allModes(candidates, hasAnimated);
        if (modes.isEmpty()) {
            return MODE_RANDOM;
        }
        int idx = -1;
        for (int i = 0; i < modes.size(); i++) {
            if (modes.get(i).equalsIgnoreCase(currentMode)) {
                idx = i;
                break;
            }
        }
        return modes.get((idx + 1) % modes.size());
    }

    public static List<String> allModes(List<String> candidates, boolean hasAnimated) {
        List<String> modes = new ArrayList<>();
        modes.add(MODE_RANDOM);
        if (hasAnimated) {
            modes.add(MODE_ANIMATED);
        }
        if (candidates != null) {
            modes.addAll(candidates);
        }
        return modes;
    }

    /** Friendly label for settings rows and captions. */
    public static String displayName(String key) {
        if (key == null || key.isBlank() || MODE_RANDOM.equalsIgnoreCase(key)) {
            return MODE_RANDOM;
        }
        if (MODE_ANIMATED.equalsIgnoreCase(key)) {
            return "Animated Duel";
        }
        String name = key;
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        if (name.toLowerCase(Locale.ROOT).endsWith(".png")) {
            name = name.substring(0, name.length() - 4);
        }
        if (name.equalsIgnoreCase("menu_bg")) {
            return "Obsidian";
        }
        if (name.toLowerCase(Locale.ROOT).startsWith("client-bg")) {
            String suffix = name.substring("client-bg".length());
            if (!suffix.isEmpty()) {
                return "Scene " + suffix.replace('-', ' ').trim();
            }
            return "Scene";
        }
        return name.replace('_', ' ').replace('-', ' ');
    }
}
