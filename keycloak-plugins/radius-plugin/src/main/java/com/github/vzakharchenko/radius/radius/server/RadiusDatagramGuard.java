package com.github.vzakharchenko.radius.radius.server;

import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.radius.handlers.KeycloakSecretProvider;
import com.github.vzakharchenko.radius.radius.wire.MessageAuthenticator;
import com.github.vzakharchenko.radius.radius.wire.MessageAuthenticator.Verdict;
import com.github.vzakharchenko.radius.radius.wire.RadiusDigests;
import com.github.vzakharchenko.radius.radius.wire.RadiusWire;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.netty.channel.socket.DatagramPacket;
import org.jboss.logging.Logger;

import java.net.InetSocketAddress;
import java.security.MessageDigest;


/**
 * First and last handler of a RADIUS UDP port. It works on the raw bytes, before the RADIUS
 * library sees a packet and after it has encoded a reply:
 * <ul>
 *     <li>drops packets from peers that are not configured, malformed packets and requests
 *     that fail their integrity check (Message-Authenticator, Request Authenticator), all
 *     before any expensive work is done;</li>
 *     <li>answers a retransmitted request with the reply that was already sent, and ignores
 *     it while the request is still being handled;</li>
 *     <li>puts a Message-Authenticator in front of every Access-Accept, -Reject and
 *     -Challenge (BlastRADIUS, CVE-2024-3596);</li>
 *     <li>answers Status-Server (RFC 5997).</li>
 * </ul>
 * One instance per channel.
 */
public class RadiusDatagramGuard extends ChannelDuplexHandler {

    /** Which kind of request a port accepts. */
    public enum Port { AUTHENTICATION, ACCOUNTING }

    private static final Logger LOGGER = Logger.getLogger(RadiusDatagramGuard.class);

    private final Port port;
    private final RequestCache cache;
    private final DropLog dropLog = new DropLog();

    public RadiusDatagramGuard(Port port) {
        this(port, new RequestCache());
    }

    public RadiusDatagramGuard(Port port, RequestCache cache) {
        super();
        this.port = port;
        this.cache = cache;
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) {
        if (!(msg instanceof DatagramPacket)) {
            ctx.fireChannelRead(msg);
            return;
        }
        DatagramPacket datagram = (DatagramPacket) msg;
        try {
            byte[] data = ByteBufUtil.getBytes(datagram.content());
            NasClient client = KeycloakSecretProvider.findClient(datagram.sender());
            String refusal = refusal(data, client);
            if (refusal == null) {
                accept(ctx, datagram, RadiusWire.trim(data), client.secretBytes());
            } else {
                dropLog.dropped(datagram.sender(), refusal);
            }
        } finally {
            datagram.release();
        }
    }

    private void accept(ChannelHandlerContext ctx, DatagramPacket datagram, byte[] packet,
                        byte[] secret) {
        InetSocketAddress peer = datagram.sender();
        RequestCache.Entry duplicate = cache.duplicateOf(peer, packet);
        if (duplicate != null) {
            byte[] sent = duplicate.getResponse();
            if (sent != null) {
                ctx.writeAndFlush(new DatagramPacket(Unpooled.wrappedBuffer(sent), peer,
                        datagram.recipient()));
            }
            return;
        }
        RequestCache.Entry entry = cache.begin(peer, packet, secret);
        if (RadiusWire.code(packet) == RadiusWire.STATUS_SERVER) {
            byte[] reply = statusReply(packet, secret);
            entry.setResponse(reply);
            ctx.writeAndFlush(new DatagramPacket(Unpooled.wrappedBuffer(reply), peer,
                    datagram.recipient()));
        } else {
            ctx.fireChannelRead(new DatagramPacket(Unpooled.wrappedBuffer(packet),
                    datagram.recipient(), peer));
        }
    }

    /**
     * @return why the packet must be dropped, or null if it may be handled
     */
    private String refusal(byte[] datagram, NasClient client) {
        if (!RadiusWire.isWellFormed(datagram)) {
            return "malformed packet";
        }
        if (client == null) {
            return "the sender is not listed under \"clients\" in radius.config";
        }
        byte[] packet = RadiusWire.trim(datagram);
        int code = RadiusWire.code(packet);
        if (code == RadiusWire.STATUS_SERVER) {
            return verify(packet, client) == Verdict.VALID ? null
                    : "Status-Server without a valid Message-Authenticator";
        }
        if (code == RadiusWire.ACCESS_REQUEST && port == Port.AUTHENTICATION) {
            return accessRequestRefusal(packet, client);
        }
        if (code == RadiusWire.ACCOUNTING_REQUEST && port == Port.ACCOUNTING) {
            return accountingRequestRefusal(packet, client);
        }
        return "packet code " + code + " is not accepted on this port";
    }

    private static Verdict verify(byte[] packet, NasClient client) {
        return MessageAuthenticator.verify(packet, client.secretBytes(),
                RadiusWire.authenticator(packet));
    }

    private static String accessRequestRefusal(byte[] packet, NasClient client) {
        Verdict verdict = verify(packet, client);
        if (verdict == Verdict.INVALID) {
            return "wrong Message-Authenticator (do both sides use the same shared secret?)";
        }
        if (verdict == Verdict.ABSENT && client.isRequireMessageAuthenticator()) {
            return "Access-Request without Message-Authenticator, which client \""
                    + client.getName() + "\" must send";
        }
        if (verdict == Verdict.ABSENT && RadiusWire.hasAttribute(packet, RadiusWire.PROXY_STATE)) {
            return "Access-Request with Proxy-State but without Message-Authenticator";
        }
        return null;
    }

    private static String accountingRequestRefusal(byte[] packet, NasClient client) {
        if (!client.isAccounting()) {
            return "accounting is switched off for client \"" + client.getName() + '"';
        }
        boolean authentic = MessageDigest.isEqual(RadiusWire.authenticator(packet),
                RadiusDigests.hashedRequestAuthenticator(packet, client.secretBytes()));
        return authentic ? null
                : "wrong Request Authenticator (do both sides use the same shared secret?)";
    }

    private byte[] statusReply(byte[] request, byte[] secret) {
        byte[] reply = new byte[RadiusWire.HEADER_LENGTH];
        reply[0] = (byte) (port == Port.AUTHENTICATION
                ? RadiusWire.ACCESS_ACCEPT : RadiusWire.ACCOUNTING_RESPONSE);
        reply[1] = (byte) RadiusWire.identifier(request);
        RadiusWire.setLength(reply);
        return MessageAuthenticator.signResponse(reply, RadiusWire.authenticator(request),
                secret);
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
        if (msg instanceof UnansweredRequest unanswered) {
            cache.forget(unanswered);
            promise.setSuccess();
            return;
        }
        if (!(msg instanceof DatagramPacket)) {
            ctx.write(msg, promise);
            return;
        }
        DatagramPacket datagram = (DatagramPacket) msg;
        try {
            byte[] reply = sign(ByteBufUtil.getBytes(datagram.content()), datagram.recipient());
            ctx.write(new DatagramPacket(Unpooled.wrappedBuffer(reply), datagram.recipient(),
                    datagram.sender()), promise);
        } catch (IllegalStateException | IllegalArgumentException e) {
            LOGGER.warnf("RADIUS reply to %s is not sent: %s", datagram.recipient(),
                    e.getMessage());
            promise.setFailure(e);
        } finally {
            datagram.release();
        }
    }

    /**
     * Binds a reply to the request it answers and adds the Message-Authenticator.
     */
    private byte[] sign(byte[] encoded, InetSocketAddress peer) {
        if (!RadiusWire.isWellFormed(encoded)) {
            throw new IllegalStateException("it is malformed");
        }
        byte[] reply = RadiusWire.trim(encoded);
        RequestCache.Entry entry = cache.find(peer, RadiusWire.identifier(reply));
        if (entry == null) {
            throw new IllegalStateException("the request it answers is no longer known");
        }
        byte[] requestAuthenticator = entry.getRequestAuthenticator();
        byte[] secret = entry.getSecret();
        // the library computed the Response Authenticator for the request it handled; if that
        // is not the request on record, the identifier was reused and this reply is stale
        if (!MessageDigest.isEqual(RadiusWire.authenticator(reply),
                RadiusDigests.responseAuthenticator(reply, requestAuthenticator, secret))) {
            throw new IllegalStateException("it answers an older request with the same id");
        }
        byte[] signed = isAccessReply(RadiusWire.code(reply))
                ? MessageAuthenticator.signResponse(reply, requestAuthenticator, secret) : reply;
        entry.setResponse(signed);
        return signed;
    }

    private static boolean isAccessReply(int code) {
        return code == RadiusWire.ACCESS_ACCEPT || code == RadiusWire.ACCESS_REJECT
                || code == RadiusWire.ACCESS_CHALLENGE;
    }
}
