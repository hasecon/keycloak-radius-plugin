package com.github.vzakharchenko.radius.radius.handlers;

import com.github.vzakharchenko.radius.radius.server.UnansweredRequest;
import io.netty.channel.ChannelHandlerContext;
import org.tinyradius.server.RequestCtx;
import org.tinyradius.server.handler.RequestHandler;


public abstract class AbstractThreadRequestHandler
        extends RequestHandler {

    /**
     * Hands the request to the bounded executor, so the network thread is free at once. A
     * request that arrives while the server is saturated is dropped; the guard of the channel
     * is told, so it handles the retransmission as a new request.
     */
    @Override
    protected final void channelRead0(ChannelHandlerContext ctx, RequestCtx msg) {
        RequestExecutor.shared().execute(() -> channelReadRadius(ctx, msg),
                () -> UnansweredRequest.signal(ctx, msg));
    }

    protected abstract void channelReadRadius(ChannelHandlerContext ctx, RequestCtx msg);
}
