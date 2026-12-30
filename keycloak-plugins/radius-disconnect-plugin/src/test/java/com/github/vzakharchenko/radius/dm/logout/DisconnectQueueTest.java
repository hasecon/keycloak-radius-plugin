package com.github.vzakharchenko.radius.dm.logout;

import com.github.vzakharchenko.radius.dm.models.DisconnectMessageModel;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class DisconnectQueueTest {

    private List<String> sent;
    private CountDownLatch release;
    private DisconnectQueue queue;

    @BeforeMethod
    public void beforeMethods() {
        sent = new CopyOnWriteArrayList<>();
        release = new CountDownLatch(1);
        queue = null;
    }

    @AfterMethod(alwaysRun = true)
    public void afterMethods() {
        release.countDown();
        if (queue != null) {
            queue.close();
        }
    }

    private static DisconnectJob job(String id) {
        DisconnectMessageModel session = new DisconnectMessageModel();
        session.setId(id);
        return new DisconnectJob(session, null, null);
    }

    /** A device that does not answer: the request waits until the test lets go. */
    private void waitForTheDevice(DisconnectJob job) {
        sent.add(job.session().getId());
        try {
            release.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void awaitSent(int count) throws InterruptedException {
        for (int i = 0; i < 500 && sent.size() < count; i++) {
            Thread.sleep(10);
        }
        assertEquals(sent.size(), count);
    }

    @Test
    public void sessionHasOneRequestAtATime() throws InterruptedException {
        queue = new DisconnectQueue(this::waitForTheDevice, 2, 8);
        assertTrue(queue.submit(job("a")));
        assertFalse(queue.submit(job("a")), "one is under way");
        assertFalse(queue.send(job("a")), "also for the check of all sessions");
        assertTrue(queue.submit(job("b")), "another session");
        awaitSent(2);
        release.countDown();

        for (int i = 0; i < 500 && !queue.submit(job("a")); i++) {
            Thread.sleep(10);
        }
        awaitSent(3);
    }

    /** Devices that do not answer cost a bounded number of threads and a bounded queue. */
    @Test
    public void backlogIsBounded() throws InterruptedException {
        queue = new DisconnectQueue(this::waitForTheDevice, 1, 2);
        int accepted = 0;
        for (int i = 0; i < 1000; i++) {
            accepted += queue.submit(job("session-" + i)) ? 1 : 0;
        }
        assertEquals(accepted, 1 + 2);
        assertEquals(queue.getWaiting(), 2);
        release.countDown();
        awaitSent(3);

        for (int i = 0; i < 500 && !queue.submit(job("session-999")); i++) {
            Thread.sleep(10);
        }
        awaitSent(4);
    }

    @Test
    public void sendWaitsForTheDeviceOnTheCallingThread() {
        queue = new DisconnectQueue(job -> sent.add(Thread.currentThread().getName()));
        assertTrue(queue.send(job("a")));
        assertEquals(sent, List.of(Thread.currentThread().getName()));
        assertTrue(queue.send(job("a")), "the first one is done");
    }

    @Test
    public void failureLeavesTheSessionFree() {
        queue = new DisconnectQueue(job -> {
            sent.add(job.session().getId());
            throw new IllegalStateException("database");
        });
        assertTrue(queue.send(job("a")));
        assertTrue(queue.send(job("a")));
        assertEquals(sent.size(), 2);
    }

    @Test
    public void nothingIsTakenAfterClose() {
        queue = new DisconnectQueue(this::waitForTheDevice);
        queue.close();
        assertFalse(queue.submit(job("a")));
        assertTrue(sent.isEmpty());
        assertTrue(DisconnectQueue.THREADS > 0 && DisconnectQueue.QUEUE_LENGTH > 0);
    }
}
