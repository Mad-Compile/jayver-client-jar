package dev.jayver.client.core.modules;

/**
 * Base contract for every Jayver client module.
 *
 * <p>A module has a stable {@link #id() id}, a display name, a description, a typed
 * {@link ModuleSettings settings} bag and an enabled flag. Subclasses override
 * {@link #onEnable()} / {@link #onDisable()} to attach and detach their behaviour;
 * the Fabric adapter owns the actual hooks (keybinds, mixins, events) and simply
 * calls {@link #setEnabled(boolean)}.</p>
 */
public abstract class ClientModule {

    private final String id;
    private final String name;
    private final String description;
    private final ModuleCategory category;
    private final ModuleSettings settings = new ModuleSettings();

    private volatile boolean enabled;

    protected ClientModule(String id, String name, String description) {
        this(id, name, description, ModuleCategory.QOL);
    }

    protected ClientModule(String id, String name, String description, ModuleCategory category) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("module id must not be blank");
        }
        this.id = id;
        this.name = name == null ? id : name;
        this.description = description == null ? "" : description;
        this.category = category == null ? ModuleCategory.QOL : category;
    }

    /** Stable identifier used in config files and the JCIP protocol. */
    public final String id() {
        return id;
    }

    public final String name() {
        return name;
    }

    public final String description() {
        return description;
    }

    public final ModuleCategory category() {
        return category;
    }

    public final ModuleSettings settings() {
        return settings;
    }

    public final boolean isEnabled() {
        return enabled;
    }

    /**
     * Enables or disables the module, firing {@link #onEnable()} / {@link #onDisable()}
     * only on an actual state change.
     */
    public final void setEnabled(boolean value) {
        if (this.enabled == value) {
            return;
        }
        this.enabled = value;
        if (value) {
            onEnable();
        } else {
            onDisable();
        }
    }

    public final void toggle() {
        setEnabled(!enabled);
    }

    /** Called when the module is switched on. */
    protected void onEnable() {
    }

    /** Called when the module is switched off. Must fully restore vanilla state. */
    protected void onDisable() {
    }

    @Override
    public final String toString() {
        return "ClientModule[" + id + (enabled ? ", enabled" : "") + "]";
    }
}
