package com.github.vzakharchenko.radsec.server;

import io.netty.channel.embedded.EmbeddedChannel;
import org.testng.annotations.Test;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class ConnectionLimitTest {

    @Test
    public void connectionBeyondTheLimitIsClosedAtOnce() {
        ConnectionLimit limit = new ConnectionLimit(2);
        EmbeddedChannel first = new EmbeddedChannel(limit);
        EmbeddedChannel second = new EmbeddedChannel(limit);
        EmbeddedChannel third = new EmbeddedChannel(limit);
        assertTrue(first.isOpen());
        assertTrue(second.isOpen());
        assertFalse(third.isOpen());
        assertEquals(limit.getConnections(), 2);

        first.close();
        assertEquals(limit.getConnections(), 1);
        EmbeddedChannel fourth = new EmbeddedChannel(limit);
        assertTrue(fourth.isOpen());
        assertEquals(limit.getConnections(), 2);
    }
}
