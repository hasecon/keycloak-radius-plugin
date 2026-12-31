package com.github.vzakharchenko.radius.radius.server;

import org.testng.annotations.Test;

import java.net.InetSocketAddress;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class DropLogTest {

    private static final String REASON = "the sender is not listed";

    private final AtomicLong nanos = new AtomicLong();

    private static InetSocketAddress peer(int number) {
        return new InetSocketAddress("10.1." + number / 250 + '.' + (number % 250 + 1), 4000);
    }

    @Test
    public void repeatWithinAMinuteIsNotAWarning() {
        DropLog log = new DropLog(nanos::get);
        assertTrue(log.dropped(peer(1), REASON));
        assertFalse(log.dropped(peer(1), REASON));
        assertTrue(log.dropped(peer(1), "malformed packet"), "another reason");
        assertTrue(log.dropped(peer(2), REASON), "another peer");

        nanos.addAndGet(TimeUnit.SECONDS.toNanos(61));
        assertTrue(log.dropped(peer(1), REASON));
    }

    /**
     * Packets with forged sender addresses are each a new peer. They must not each be a
     * warning: that would let anybody fill the log.
     */
    @Test
    public void floodFromManyAddressesGivesABoundedNumberOfWarnings() {
        DropLog log = new DropLog(nanos::get);
        int warnings = 0;
        for (int i = 0; i < 50_000; i++) {
            warnings += log.dropped(peer(i), REASON) ? 1 : 0;
            nanos.addAndGet(TimeUnit.MILLISECONDS.toNanos(1));
        }
        assertEquals(warnings, DropLog.MAX_WARNINGS, "one minute has not passed");

        nanos.addAndGet(TimeUnit.SECONDS.toNanos(61));
        assertTrue(log.dropped(peer(1), REASON), "the next minute has its own budget");
    }

    @Test
    public void packetWithoutAnAddressIsReportedToo() {
        DropLog log = new DropLog();
        assertTrue(log.dropped(null, REASON));
        assertTrue(log.dropped(InetSocketAddress.createUnresolved("nowhere.invalid", 1),
                "malformed packet"));
    }
}
