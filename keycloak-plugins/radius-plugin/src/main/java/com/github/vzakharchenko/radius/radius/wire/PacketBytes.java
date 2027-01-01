package com.github.vzakharchenko.radius.radius.wire;

import org.tinyradius.attribute.RadiusAttribute;
import org.tinyradius.attribute.VendorSpecificAttribute;
import org.tinyradius.packet.RadiusPacket;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

import static com.github.vzakharchenko.radius.radius.wire.RadiusWire.AUTHENTICATOR_LENGTH;
import static com.github.vzakharchenko.radius.radius.wire.RadiusWire.MAX_LENGTH;

/**
 * Writes a packet of the RADIUS library as the bytes that go on the wire. The library can do
 * that itself ({@code PacketEncoder.toByteBuf}, {@code RadiusPacket.encodeResponse}), but for
 * every packet it takes buffers from Netty that it never gives back. The collector frees
 * them, yet Netty's count of unpooled memory ({@code netty_allocator_memory_used}) only ever
 * rises, by about 570 bytes a login: a line on a dashboard that looks like a leak. So the
 * plugin writes the bytes itself, without a buffer of Netty.
 */
public final class PacketBytes {

    private static final int VENDOR_SPECIFIC = 26;
    /** Type, length and vendor id: a vendor attribute holds at least one byte more. */
    private static final int VENDOR_HEADER = 6;
    private static final int LONGEST_ATTRIBUTE = 255;

    private PacketBytes() {
    }

    /**
     * @return the packet as bytes, with the authenticator it holds: a request that the
     * library has encoded ({@code encodeRequest})
     */
    public static byte[] request(RadiusPacket packet) {
        return encode(packet, packet.getAuthenticator());
    }

    /**
     * @return the reply as bytes, with the Response Authenticator of RFC 2865 section 3
     */
    public static byte[] reply(RadiusPacket response, byte[] requestAuthenticator,
                               String secret) {
        if (secret == null || secret.isEmpty()) {
            throw new IllegalArgumentException("a reply needs a shared secret");
        }
        byte[] unsigned = encode(response, requestAuthenticator);
        return RadiusWire.withAuthenticator(unsigned, RadiusDigests.responseAuthenticator(
                unsigned, requestAuthenticator, secret.getBytes(StandardCharsets.UTF_8)));
    }

    private static byte[] encode(RadiusPacket packet, byte[] authenticator) {
        if (authenticator == null || authenticator.length != AUTHENTICATOR_LENGTH) {
            throw new IllegalArgumentException("a packet needs an authenticator of "
                    + AUTHENTICATOR_LENGTH + " bytes");
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        bytes.write(packet.getType());
        bytes.write(packet.getIdentifier());
        // the length, filled in below
        bytes.write(0);
        bytes.write(0);
        bytes.writeBytes(authenticator);
        for (RadiusAttribute attribute : packet.getAttributes()) {
            bytes.writeBytes(attribute instanceof VendorSpecificAttribute vendor
                    ? vendorSpecific(vendor) : attribute.toByteArray());
        }
        byte[] encoded = bytes.toByteArray();
        if (encoded.length > MAX_LENGTH) {
            throw new IllegalArgumentException("the packet is longer than " + MAX_LENGTH
                    + " bytes");
        }
        RadiusWire.setLength(encoded);
        return encoded;
    }

    /** As {@code VendorSpecificAttribute.toByteArray}, which takes a buffer of Netty. */
    private static byte[] vendorSpecific(VendorSpecificAttribute attribute) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        bytes.write(VENDOR_SPECIFIC);
        bytes.write(0);
        bytes.writeBytes(ByteBuffer.allocate(Integer.BYTES).putInt(attribute.getVendorId())
                .array());
        for (RadiusAttribute sub : attribute.getSubAttributes()) {
            bytes.writeBytes(sub.toByteArray());
        }
        byte[] encoded = bytes.toByteArray();
        if (encoded.length <= VENDOR_HEADER || encoded.length > LONGEST_ATTRIBUTE) {
            throw new IllegalArgumentException("a vendor attribute of " + encoded.length
                    + " bytes cannot be sent");
        }
        encoded[1] = (byte) encoded.length;
        return encoded;
    }
}
