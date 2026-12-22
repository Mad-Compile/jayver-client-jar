package dev.jayver.client.core.ipc;

import com.google.gson.JsonObject;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/**
 * JCIP/1.0 client over {@code ws://127.0.0.1:<port>/ipc}.
 *
 * <p>Design constraints, all required by the launcher contract:</p>
 * <ul>
 *   <li>Zero external networking dependencies — Java's built-in
 *       {@link java.net.http.HttpClient} WebSocket.</li>
 *   <li>Runs entirely on a non-blocking <b>daemon</b> thread; the render thread
 *       only ever fires a non-blocking {@link #send(String)}.</li>
 *   <li>Silent reconnect with capped exponential backoff
 *       ({@code 2s → 5s → 15s → 30s}), reset after every successful connect.</li>
 *   <li>Clean JVM shutdown: a shutdown hook closes the socket and stops the loop;
 *       {@link #close()} removes the hook again.</li>
 *   <li>All sends run through one strictly ordered queue — the JDK WebSocket
 *       allows a single outstanding send and throws {@code Send pending} on
 *       any concurrent second send.</li>
 *   <li>Sends while disconnected are dropped — never queued, never thrown.</li>
 * </ul>
 */
public final class JayverIpcClient implements AutoCloseable {

    /** Receives decoded inbound frames and connection state changes. */
    public interface Listener {
        void onMessage(JsonObject message);

        default void onConnectionChanged(boolean connected) {
        }
    }

    private static final System.Logger LOG = System.getLogger("jayver.ipc");
    private static final long[] BACKOFF_MILLIS = {2_000L, 5_000L, 15_000L, 30_000L};

    private final IpcConfig config;
    private final Listener listener;
    private final Supplier<String> helloSupplier;

    private final HttpClient http;
    private final Thread worker;
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private final AtomicBoolean connected = new AtomicBoolean(false);
    private final Object signal = new Object();

    private volatile WebSocket webSocket;
    private final SerialSendQueue sendQueue = new SerialSendQueue();

    private JayverIpcClient(IpcConfig config, Listener listener, Supplier<String> helloSupplier) {
        this.config = config;
        this.listener = listener;
        this.helloSupplier = helloSupplier;
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        this.worker = new Thread(this::runLoop, "jayver-ipc");
        this.worker.setDaemon(true);
    }

    /**
     * Starts the client if IPC is configured; returns {@code empty} (after logging
     * exactly one info line) when running standalone.
     */
    public static java.util.Optional<JayverIpcClient> start(Listener listener, Supplier<String> helloSupplier) {
        java.util.Optional<IpcConfig> config = IpcConfig.fromSystemProperties();
        if (config.isEmpty()) {
            LOG.log(System.Logger.Level.INFO, "Standalone mode — Jayver IPC disabled");
            return java.util.Optional.empty();
        }
        JayverIpcClient client = new JayverIpcClient(config.get(), listener, helloSupplier);
        Runtime.getRuntime().addShutdownHook(client.shutdownHook());
        client.worker.start();
        return java.util.Optional.of(client);
    }

    private Thread shutdownHook;

    private synchronized Thread shutdownHook() {
        if (shutdownHook == null) {
            shutdownHook = new Thread(this::close, "jayver-ipc-shutdown");
        }
        return shutdownHook;
    }

    /** {@code true} while the socket is open. Cheap to poll from the game loop. */
    public boolean isConnected() {
        return connected.get();
    }

    public IpcConfig config() {
        return config;
    }

    /**
     * Sends one JSON frame. Non-blocking; returns {@code false} (dropping the
     * frame) when the socket is not open. Never throws.
     */
    public boolean send(String json) {
        if (closed.get() || json == null) {
            return false;
        }
        WebSocket socket = this.webSocket;
        if (socket == null || !connected.get()) {
            return false;
        }
        // Ordered through the per-session queue: never a concurrent second send.
        sendQueue.submit(() -> socket.sendText(json, true));
        return true;
    }

    /** Closes the socket, stops the reconnect loop and removes the shutdown hook. */
    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        WebSocket socket = this.webSocket;
        if (socket != null) {
            try {
                socket.sendClose(WebSocket.NORMAL_CLOSURE, "bye");
            } catch (RuntimeException ignored) {
                // already gone
            }
        }
        worker.interrupt();
        synchronized (signal) {
            signal.notifyAll();
        }
        try {
            http.close();
        } catch (RuntimeException ignored) {
            // Java 21 HttpClient close is best-effort
        }
        Thread hook = shutdownHook;
        if (hook != null && hook != Thread.currentThread()) {
            try {
                Runtime.getRuntime().removeShutdownHook(hook);
            } catch (IllegalStateException ignored) {
                // JVM already shutting down
            }
        }
        setConnected(false);
    }

    // ------------------------------------------------------------------
    // Reconnect loop (daemon thread)
    // ------------------------------------------------------------------

    private void runLoop() {
        int backoffIndex = 0;
        while (!closed.get()) {
            boolean hadSession = false;
            try {
                hadSession = connectOnce();
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return;
            } catch (ExecutionException | java.util.concurrent.TimeoutException | RuntimeException ex) {
                // Silent: no popups, no render-thread impact.
                LOG.log(System.Logger.Level.DEBUG, "IPC connect attempt failed", ex);
            }
            if (closed.get()) {
                return;
            }
            if (hadSession) {
                backoffIndex = 0; // successful session → restart at 2s
            }
            long delay = BACKOFF_MILLIS[Math.min(backoffIndex, BACKOFF_MILLIS.length - 1)];
            if (!hadSession) {
                backoffIndex = Math.min(backoffIndex + 1, BACKOFF_MILLIS.length - 1);
            }
            sleepQuietly(delay);
        }
    }

    /**
     * One connection attempt; blocks the daemon thread until the session ends.
     *
     * @return {@code true} if a session was established (even if it later dropped)
     */
    private boolean connectOnce() throws InterruptedException, ExecutionException,
            java.util.concurrent.TimeoutException {
        SessionListener sessionListener = new SessionListener();
        CompletableFuture<WebSocket> future = http.newWebSocketBuilder()
                .header("Authorization", config.authorizationHeader())
                .buildAsync(URI.create(config.endpointUri()), sessionListener);
        WebSocket socket = future.get(5, TimeUnit.SECONDS);
        this.webSocket = socket;
        // Fresh ordered chain for this session; the hello is queued on it
        // before we report the connection as established.
        sendQueue.reset();

        String hello = helloSupplier == null ? null : helloSupplier.get();
        if (hello != null) {
            sendQueue.submit(() -> socket.sendText(hello, true));
        }
        setConnected(true);

        // Block until the session ends (close/error) or we are shut down.
        synchronized (signal) {
            while (!closed.get() && !sessionListener.finished()) {
                try {
                    signal.wait(500L);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        setConnected(false);
        this.webSocket = null;
        return true;
    }

    private void sessionFinished() {
        synchronized (signal) {
            signal.notifyAll();
        }
    }

    private void setConnected(boolean value) {
        boolean changed = connected.getAndSet(value) != value;
        if (changed) {
            try {
                listener.onConnectionChanged(value);
            } catch (RuntimeException ex) {
                LOG.log(System.Logger.Level.DEBUG, "IPC listener failed", ex);
            }
        }
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    // ------------------------------------------------------------------
    // WebSocket session
    // ------------------------------------------------------------------

    private final class SessionListener implements WebSocket.Listener {
        /** Oversized frames are dropped whole rather than buffered without bound. */
        private static final int MAX_FRAME_BYTES = 64 * 1024;
        private final StringBuilder buffer = new StringBuilder();
        private boolean dropping;
        private volatile boolean finished;

        boolean finished() {
            return finished;
        }

        @Override
        public void onOpen(WebSocket webSocket) {
            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            if (dropping) {
                if (last) {
                    dropping = false;
                }
                webSocket.request(1);
                return null;
            }
            if (buffer.length() + data.length() > MAX_FRAME_BYTES) {
                // Over the 64 KB cap: drop the remainder of this frame only.
                buffer.setLength(0);
                dropping = true;
                if (last) {
                    dropping = false;
                }
                webSocket.request(1);
                return null;
            }
            buffer.append(data);
            if (last) {
                String frame = buffer.toString();
                buffer.setLength(0);
                dispatch(frame);
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            finished = true;
            sessionFinished();
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            finished = true;
            sessionFinished();
        }

        private void dispatch(String frame) {
            try {
                JsonObject message = JcipCodec.parse(frame);
                listener.onMessage(message);
            } catch (JcipException | RuntimeException ex) {
                // Malformed frame: drop it, keep the connection.
                LOG.log(System.Logger.Level.DEBUG, "Dropping malformed IPC frame", ex);
            }
        }
    }
}
