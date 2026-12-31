package com.github.vzakharchenko.radsec.codec;

import com.github.vzakharchenko.radius.models.RadSecSettings;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToMessageCodec;
import org.jboss.logging.Logger;
import org.tinyradius.packet.PacketEncoder;
import org.tinyradius.packet.RadiusPacket;
import org.tinyradius.server.RequestCtx;
import org.tinyradius.server.ResponseCtx;
import org.tinyradius.util.RadiusEndpoint;
import org.tinyradius.util.RadiusPacketException;

import java.net.InetSocketAddress;
import java.util.List;

/**
 * Turns one framed, checked RADIUS packet of a TLS connection into a request for the
 * handlers, and their answer into bytes. The shared secret is the fixed one of RFC 6614.
 * Packets are never written to the log: with a public secret they are as good as plain text.
 */
@ChannelHandler.Sharable
public class RadSecCodec extends MessageToMessageCodec<ByteBuf, ResponseCtx> {

    private static final Logger LOGGER = Logger.getLogger(RadSecCodec.class);
    private static final int AUTHENTICATOR_LENGTH = 16;

    private final PacketEncoder packetEncoder;

    public RadSecCodec(PacketEncoder packetEncoder) {
        super();
        this.packetEncoder = packetEncoder;
    }

    @Override
    protected void encode(ChannelHandlerContext ctx, ResponseCtx msg, List<Object> out) {
        try {
            RadiusPacket packet = msg.getResponse().encodeResponse(
                    RadSecSettings.FIXED_SECRET, msg.getRequest().getAuthenticator());
            out.add(packetEncoder.toByteBuf(packet));
        } catch (RadiusPacketException e) {
            LOGGER.error("RADIUS reply to " + ctx.channel().remoteAddress()
                    + " cannot be encoded: " + e.getMessage(), e);
        }
    }

    @Override
    protected void decode(ChannelHandlerContext ctx, ByteBuf msg, List<Object> out) {
        InetSocketAddress remoteAddress = (InetSocketAddress) ctx.channel().remoteAddress();
        try {
            RadiusPacket packet = packetEncoder.fromByteBuf(msg);
            packet.verify(RadSecSettings.FIXED_SECRET, new byte[AUTHENTICATOR_LENGTH]);
            out.add(new RequestCtx(packet,
                    new RadiusEndpoint(remoteAddress, RadSecSettings.FIXED_SECRET)));
        } catch (RadiusPacketException | RuntimeException e) {
            LOGGER.warnf("RadSec connection from %s closed: %s", remoteAddress, e.getMessage());
            ctx.close();
        }
    }
}
