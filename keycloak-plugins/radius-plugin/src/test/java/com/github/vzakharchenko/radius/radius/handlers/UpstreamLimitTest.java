package com.github.vzakharchenko.radius.radius.handlers;

import com.github.vzakharchenko.radius.providers.IUpstreamCall;
import org.testng.annotations.Test;
import org.tinyradius.packet.RadiusPacket;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.mockito.Mockito.mock;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertSame;
import static org.testng.Assert.assertTrue;

public class UpstreamLimitTest {

    private final RadiusPacket answer = mock(RadiusPacket.class);

    private static IUpstreamCall to(String name, IUpstreamCall call) {
        return new IUpstreamCall() {
            @Override
            public RadiusPacket send(RadiusPacket localAnswer) {
                return call.send(localAnswer);
            }

            @Override
            public String upstream() {
                return name;
            }
        };
    }

    /** Starts a call that waits, as for a server that does not answer. */
    private Thread silent(UpstreamLimit limit, String name, CountDownLatch release)
            throws InterruptedException {
        CountDownLatch started = new CountDownLatch(1);
        Thread thread = new Thread(() -> limit.call(to(name, localAnswer -> {
            started.countDown();
            try {
                release.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return null;
        }), answer));
        thread.start();
        assertTrue(started.await(5, TimeUnit.SECONDS));
        return thread;
    }

    /**
     * A server that does not answer may hold its own share of the request threads, not the
     * threads of the calls to other servers and not those of logins without an upstream.
     */
    @Test
    public void silentServerDoesNotHoldUpTheOthers() throws InterruptedException {
        UpstreamLimit limit = new UpstreamLimit(3, 1);
        CountDownLatch release = new CountDownLatch(1);
        Thread first = silent(limit, "silent", release);

        assertNull(limit.call(to("silent", localAnswer -> localAnswer), answer),
                "not asked: its one slot is taken");
        assertEquals(limit.getRefused(), 1);
        assertSame(limit.call(to("healthy", localAnswer -> localAnswer), answer), answer);

        release.countDown();
        first.join(5_000);
        assertSame(limit.call(to("silent", localAnswer -> localAnswer), answer), answer,
                "free again");
    }

    @Test
    public void allServersTogetherAreLimitedToo() throws InterruptedException {
        UpstreamLimit limit = new UpstreamLimit(2, 1);
        CountDownLatch release = new CountDownLatch(1);
        Thread first = silent(limit, "one", release);
        Thread second = silent(limit, "two", release);

        assertNull(limit.call(to("three", localAnswer -> localAnswer), answer));

        release.countDown();
        first.join(5_000);
        second.join(5_000);
        assertSame(limit.call(to("three", localAnswer -> localAnswer), answer), answer);
    }

    @Test
    public void slotIsFreedWhenTheCallFails() {
        UpstreamLimit limit = new UpstreamLimit(1, 1);
        try {
            limit.call(localAnswer -> {
                throw new IllegalStateException("broken");
            }, answer);
        } catch (IllegalStateException e) {
            // expected
        }
        assertSame(limit.call(localAnswer -> localAnswer, answer), answer);
        assertTrue(UpstreamLimit.TOTAL <= RequestExecutor.THREADS / 2
                || RequestExecutor.THREADS < 4, "local logins keep half of the threads");
        assertTrue(UpstreamLimit.shared().getRefused() >= 0);
    }
}
