package dev.jayver.client.core.modules;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Typed, per-module settings container.
 *
 * <p>Settings are declared up front with a default value (and, for numbers, an
 * optional range). Values are stored as plain {@link Boolean}, {@link Integer},
 * {@link Double} and {@link String} objects so the whole map serializes cleanly
 * through Gson without adapters.</p>
 */
public final class ModuleSettings {

    /** Kinds a setting can take. */
    public enum Kind { BOOLEAN, INT, DOUBLE, STRING, COLOR }

    /** Immutable descriptor describing one declared setting. */
    public record Descriptor(String key, Kind kind, Object defaultValue, double min, double max,
                             java.util.List<String> choices) {
        /** Compact constructor: plain string settings carry no choice list. */
        public Descriptor {
            choices = choices == null ? java.util.List.of() : java.util.List.copyOf(choices);
        }
    }

    private final Map<String, Descriptor> descriptors = new LinkedHashMap<>();
    private final Map<String, Object> values = new LinkedHashMap<>();

    public void defineBoolean(String key, boolean defaultValue) {
        define(new Descriptor(key, Kind.BOOLEAN, defaultValue, 0.0, 0.0, java.util.List.of()));
    }

    public void defineInt(String key, int defaultValue, int min, int max) {
        if (min > max) {
            throw new IllegalArgumentException("min > max for setting " + key);
        }
        define(new Descriptor(key, Kind.INT, defaultValue, min, max, java.util.List.of()));
        values.put(key, clampInt(defaultValue, min, max));
    }

    public void defineDouble(String key, double defaultValue, double min, double max) {
        if (min > max) {
            throw new IllegalArgumentException("min > max for setting " + key);
        }
        define(new Descriptor(key, Kind.DOUBLE, defaultValue, min, max, java.util.List.of()));
        values.put(key, clampDouble(defaultValue, min, max));
    }

    public void defineString(String key, String defaultValue) {
        define(new Descriptor(key, Kind.STRING, defaultValue, 0.0, 0.0, java.util.List.of()));
    }

    /** Declares an ARGB color setting stored as an integer (also accepts hex strings). */
    public void defineColor(String key, int defaultArgb) {
        define(new Descriptor(key, Kind.COLOR, defaultArgb, Integer.MIN_VALUE, Integer.MAX_VALUE, java.util.List.of()));
    }

    /**
     * Declares a string setting restricted to a fixed set of values (for
     * example {@code time_changer} mode = Vanilla / Dawn / Noon / Sunset /
     * Midnight). The overlay renders these as a click-to-cycle control.
     */
    public void defineChoice(String key, String defaultValue, String... choices) {
        if (choices == null || choices.length == 0) {
            throw new IllegalArgumentException("choices must not be empty for setting " + key);
        }
        java.util.List<String> allowed = java.util.List.of(choices);
        if (!allowed.contains(defaultValue)) {
            throw new IllegalArgumentException("default '" + defaultValue + "' not among choices for " + key);
        }
        define(new Descriptor(key, Kind.STRING, defaultValue, 0.0, 0.0, allowed));
    }

    private void define(Descriptor descriptor) {
        if (descriptors.putIfAbsent(descriptor.key(), descriptor) != null) {
            throw new IllegalStateException("duplicate setting '" + descriptor.key() + "'");
        }
        values.put(descriptor.key(), descriptor.defaultValue());
    }

    public boolean getBoolean(String key) {
        Object value = values.get(key);
        return value instanceof Boolean b && b;
    }

    public int getInt(String key) {
        Object value = values.get(key);
        return value instanceof Integer i ? i : 0;
    }

    public int getColor(String key) {
        Object value = values.get(key);
        if (value instanceof Number n) {
            return n.intValue();
        }
        return 0xFFFFFFFF;
    }

    public double getDouble(String key) {
        Object value = values.get(key);
        return value instanceof Double d ? d : 0.0;
    }

    public String getString(String key) {
        Object value = values.get(key);
        return value instanceof String s ? s : "";
    }

    /**
     * Sets a value with type checking and range clamping.
     *
     * @return {@code true} if the value was accepted (unknown keys are ignored)
     */
    public boolean set(String key, Object value) {
        Descriptor descriptor = descriptors.get(key);
        if (descriptor == null || value == null) {
            return false;
        }
        try {
            switch (descriptor.kind()) {
                case BOOLEAN -> values.put(key, value instanceof Boolean b ? b : Boolean.parseBoolean(value.toString()));
                case INT -> {
                    int raw = value instanceof Integer i ? i : (int) Double.parseDouble(value.toString());
                    values.put(key, clampInt(raw, (int) descriptor.min(), (int) descriptor.max()));
                }
                case DOUBLE -> {
                    double raw = value instanceof Number n ? n.doubleValue() : Double.parseDouble(value.toString());
                    values.put(key, clampDouble(raw, descriptor.min(), descriptor.max()));
                }
                case COLOR -> {
                    if (value instanceof Number n) {
                        values.put(key, n.intValue());
                    } else {
                        String hex = value.toString().trim();
                        if (hex.startsWith("#")) {
                            hex = hex.substring(1);
                        } else if (hex.startsWith("0x") || hex.startsWith("0X")) {
                            hex = hex.substring(2);
                        }
                        if (hex.length() == 6) {
                            values.put(key, (int) (0xFF000000L | Long.parseLong(hex, 16)));
                        } else if (hex.length() == 8) {
                            values.put(key, (int) Long.parseLong(hex, 16));
                        } else {
                            return false;
                        }
                    }
                }
                case STRING -> {
                    String text = value.toString();
                    List<String> choices = descriptor.choices();
                    if (!choices.isEmpty() && !choices.contains(text)) {
                        return false;
                    }
                    values.put(key, text);
                }
            }
            return true;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    /** Applies a persisted map, skipping unknown or malformed entries. */
    public void loadFrom(Map<String, ?> persisted) {
        if (persisted == null) {
            return;
        }
        for (Map.Entry<String, ?> entry : persisted.entrySet()) {
            set(entry.getKey(), entry.getValue());
        }
    }

    public Set<String> keys() {
        return Collections.unmodifiableSet(descriptors.keySet());
    }

    public Map<String, Descriptor> descriptors() {
        return Collections.unmodifiableMap(descriptors);
    }

    /** Live view of current values (defensive copy on {@link #toMap()}). */
    public Map<String, Object> toMap() {
        return new LinkedHashMap<>(values);
    }

    /** Snapshot of the declared defaults (used by layout/settings resets). */
    public Map<String, Object> defaults() {
        Map<String, Object> defaults = new LinkedHashMap<>();
        for (Descriptor descriptor : descriptors.values()) {
            defaults.put(descriptor.key(), descriptor.defaultValue());
        }
        return defaults;
    }

    public Set<String> keysView() {
        return new LinkedHashSet<>(descriptors.keySet());
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clampDouble(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
