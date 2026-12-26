package dev.jayver.client.core.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Pure-Java static multi-background selector for secondary menus and loading
 * screens. The animated title video ({@code title_bg.jvf}) is exclusive to
 * {@code JayverTitleScreen} and is never included in this pool.
 */
public final class BackgroundPool {

    public static final String MODE_RANDOM = "Random";

    private BackgroundPool() {
    }

    /**
     * Resolves which static background id should be active for this session.
     * Avoids repeating {@code lastRandom} when {@code mode} is {@code "Random"}
     * and two or more static backgrounds exist.
     */
    public static String pickStatic(List<String> candidates, String mode, String lastRandom, Random rng) {
        if (candidates == null || candidates.isEmpty()) {
            return null;
        }
        if (mode != null && !mode.isBlank()
                && !MODE_RANDOM.equalsIgnoreCase(mode)
                && !"Animated".equalsIgnoreCase(mode)) {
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

    /** Cycles through {@code Random -> each static background -> Random}. */
    public static String nextMode(List<String> candidates, String currentMode) {
        List<String> modes = allModes(candidates);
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

    public static List<String> allModes(List<String> candidates) {
        List<String> modes = new ArrayList<>();
        modes.add(MODE_RANDOM);
        if (candidates != null) {
            modes.addAll(candidates);
        }
        return modes;
    }

    /** Friendly label for settings rows and captions. */
    public static String displayName(String key) {
        if (key == null || key.isBlank()
                || MODE_RANDOM.equalsIgnoreCase(key)
                || "Animated".equalsIgnoreCase(key)) {
            return MODE_RANDOM;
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
