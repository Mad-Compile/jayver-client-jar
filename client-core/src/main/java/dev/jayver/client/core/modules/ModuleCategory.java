package dev.jayver.client.core.modules;

/**
 * Display categories used by the Jayver overlay filter bar.
 */
public enum ModuleCategory {
    PERFORMANCE("Performance"),
    COMBAT("Combat"),
    MOVEMENT("Movement"),
    VISUAL("Visual"),
    HUD("HUD"),
    QOL("QoL");

    private final String label;

    ModuleCategory(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
