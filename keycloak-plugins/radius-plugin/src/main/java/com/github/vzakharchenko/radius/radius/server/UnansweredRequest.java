package com.github.vzakharchenko.radius.radius.server;

import com.github.vzakharchenko.radius.radius.metrics.RadiusMetrics;
import io.netty.channel.ChannelHandlerContext;
import org.tinyradius.server.RequestCtx;

import java.net.InetSocketAddress;
import java.security.MessageDigest;

/**
 * Tells the guard of a channel that a request ends without a reply: it was dropped because
 * the server is saturated, or it could not be handled. The guard then forgets the request, so
 * the retransmission of the device is handled as a new request instead of being ignored as a
 * repeat of one that is still in progress.
 *
 * <p>It is written to the channel like a reply and never reaches the network.
 */
public final class UnansweredRequest {

    private final InetSocketAddress peer;
    private final int identifier;
    private final byte[] authenticator;

    private UnansweredRequest(InetSocketAddress peer, int identifier, byte[] authenticator) {
        this.peer = peer;
        this.identifier = identifier;
        this.authenticator = authenticator;
    }

    public static UnansweredRequest from(RequestCtx request) {
        return from(request.getEndpoint().getAddress(), request.getRequest().getIdentifier(),
                request.getRequest().getAuthenticator());
    }

    /**
     * @param requestAuthenticator the Request Authenticator of the request that gets no reply
     */
    public static UnansweredRequest from(InetSocketAddress peer, int identifier,
                                       byte[] requestAuthenticator) {
        return new UnansweredRequest(peer, identifier, requestAuthenticator == null
                ? new byte[0] : requestAuthenticator.clone());
    }

    /** Reports to the guard of the channel that the request gets no reply. */
    public static void signal(ChannelHandlerContext ctx, RequestCtx request) {
        RadiusMetrics.unansweredRequest();
        ctx.writeAndFlush(from(request));
    }

    public InetSocketAddress getPeer() {
        return peer;
    }

    public int getIdentifier() {
        return identifier;
    }

    /**
     * @return true if this is about the request with the given Request Authenticator, and not
     * about an earlier one that had the same identifier
     */
    public boolean isFor(byte[] requestAuthenticator) {
        return MessageDigest.isEqual(authenticator, requestAuthenticator);
    }
}
