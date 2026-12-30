package com.github.vzakharchenko.radsec.server;

import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.models.RadSecSettings;
import com.github.vzakharchenko.radius.radius.handlers.NasClientResolver;
import com.github.vzakharchenko.radius.radius.server.UnansweredRequest;
import com.github.vzakharchenko.radius.radius.wire.MessageAuthenticator;
import com.github.vzakharchenko.radius.radius.wire.MessageAuthenticator.Verdict;
import com.github.vzakharchenko.radius.radius.wire.RadiusDigests;
import com.github.vzakharchenko.radius.radius.wire.RadiusWire;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import org.jboss.logging.Logger;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Map;

/**
 * Checks every RADIUS packet of a TLS connection on the raw bytes, before the RADIUS library
 * sees it, and signs the replies. A packet that cannot be trusted ends the connection: on a
 * stream nothing after it can be trusted either (RFC 6613, section 2.6.4).
 * <ul>
 *     <li>the device must have been recognised by its certificate;</li>
 *     <li>a Message-Authenticator must be right when present, and present for Status-Server
 *     and for clients that are configured to send it;</li>
 *     <li>a reply is only sent for the request it was made for: one that answers an older
 *     request with the same identifier is dropped;</li>
 *     <li>Access-Accept, -Reject and -Challenge get a Message-Authenticator in front;</li>
 *     <li>Status-Server (RFC 5997) is answered here.</li>
 * </ul>
 * One instance per connection.
 */
public class RadSecFrameGuard extends ChannelDuplexHandler {

    private static final Logger LOGGER = Logger.getLogger(RadSecFrameGuard.class);
    private static final byte[] SECRET = RadSecSettings.FIXED_SECRET
            .getBytes(StandardCharsets.US_ASCII);
    private static final int IDENTIFIERS = 256;

    /** The Request Authenticator of the request that waits for a reply, by identifier. */
    private final Map<Integer, byte[]> pending = HashMap.newHashMap(IDENTIFIERS);

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) {
        if (!(msg instanceof ByteBuf)) {
            ctx.fireChannelRead(msg);
            return;
        }
        ByteBuf frame = (ByteBuf) msg;
        try {
            byte[] packet = ByteBufUtil.getBytes(frame);
            NasClient client = ctx.channel().attr(NasClientResolver.CHANNEL_CLIENT).get();
            String refusal = refusal(packet, client);
            if (refusal == null) {
                accept(ctx, packet);
            } else {
                close(ctx, refusal);
            }
        } finally {
            frame.release();
        }
    }

    private void accept(ChannelHandlerContext ctx, byte[] packet) {
        byte[] requestAuthenticator = RadiusWire.authenticator(packet);
        if (RadiusWire.code(packet) == RadiusWire.STATUS_SERVER) {
            byte[] reply = new byte[RadiusWire.HEADER_LENGTH];
            reply[0] = (byte) RadiusWire.ACCESS_ACCEPT;
            reply[1] = (byte) RadiusWire.identifier(packet);
            RadiusWire.setLength(reply);
            ctx.writeAndFlush(Unpooled.wrappedBuffer(MessageAuthenticator.signResponse(reply,
                    requestAuthenticator, SECRET)));
        } else {
            begin(ctx, packet, requestAuthenticator);
        }
    }

    /**
     * A request that is still being handled is not started again. A new request that reuses
     * the identifier of one in progress takes its place: the device has given up on the older
     * one, and the reply to that one is not sent any more (see {@link #replyRefusal}).
     */
    private void begin(ChannelHandlerContext ctx, byte[] packet, byte[] requestAuthenticator) {
        int identifier = RadiusWire.identifier(packet);
        if (MessageDigest.isEqual(requestAuthenticator, pending.get(identifier))) {
            LOGGER.debugf("request %d from %s repeated while it is being handled", identifier,
                    ctx.channel().remoteAddress());
            return;
        }
        pending.put(identifier, requestAuthenticator);
        ctx.fireChannelRead(Unpooled.wrappedBuffer(packet));
    }

    /**
     * @return why the connection must be closed, or null if the packet may be handled
     */
    private static String refusal(byte[] packet, NasClient client) {
        if (client == null) {
            return "a packet arrived before the device was recognised";
        }
        if (!RadiusWire.isWellFormed(packet) || RadiusWire.trim(packet).length != packet.length) {
            return "malformed packet";
        }
        // the sender of an Accounting-Request computes the HMAC over a zero authenticator:
        // its Request Authenticator is itself a hash of the finished packet
        byte[] hmacAuthenticator = RadiusWire.code(packet) == RadiusWire.ACCOUNTING_REQUEST
                ? new byte[RadiusWire.AUTHENTICATOR_LENGTH] : RadiusWire.authenticator(packet);
        return refusal(packet, client, MessageAuthenticator.verify(packet, SECRET,
                hmacAuthenticator));
    }

    private static String refusal(byte[] packet, NasClient client, Verdict verdict) {
        if (verdict == Verdict.INVALID) {
            return "wrong Message-Authenticator";
        }
        int code = RadiusWire.code(packet);
        if (code == RadiusWire.STATUS_SERVER) {
            return verdict == Verdict.VALID ? null
                    : "Status-Server without Message-Authenticator";
        }
        if (code == RadiusWire.ACCESS_REQUEST) {
            return verdict == Verdict.ABSENT && client.isRequireMessageAuthenticator()
                    ? "Access-Request without Message-Authenticator, which client \""
                    + client.getName() + "\" must send" : null;
        }
        if (code == RadiusWire.ACCOUNTING_REQUEST) {
            return accountingRefusal(packet, client);
        }
        return "packet code " + code + " is not accepted";
    }

    private static String accountingRefusal(byte[] packet, NasClient client) {
        if (!client.isAccounting()) {
            return "accounting is switched off for client \"" + client.getName() + '"';
        }
        return MessageDigest.isEqual(RadiusWire.authenticator(packet),
                RadiusDigests.hashedRequestAuthenticator(packet, SECRET)) ? null
                : "wrong Request Authenticator";
    }

    private static void close(ChannelHandlerContext ctx, String reason) {
        LOGGER.warnf("RadSec connection from %s closed: %s", ctx.channel().remoteAddress(),
                reason);
        ctx.close();
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
        if (msg instanceof UnansweredRequest unanswered) {
            forget(unanswered);
            promise.setSuccess();
            return;
        }
        if (!(msg instanceof ByteBuf)) {
            ctx.write(msg, promise);
            return;
        }
        ByteBuf encoded = (ByteBuf) msg;
        try {
            writeReply(ctx, ByteBufUtil.getBytes(encoded), promise);
        } finally {
            encoded.release();
        }
    }

    /** A request that gets no reply may be sent again; it no longer counts as in progress. */
    private void forget(UnansweredRequest unanswered) {
        byte[] requestAuthenticator = pending.get(unanswered.getIdentifier());
        if (requestAuthenticator != null && unanswered.isFor(requestAuthenticator)) {
            pending.remove(unanswered.getIdentifier());
        }
    }

    private void writeReply(ChannelHandlerContext ctx, byte[] reply, ChannelPromise promise) {
        String refusal = replyRefusal(reply);
        if (refusal != null) {
            LOGGER.warnf("RADIUS reply to %s is not sent: %s", ctx.channel().remoteAddress(),
                    refusal);
            promise.setFailure(new IllegalStateException(refusal));
            return;
        }
        byte[] requestAuthenticator = pending.remove(RadiusWire.identifier(reply));
        ctx.write(Unpooled.wrappedBuffer(isAccessReply(RadiusWire.code(reply))
                ? MessageAuthenticator.signResponse(reply, requestAuthenticator, SECRET)
                : reply), promise);
    }

    /**
     * @return why the reply must not be sent, or null if it answers the request on record
     */
    private String replyRefusal(byte[] reply) {
        byte[] requestAuthenticator = RadiusWire.isWellFormed(reply)
                ? pending.get(RadiusWire.identifier(reply)) : null;
        if (requestAuthenticator == null) {
            return "no request waits for it";
        }
        // the codec computed the Response Authenticator for the request it handled; if that
        // is not the request on record, the identifier was reused and this reply is stale.
        // Signing it anyway would turn it into a valid answer to the newer request.
        boolean current = MessageDigest.isEqual(RadiusWire.authenticator(reply),
                RadiusDigests.responseAuthenticator(reply, requestAuthenticator, SECRET));
        return current ? null : "it answers an older request with the same identifier";
    }

    private static boolean isAccessReply(int code) {
        return code == RadiusWire.ACCESS_ACCEPT || code == RadiusWire.ACCESS_REJECT
                || code == RadiusWire.ACCESS_CHALLENGE;
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        // from the frame decoder: a length that cannot be a RADIUS packet
        close(ctx, String.valueOf(cause.getMessage()));
    }
}
