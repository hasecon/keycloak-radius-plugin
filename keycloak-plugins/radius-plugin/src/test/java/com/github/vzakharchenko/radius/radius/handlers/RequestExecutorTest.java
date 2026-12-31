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

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * A request that is dropped is reported, so the guard of the channel can forget it and
     * handle the retransmission of the device as a new request.
     */
    @Test
    public void droppedRequestIsReported() throws InterruptedException {
        RequestExecutor executor = new RequestExecutor(1, 1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger unhandled = new AtomicInteger();
        for (int i = 0; i < 10; i++) {
            executor.execute(() -> await(release), unhandled::incrementAndGet);
        }
        assertEquals(executor.getDropped(), 8);
        assertEquals(unhandled.get(), 8);
        release.countDown();
        executor.shutdown();
    }

    /**
     * Nobody waits for the answer to a request that sat in the queue too long. Handling it
     * anyway would use up an OTP code, or count a failed login, for a reply that is thrown
     * away.
     */
    @Test
    public void requestThatWaitedTooLongIsNotHandled() throws InterruptedException {
        RequestExecutor executor = new RequestExecutor(1, 4, 50);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch reported = new CountDownLatch(1);
        AtomicInteger handled = new AtomicInteger();
        executor.execute(() -> await(release));
        executor.execute(handled::incrementAndGet, reported::countDown);
        Thread.sleep(200);
        release.countDown();
        assertTrue(reported.await(5, TimeUnit.SECONDS));
        assertEquals(handled.get(), 0);
        assertEquals(executor.getDropped(), 1);

        CountDownLatch done = new CountDownLatch(1);
        executor.execute(done::countDown);
        assertTrue(done.await(5, TimeUnit.SECONDS), "a fresh request is handled");
        executor.shutdown();
    }

    @Test
    public void requestThatFailedIsReported() throws InterruptedException {
        RequestExecutor executor = new RequestExecutor(1, 4);
        CountDownLatch reported = new CountDownLatch(1);
        executor.execute(() -> {
            throw new IllegalStateException("broken request");
        }, reported::countDown);
        assertTrue(reported.await(5, TimeUnit.SECONDS));
        assertEquals(executor.getDropped(), 0);
        executor.shutdown();
    }
}
