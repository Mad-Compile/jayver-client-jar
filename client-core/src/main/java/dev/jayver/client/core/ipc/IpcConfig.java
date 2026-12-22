package dev.jayver.client.core.ipc;

import java.util.Optional;

/**
 * Connection settings for the Jayver IPC channel, read from the system properties
 * the launcher injects:
 *
 * <pre>
 *   -Djayver.ipc.port=&lt;localhost_port&gt;
 *   -Djayver.ipc.token=&lt;one_time_bearer_token&gt;
 *   -Djayver.instance.id=&lt;uuid&gt;
 *   -Djayver.launcher.version=&lt;semver&gt;
 * </pre>
 *
 * <p>If the port or the token is missing the client runs standalone: no socket is
 * opened, no reconnect loop starts, and exactly one info line is logged by
 * {@link JayverIpcClient}.</p>
 */
public final class IpcConfig {

    public static final String PORT_PROPERTY = "jayver.ipc.port";
    public static final String TOKEN_PROPERTY = "jayver.ipc.token";
    public static final String INSTANCE_ID_PROPERTY = "jayver.instance.id";
    public static final String LAUNCHER_VERSION_PROPERTY = "jayver.launcher.version";

    public static final String DEFAULT_HOST = "127.0.0.1";
    public static final int DEFAULT_PORT = 0;

    private final String host;
    private final int port;
    private final String token;
    private final String instanceId;
    private final String launcherVersion;

    public IpcConfig(String host, int port, String token, String instanceId, String launcherVersion) {
        if (port <= 0 || port > 65535) {
            throw new IllegalArgumentException("port out of range: " + port);
        }
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("token must not be blank");
        }
        this.host = host == null || host.isBlank() ? DEFAULT_HOST : host;
        this.port = port;
        this.token = token;
        this.instanceId = instanceId == null ? "" : instanceId;
        this.launcherVersion = launcherVersion == null ? "" : launcherVersion;
    }

    /**
     * Reads the launcher-injected system properties.
     *
     * @return empty when the port or token is missing/invalid → standalone mode
     */
    public static Optional<IpcConfig> fromSystemProperties() {
        String portValue = System.getProperty(PORT_PROPERTY);
        String token = System.getProperty(TOKEN_PROPERTY);
        if (portValue == null || portValue.isBlank() || token == null || token.isBlank()) {
            return Optional.empty();
        }
        int port;
        try {
            port = Integer.parseInt(portValue.trim());
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
        if (port <= 0 || port > 65535) {
            return Optional.empty();
        }
        return Optional.of(new IpcConfig(
                DEFAULT_HOST,
                port,
                token,
                System.getProperty(INSTANCE_ID_PROPERTY, ""),
                System.getProperty(LAUNCHER_VERSION_PROPERTY, "")));
    }

    public String host() {
        return host;
    }

    public int port() {
        return port;
    }

    public String token() {
        return token;
    }

    public String instanceId() {
        return instanceId;
    }

    public String launcherVersion() {
        return launcherVersion;
    }

    /** {@code ws://<host>:<port>/ipc} */
    public String endpointUri() {
        return "ws://" + host + ":" + port + "/ipc";
    }

    public String authorizationHeader() {
        return "Bearer " + token;
    }
}
