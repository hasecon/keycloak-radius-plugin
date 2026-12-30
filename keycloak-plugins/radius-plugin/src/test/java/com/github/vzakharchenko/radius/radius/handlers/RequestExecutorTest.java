package com.github.vzakharchenko.radius.radius.handlers;

import org.testng.annotations.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

public class RequestExecutorTest {

    /** H8: a flood costs a bounded number of threads and a bounded queue; the rest is dropped. */
    @Test
    public void floodIsBounded() throws InterruptedException {
        RequestExecutor executor = new RequestExecutor(4, 16);
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger handled = new AtomicInteger();
        for (int i = 0; i < 10_000; i++) {
            executor.execute(() -> {
                try {
                    release.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                handled.incrementAndGet();
            });
        }
        int accepted = 10_000 - (int) executor.getDropped();
        assertEquals(accepted, 4 + 16);
        assertEquals(executor.getThreads(), 4);
        assertEquals(executor.getWaiting(), 16);
        assertEquals(executor.getDropped(), 10_000 - 20);

        release.countDown();
        for (int i = 0; i < 500 && handled.get() < accepted; i++) {
            Thread.sleep(10);
        }
        assertEquals(handled.get(), accepted);
        executor.execute(handled::incrementAndGet);
        assertEquals(executor.getDropped(), 10_000 - 20, "free again after the flood");
        executor.shutdown();
    }

    @Test
    public void failingRequestDoesNotStopTheOthers() throws InterruptedException {
        RequestExecutor executor = new RequestExecutor(1, 4);
        CountDownLatch done = new CountDownLatch(1);
        executor.execute(() -> {
            throw new IllegalStateException("broken request");
        });
        executor.execute(done::countDown);
        assertTrue(done.await(5, TimeUnit.SECONDS));
        executor.shutdown();
    }

    @Test
    public void nothingIsTakenAfterShutdown() {
        RequestExecutor executor = new RequestExecutor(1, 1);
        executor.shutdown();
        executor.execute(() -> { });
        assertEquals(executor.getDropped(), 1);
    }

    @Test
    public void sharedExecutorIsBounded() {
        assertTrue(RequestExecutor.THREADS >= 8);
        assertEquals(RequestExecutor.QUEUE_LENGTH, RequestExecutor.THREADS * 32);
        long dropped = RequestExecutor.shared().getDropped();
        RequestExecutor.shared().execute(() -> { });
        assertEquals(RequestExecutor.shared().getDropped(), dropped);
    }
}
