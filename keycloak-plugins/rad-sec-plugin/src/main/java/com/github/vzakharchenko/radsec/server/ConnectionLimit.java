package com.github.vzakharchenko.radsec.server;

import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import org.jboss.logging.Logger;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Closes a new connection when the listener already has as many as it may have, before any
 * TLS work is done for it. One instance for the whole listener.
 */
@ChannelHandler.Sharable
public class ConnectionLimit extends ChannelInboundHandlerAdapter {

    private static final Logger LOGGER = Logger.getLogger(ConnectionLimit.class);
    private final int maxConnections;
    private final AtomicInteger connections = new AtomicInteger();

    public ConnectionLimit(int maxConnections) {
        super();
        this.maxConnections = maxConnections;
    }

    @Override
    public void channelActive(ChannelHandlerContext ctx) throws Exception {
        if (connections.incrementAndGet() > maxConnections) {
            LOGGER.warnf("RadSec connection from %s refused: there are %d connections "
                            + "already (\"radsec.maxConnections\")",
                    ctx.channel().remoteAddress(), maxConnections);
            ctx.close();
        } else {
            super.channelActive(ctx);
        }
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        connections.decrementAndGet();
        super.channelInactive(ctx);
    }

    public int getConnections() {
        return connections.get();
    }
}
