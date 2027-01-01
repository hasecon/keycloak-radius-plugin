package com.github.vzakharchenko.radius.radius.server;

import com.github.vzakharchenko.radius.event.log.LogText;
import com.github.vzakharchenko.radius.radius.wire.PacketBytes;
import com.github.vzakharchenko.radius.radius.wire.RadiusWire;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.netty.channel.socket.DatagramPacket;
import io.netty.util.ReferenceCountUtil;
import org.jboss.logging.Logger;
import org.tinyradius.packet.PacketEncoder;
import org.tinyradius.packet.PacketType;
import org.tinyradius.packet.RadiusPacket;
import org.tinyradius.server.RequestCtx;
import org.tinyradius.server.ResponseCtx;
import org.tinyradius.server.SecretProvider;
import org.tinyradius.util.RadiusEndpoint;
import org.tinyradius.util.RadiusPacketException;

import java.net.InetSocketAddress;

/**
 * Turns a datagram that passed the guard into a request for the handlers, and their answer
 * into a datagram. It takes the place of the codec of the library, which writes every packet
 * it receives to the log at debug level: each attribute as the device sent it, on a line of
 * its own. Here only the kind of a packet, its identifier and the peer are logged.
 */
@ChannelHandler.Sharable
public class RadiusDatagramCodec extends ChannelDuplexHandler {

    private static final Logger LOGGER = Logger.getLogger(RadiusDatagramCodec.class);

    private final PacketEncoder packetEncoder;
    private final SecretProvider secretProvider;

    public RadiusDatagramCodec(PacketEncoder packetEncoder, SecretProvider secretProvider) {
        super();
        this.packetEncoder = packetEncoder;
        this.secretProvider = secretProvider;
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) {
        if (msg instanceof DatagramPacket datagram) {
            try {
                read(ctx, datagram);
            } finally {
                ReferenceCountUtil.release(datagram);
            }
        } else {
            ctx.fireChannelRead(msg);
        }
    }

    private void read(ChannelHandlerContext ctx, DatagramPacket datagram) {
        InetSocketAddress sender = datagram.sender();
        String secret = secretProvider.getSharedSecret(sender);
        if (secret == null) {
            LOGGER.warnf("RADIUS packet from %s ignored: no client is configured for it",
                    sender);
            return;
        }
        byte[] wire = ByteBufUtil.getBytes(datagram.content());
        try {
            RadiusPacket packet = packetEncoder.fromByteBuf(datagram.content());
            RequestPasswords.read(packet, secret);
            LOGGER.debugf("%s %d received from %s", PacketType.getPacketTypeName(
                    packet.getType()), packet.getIdentifier(), sender);
            ctx.fireChannelRead(new RequestCtx(packet, new RadiusEndpoint(sender, secret)));
        } catch (RadiusPacketException | RuntimeException e) {
            LOGGER.warnf("RADIUS packet from %s cannot be read: %s", sender,
                    LogText.safe(e.getMessage()));
            if (RadiusWire.isWellFormed(wire)) {
                // the guard let it in and waits for its reply
                ctx.writeAndFlush(UnansweredRequest.from(sender, RadiusWire.identifier(wire),
                        RadiusWire.authenticator(wire)));
            }
        }
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
        if (msg instanceof ResponseCtx reply) {
            write(ctx, reply, promise);
        } else {
            ctx.write(msg, promise);
        }
    }

    private void write(ChannelHandlerContext ctx, ResponseCtx reply, ChannelPromise promise) {
        InetSocketAddress peer = reply.getEndpoint().getAddress();
        DatagramPacket datagram;
        try {
            RadiusPacket packet = reply.getResponse();
            datagram = new DatagramPacket(Unpooled.wrappedBuffer(PacketBytes.reply(packet,
                    reply.getRequest().getAuthenticator(), reply.getEndpoint().getSecret())),
                    peer, localAddress(ctx));
            LOGGER.debugf("%s %d sent to %s", PacketType.getPacketTypeName(packet.getType()),
                    packet.getIdentifier(), peer);
        } catch (RuntimeException e) {
            LOGGER.warnf("RADIUS reply to %s cannot be written: %s", peer,
                    LogText.safe(e.getMessage()));
            // tell the guard that no reply follows
            ctx.write(UnansweredRequest.from(reply), promise);
            return;
        }
        ctx.write(datagram, promise);
    }

    private static InetSocketAddress localAddress(ChannelHandlerContext ctx) {
        return ctx.channel().localAddress() instanceof InetSocketAddress local ? local : null;
    }
}
