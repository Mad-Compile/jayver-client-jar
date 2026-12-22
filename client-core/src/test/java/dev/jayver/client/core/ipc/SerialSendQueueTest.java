package dev.jayver.client.core.ipc;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SerialSendQueueTest {

    @Test
    void secondOperationStartsOnlyAfterFirstCompletes() {
        SerialSendQueue queue = new SerialSendQueue();
        CompletableFuture<Void> first = new CompletableFuture<>();
        AtomicInteger started = new AtomicInteger();

        queue.submit(() -> {
            started.incrementAndGet();
            return first;
        });
        queue.submit(() -> {
            started.incrementAndGet();
            return CompletableFuture.completedFuture(null);
        });

        assertEquals(1, started.get(), "second send must wait for the first to finish");

        first.complete(null); // completes the first → chain releases the second

        assertEquals(2, started.get(), "second send starts once the first settles");
    }

    @Test
    void queueSurvivesAnExceptionallyCompletedOperation() {
        SerialSendQueue queue = new SerialSendQueue();
        CompletableFuture<Void> broken = new CompletableFuture<>();
        queue.submit(() -> broken);
        broken.completeExceptionally(new IllegalStateException("Send pending"));

        AtomicInteger ran = new AtomicInteger();
        queue.submit(() -> {
            ran.incrementAndGet();
            return CompletableFuture.completedFuture(null);
        });

        assertEquals(1, ran.get(), "queue must keep flowing after a failed send");
    }

    @Test
    void synchronousThrowInsideOperationDoesNotWedgeTheQueue() {
        SerialSendQueue queue = new SerialSendQueue();

        queue.submit(() -> {
            throw new IllegalStateException("socket gone");
        });

        AtomicInteger ran = new AtomicInteger();
        queue.submit(() -> {
            ran.incrementAndGet();
            return CompletableFuture.completedFuture(null);
        });

        assertEquals(1, ran.get(), "submit itself must not throw, and the chain must continue");
    }

    @Test
    void resetDropsPendingHistorySoNextSubmitRunsImmediately() {
        SerialSendQueue queue = new SerialSendQueue();
        CompletableFuture<Void> pending = new CompletableFuture<>();
        queue.submit(() -> pending);

        queue.reset(); // new session: the stuck operation no longer blocks

        AtomicInteger ran = new AtomicInteger();
        queue.submit(() -> {
            ran.incrementAndGet();
            return CompletableFuture.completedFuture(null);
        });

        assertEquals(1, ran.get(), "after reset the next send starts immediately");
        assertFalse(pending.isDone(), "the abandoned future is left alone");
        assertTrue(ran.get() == 1);
    }
}
