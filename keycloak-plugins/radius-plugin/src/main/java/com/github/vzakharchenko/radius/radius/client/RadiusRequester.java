package com.github.vzakharchenko.radius.radius.client;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import org.tinyradius.packet.PacketEncoder;
import org.tinyradius.packet.RadiusPacket;
import org.tinyradius.util.RadiusPacketException;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/**
 * Sends a request to another RADIUS server or to a NAS and returns its verified answer. The
 * RADIUS library is only used to turn packets into bytes and back; signing, checking and the
 * network are in {@link RadiusExchange}.
 */
public final class RadiusRequester {

    private RadiusRequester() {
    }

    /**
     * @param requireMessageAuthenticator true if an answer to an Access-Request must carry
     *                                      Message-Authenticator
     * @return the answer, or null when no acceptable answer arrived
     */
    public static RadiusPacket request(RadiusPacket request, InetSocketAddress target,
                                       String secret, boolean requireMessageAuthenticator) {
        return request(RadiusExchange.standard(), request, new Target(target, secret,
                requireMessageAuthenticator));
    }

    /** Where a request goes and how its answer is checked. */
    public record Target(InetSocketAddress address, String secret,
                         boolean requireMessageAuthenticator) {
    }

    public static RadiusPacket request(RadiusExchange exchange, RadiusPacket request,
                                       Target target) {
        PacketEncoder encoder = new PacketEncoder(request.getDictionary());
        try {
            byte[] answer = exchange.exchange(target.address(),
                    encode(encoder, request.encodeRequest(target.secret())),
                    target.secret().getBytes(StandardCharsets.UTF_8),
                    target.requireMessageAuthenticator());
            return answer.length == 0 ? null
                    : encoder.fromByteBuf(Unpooled.wrappedBuffer(answer));
        } catch (RadiusPacketException e) {
            throw new IllegalStateException("RADIUS packet could not be encoded or decoded", e);
        }
    }

    private static byte[] encode(PacketEncoder encoder, RadiusPacket request)
            throws RadiusPacketException {
        ByteBuf buffer = encoder.toByteBuf(request);
        try {
            return ByteBufUtil.getBytes(buffer);
        } finally {
            buffer.release();
        }
    }
}
