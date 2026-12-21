package dev.jayver.client.core.modules;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Registry of all client modules, keyed by stable id.
 *
 * <p>Registration order is preserved so overlays and the JCIP {@code client/hello}
 * snapshot stay deterministic.</p>
 */
public final class ModuleRegistry {

    private final Map<String, ClientModule> modules = new LinkedHashMap<>();

    /**
     * Registers a module.
     *
     * @throws IllegalStateException if the id is already registered
     */
    public void register(ClientModule module) {
        if (module == null) {
            throw new NullPointerException("module");
        }
        if (modules.putIfAbsent(module.id(), module) != null) {
            throw new IllegalStateException("duplicate module id '" + module.id() + "'");
        }
    }

    public Optional<ClientModule> get(String id) {
        return Optional.ofNullable(modules.get(id));
    }

    public boolean contains(String id) {
        return modules.containsKey(id);
    }

    public Collection<ClientModule> all() {
        return Collections.unmodifiableCollection(modules.values());
    }

    /**
     * Convenience for {@code module/set} style updates.
     *
     * @return {@code true} if the module exists and the state changed
     */
    public boolean setEnabled(String id, boolean enabled) {
        ClientModule module = modules.get(id);
        if (module == null) {
            return false;
        }
        boolean before = module.isEnabled();
        module.setEnabled(enabled);
        return before != enabled;
    }

    public int size() {
        return modules.size();
    }
}
