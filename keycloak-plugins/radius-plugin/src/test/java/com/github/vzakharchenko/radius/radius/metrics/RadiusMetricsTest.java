package com.github.vzakharchenko.radius.radius.metrics;

import com.github.vzakharchenko.radius.radius.handlers.RequestExecutor;
import com.github.vzakharchenko.radius.radius.wire.RadiusWire;
import io.micrometer.core.instrument.Metrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

/**
 * The meters are registered in the global registry, as Keycloak does with its own. A test adds
 * a registry of its own to read them; other tests of the same run may count as well, so a test
 * compares before and after and allows for more.
 */
public class RadiusMetricsTest {

    private SimpleMeterRegistry registry;

    @BeforeMethod
    public void addRegistry() {
        // the names are constants, so reading one does not register the meters: this does
        RequestExecutor.shared();
        RadiusMetrics.waited(0);
        registry = new SimpleMeterRegistry();
        Metrics.addRegistry(registry);
    }

    @AfterMethod(alwaysRun = true)
    public void removeRegistry() {
        Metrics.removeRegistry(registry);
        registry.close();
    }

    private double responses(String type) {
        return registry.get(RadiusMetrics.RESPONSES).tag(RadiusMetrics.TAG_TYPE, type)
                .counter().count();
    }

    private double dropped(String reason) {
        return registry.get(RadiusMetrics.DROPPED).tag(RadiusMetrics.TAG_REASON, reason)
                .counter().count();
    }

    @Test
    public void repliesAreCountedByKind() {
        double accepts = responses("access_accept");
        double rejects = responses("access_reject");
        double accounting = responses("accounting_response");
        double other = responses("other");

        RadiusMetrics.response(RadiusWire.ACCESS_ACCEPT);
        RadiusMetrics.response(RadiusWire.ACCESS_REJECT);
        RadiusMetrics.response(RadiusWire.ACCESS_REJECT);
        RadiusMetrics.response(RadiusWire.ACCOUNTING_RESPONSE);
        RadiusMetrics.response(RadiusWire.ACCESS_CHALLENGE);

        assertTrue(responses("access_accept") >= accepts + 1);
        assertTrue(responses("access_reject") >= rejects + 2);
        assertTrue(responses("accounting_response") >= accounting + 1);
        assertTrue(responses("other") >= other + 1);
    }

    @Test
    public void requestsWithoutAReplyAndRefusedPacketsAreCounted() {
        double unanswered = registry.get(RadiusMetrics.UNANSWERED).counter().count();
        double refused = registry.get(RadiusMetrics.REFUSED).counter().count();

        RadiusMetrics.unansweredRequest();
        RadiusMetrics.refusedPacket();

        assertTrue(registry.get(RadiusMetrics.UNANSWERED).counter().count() >= unanswered + 1);
        assertTrue(registry.get(RadiusMetrics.REFUSED).counter().count() >= refused + 1);
    }

    @Test
    public void waitingAndHandlingAreTimed() {
        long waits = registry.get(RadiusMetrics.WAIT).timer().count();
        long handled = registry.get(RadiusMetrics.HANDLING).timer().count();

        RadiusMetrics.waited(TimeUnit.MILLISECONDS.toNanos(5));
        RadiusMetrics.handled(TimeUnit.MILLISECONDS.toNanos(20));

        assertTrue(registry.get(RadiusMetrics.WAIT).timer().count() >= waits + 1);
        assertTrue(registry.get(RadiusMetrics.HANDLING).timer().count() >= handled + 1);
        assertTrue(registry.get(RadiusMetrics.HANDLING).timer()
                .totalTime(TimeUnit.MILLISECONDS) >= 20);
    }

    /** A flood is dropped with its reason, and what is handled is timed. */
    @Test
    public void executorCountsWhatItDropsAndTimesWhatItHandles() throws InterruptedException {
        double queueFull = dropped("queue_full");
        long handled = registry.get(RadiusMetrics.HANDLING).timer().count();
        RequestExecutor executor = new RequestExecutor(1, 1);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(2);
        try {
            for (int i = 0; i < 5; i++) {
                executor.execute(() -> {
                    try {
                        release.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    done.countDown();
                });
            }
            assertEquals(executor.getDropped(), 3);
            assertTrue(dropped("queue_full") >= queueFull + 3);
            release.countDown();
            assertTrue(done.await(10, TimeUnit.SECONDS));
        } finally {
            release.countDown();
            executor.shutdown();
        }
        for (int i = 0; i < 500
                && registry.get(RadiusMetrics.HANDLING).timer().count() < handled + 2; i++) {
            Thread.sleep(10);
        }
        assertTrue(registry.get(RadiusMetrics.HANDLING).timer().count() >= handled + 2);
    }

    /** A request that waited longer than allowed is dropped when its turn comes. */
    @Test
    public void executorCountsRequestsThatWaitedTooLong() throws InterruptedException {
        double waitedTooLong = dropped("waited_too_long");
        RequestExecutor executor = new RequestExecutor(1, 4, 50);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch givenUp = new CountDownLatch(1);
        try {
            executor.execute(() -> {
                try {
                    release.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            executor.execute(() -> { }, givenUp::countDown);
            Thread.sleep(200);
            release.countDown();
            assertTrue(givenUp.await(10, TimeUnit.SECONDS));
            assertTrue(dropped("waited_too_long") >= waitedTooLong + 1);
        } finally {
            release.countDown();
            executor.shutdown();
        }
    }

    /** The shared executor shows its queue and its busy handlers. */
    @Test
    public void sharedExecutorIsMeasured() {
        RequestExecutor shared = RequestExecutor.shared();
        assertEquals(registry.get(RadiusMetrics.WAITING).gauge().value(),
                (double) shared.getWaiting(), 0.0);
        assertEquals(registry.get(RadiusMetrics.BUSY).gauge().value(),
                (double) shared.getBusy(), 0.0);
    }
}
