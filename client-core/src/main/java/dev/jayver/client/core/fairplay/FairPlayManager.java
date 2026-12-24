package dev.jayver.client.core.fairplay;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleRegistry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Tracks per-server module restrictions (for example disabling Freelook on
 * competitive servers) and cleanly restores the user's state on disconnect.
 *
 * <p>Usage is a simple join/disconnect pair:</p>
 * <pre>
 *   fairPlay.onJoin(address);   // forces restricted modules off, remembers prior state
 *   fairPlay.onDisconnect();    // restores exactly what the user had before
 * </pre>
 *
 * <p>While a restriction is active the affected module ids are <em>locked</em>:
 * the overlay and the JCIP {@code module/set} handler consult
 * {@link #isLocked(String)} and refuse to re-enable them, surfacing the quiet
 * {@link #notice()} instead.</p>
 */
public final class FairPlayManager {

    private final ModuleRegistry registry;
    private final List<ServerRule> rules = new ArrayList<>();

    private String activeAddress;
    private final Map<String, Boolean> userStateBefore = new LinkedHashMap<>();
    private final Set<String> lockedModules = new LinkedHashSet<>();
    private String notice;

    public FairPlayManager(ModuleRegistry registry) {
        if (registry == null) {
            throw new NullPointerException("registry");
        }
        this.registry = registry;
    }

    /** A conservative default rule set shipped with the client. */
    public static FairPlayManager withDefaults(ModuleRegistry registry) {
        FairPlayManager manager = new FairPlayManager(registry);
        manager.addRule(new ServerRule(
                "hypixel.net",
                Set.of("freelook", "snaplook"),
                "Freelook and Snaplook are restricted on competitive servers"));
        return manager;
    }

    public void addRule(ServerRule rule) {
        if (rule != null) {
            rules.add(rule);
        }
    }

    public List<ServerRule> rules() {
        return Collections.unmodifiableList(rules);
    }

    /**
     * Applies every matching rule for the server the player just joined.
     * Restricted modules are switched off and their previous state recorded.
     *
     * @return {@code true} if at least one module was restricted
     */
    public boolean onJoin(String serverAddress) {
        onDisconnect(); // always start from a clean slate
        String normalized = ServerRule.normalizeAddress(serverAddress == null ? "" : serverAddress);

        Set<String> restricted = new LinkedHashSet<>();
        String reason = null;
        for (ServerRule rule : rules) {
            if (rule.matches(normalized)) {
                restricted.addAll(rule.restrictedModuleIds());
                if (reason == null) {
                    reason = rule.reason();
                }
            }
        }
        if (restricted.isEmpty()) {
            return false;
        }

        this.activeAddress = normalized;
        boolean anyDisabled = false;
        for (String moduleId : restricted) {
            Optional<ClientModule> module = registry.get(moduleId);
            if (module.isEmpty()) {
                continue;
            }
            lockedModules.add(moduleId);
            boolean wasEnabled = module.get().isEnabled();
            userStateBefore.put(moduleId, wasEnabled);
            if (wasEnabled) {
                module.get().setEnabled(false);
                anyDisabled = true;
            }
        }
        this.notice = lockedModules.isEmpty() ? null : reason;
        return anyDisabled || !lockedModules.isEmpty();
    }

    /** Restores the user's pre-join state and clears all locks. */
    public void onDisconnect() {
        for (Map.Entry<String, Boolean> entry : userStateBefore.entrySet()) {
            if (Boolean.TRUE.equals(entry.getValue())) {
                registry.get(entry.getKey()).ifPresent(module -> module.setEnabled(true));
            }
        }
        userStateBefore.clear();
        lockedModules.clear();
        activeAddress = null;
        notice = null;
    }

    /** {@code true} while connected to a server that restricts the module. */
    public boolean isLocked(String moduleId) {
        return lockedModules.contains(moduleId);
    }

    public boolean isOnRestrictedServer() {
        return activeAddress != null;
    }

    public String activeAddress() {
        return activeAddress;
    }

    /** Quiet, monochrome notice to show in-game while a restriction is active. */
    public String notice() {
        return notice;
    }

    public Set<String> lockedModules() {
        return Collections.unmodifiableSet(lockedModules);
    }
}
