package dev.jayver.client.core.fairplay;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * A per-server restriction rule: modules that must be disabled while the player is
 * connected to a matching server address.
 *
 * <p>Matching is host-based and subdomain-safe: a rule for {@code hypixel.net}
 * matches {@code hypixel.net} and {@code status.hypixel.net} but never
 * {@code hypixel.net.evil.example}.</p>
 */
public final class ServerRule {

    private final String host;
    private final Set<String> restrictedModuleIds;
    private final String reason;

    public ServerRule(String host, Set<String> restrictedModuleIds, String reason) {
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("host must not be blank");
        }
        this.host = host.toLowerCase(Locale.ROOT).trim();
        Objects.requireNonNull(restrictedModuleIds, "restrictedModuleIds");
        if (restrictedModuleIds.isEmpty()) {
            throw new IllegalArgumentException("restrictedModuleIds must not be empty");
        }
        this.restrictedModuleIds = Collections.unmodifiableSet(new LinkedHashSet<>(restrictedModuleIds));
        this.reason = reason == null || reason.isBlank() ? "Server policy" : reason;
    }

    public String host() {
        return host;
    }

    public Set<String> restrictedModuleIds() {
        return restrictedModuleIds;
    }

    public String reason() {
        return reason;
    }

    /** Subdomain-safe host match. */
    public boolean matches(String serverAddress) {
        if (serverAddress == null || serverAddress.isBlank()) {
            return false;
        }
        String normalized = normalizeAddress(serverAddress);
        return normalized.equals(host) || normalized.endsWith("." + host);
    }

    /** Strips brackets, port and trailing dot from a server address. */
    public static String normalizeAddress(String serverAddress) {
        String value = serverAddress.trim().toLowerCase(Locale.ROOT);
        if (value.startsWith("[")) {
            int end = value.indexOf(']');
            if (end > 0) {
                value = value.substring(0, end);
            }
        } else {
            int colon = value.lastIndexOf(':');
            if (colon > 0 && value.indexOf(':') == colon) {
                value = value.substring(0, colon); // host:port (not a bare IPv6 address)
            }
        }
        while (value.endsWith(".")) {
            value = value.substring(0, value.length() - 1);
        }
        return value;
    }

    @Override
    public String toString() {
        return "ServerRule[" + host + " -> " + restrictedModuleIds + "]";
    }
}
