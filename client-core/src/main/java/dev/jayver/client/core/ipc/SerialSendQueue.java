package dev.jayver.client.core.ipc;

import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Strictly ordered, failure-tolerant send queue.
 *
 * <p>Java's {@link java.net.http.WebSocket} allows only one outstanding
 * {@code sendText}: a second call while the first is still pending throws
 * {@code IllegalStateException("Send pending")}. This queue serializes every
 * send behind a single {@link CompletableFuture} chain — each submitted
 * operation starts only after the previous one has settled, so frame ordering
 * is preserved, the JDK never sees a concurrent send, and one failed send
 * never wedges the queue.</p>
 */
final class SerialSendQueue {

    private final Object lock = new Object();
    private CompletableFuture<Void> tail = CompletableFuture.completedFuture(null);

    /**
     * Queues {@code operation} to run after every previously submitted
     * operation has settled (successfully or not). Never throws: synchronous
     * failures and exceptional completions are absorbed into the chain.
     */
    void submit(Supplier<? extends CompletableFuture<?>> operation) {
        synchronized (lock) {
            tail = tail.handle((result, error) -> null)
                    .thenCompose(ignored -> {
                        try {
                            return operation.get().handle((result, error) -> (Void) null);
                        } catch (RuntimeException ex) {
                            return CompletableFuture.completedFuture(null);
                        }
                    });
        }
    }

    /** Starts a fresh chain (new session): the next submit runs immediately. */
    void reset() {
        synchronized (lock) {
            tail = CompletableFuture.completedFuture(null);
        }
    }
}
