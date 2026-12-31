package com.github.vzakharchenko.radius.radius.wire;

import java.security.MessageDigest;
import java.util.Arrays;

import static com.github.vzakharchenko.radius.radius.wire.RadiusWire.AUTHENTICATOR_LENGTH;
import static com.github.vzakharchenko.radius.radius.wire.RadiusWire.HEADER_LENGTH;
import static com.github.vzakharchenko.radius.radius.wire.RadiusWire.MAX_LENGTH;
import static com.github.vzakharchenko.radius.radius.wire.RadiusWire.MESSAGE_AUTHENTICATOR;

/**
 * The Message-Authenticator attribute (RFC 2869 section 5.14, RFC 3579 section 3.2): an HMAC-MD5
 * over the whole packet. It is what stops the BlastRADIUS forgery of CVE-2024-3596, provided it
 * is required on requests and is the first attribute of every reply.
 */
public final class MessageAuthenticator {

    /** Outcome of checking a packet. */
    public enum Verdict { VALID, ABSENT, INVALID }

    private static final int ATTRIBUTE_HEADER = 2;
    private static final int ATTRIBUTE_LENGTH = ATTRIBUTE_HEADER + AUTHENTICATOR_LENGTH;

    private MessageAuthenticator() {
    }

    /**
     * @param packet            a well-formed packet (see {@link RadiusWire#isWellFormed})
     * @param hmacAuthenticator the value the sender had in the authenticator field when it
     *                          computed the HMAC: the Request Authenticator for an Access-Request
     *                          and for every reply, sixteen zero octets for a Disconnect- or
     *                          CoA-Request
     */
    public static Verdict verify(byte[] packet, byte[] secret, byte[] hmacAuthenticator) {
        int offset = RadiusWire.indexOf(packet, MESSAGE_AUTHENTICATOR, HEADER_LENGTH);
        if (offset < 0) {
            return Verdict.ABSENT;
        }
        boolean single = RadiusWire.indexOf(packet, MESSAGE_AUTHENTICATOR,
                offset + RadiusWire.attributeLength(packet, offset)) < 0;
        if (!single || RadiusWire.attributeLength(packet, offset) != ATTRIBUTE_LENGTH) {
            return Verdict.INVALID;
        }
        int valueOffset = offset + ATTRIBUTE_HEADER;
        byte[] received = Arrays.copyOfRange(packet, valueOffset,
                valueOffset + AUTHENTICATOR_LENGTH);
        byte[] zeroed = RadiusWire.withAuthenticator(packet, hmacAuthenticator);
        Arrays.fill(zeroed, valueOffset, valueOffset + AUTHENTICATOR_LENGTH, (byte) 0);
        return MessageDigest.isEqual(RadiusDigests.hmacMd5(secret, zeroed), received)
                ? Verdict.VALID : Verdict.INVALID;
    }

    /**
     * Puts a fresh Message-Authenticator in front of all other attributes; one that the packet
     * already carried is replaced.
     *
     * @return a new packet with hmacAuthenticator in its authenticator field
     * @throws IllegalArgumentException if the packet would exceed the RADIUS maximum length
     */
    public static byte[] signFirst(byte[] packet, byte[] secret, byte[] hmacAuthenticator) {
        byte[] rest = withoutMessageAuthenticator(packet);
        if (HEADER_LENGTH + ATTRIBUTE_LENGTH + rest.length > MAX_LENGTH) {
            throw new IllegalArgumentException("no room for a Message-Authenticator in a "
                    + packet.length + " byte packet");
        }
        byte[] signed = new byte[HEADER_LENGTH + ATTRIBUTE_LENGTH + rest.length];
        System.arraycopy(packet, 0, signed, 0, HEADER_LENGTH);
        System.arraycopy(hmacAuthenticator, 0, signed, RadiusWire.AUTHENTICATOR_OFFSET,
                AUTHENTICATOR_LENGTH);
        signed[HEADER_LENGTH] = (byte) MESSAGE_AUTHENTICATOR;
        signed[HEADER_LENGTH + 1] = (byte) ATTRIBUTE_LENGTH;
        System.arraycopy(rest, 0, signed, HEADER_LENGTH + ATTRIBUTE_LENGTH, rest.length);
        RadiusWire.setLength(signed);
        byte[] mac = RadiusDigests.hmacMd5(secret, signed);
        System.arraycopy(mac, 0, signed, HEADER_LENGTH + ATTRIBUTE_HEADER, AUTHENTICATOR_LENGTH);
        return signed;
    }

    /**
     * Signs a reply: Message-Authenticator first, then the Response Authenticator over the
     * result.
     */
    public static byte[] signResponse(byte[] response, byte[] requestAuthenticator,
                                      byte[] secret) {
        byte[] signed = signFirst(response, secret, requestAuthenticator);
        return RadiusWire.withAuthenticator(signed,
                RadiusDigests.responseAuthenticator(signed, requestAuthenticator, secret));
    }

    /**
     * Signs a request whose authenticator is a hash of the packet (Disconnect-, CoA- and
     * Accounting-Request): the HMAC is computed over a zero authenticator (RFC 5176 section
     * 3.5), then the Request Authenticator over the result.
     */
    public static byte[] signHashedRequest(byte[] request, byte[] secret) {
        byte[] signed = signFirst(request, secret, new byte[AUTHENTICATOR_LENGTH]);
        return RadiusWire.withAuthenticator(signed,
                RadiusDigests.hashedRequestAuthenticator(signed, secret));
    }

    private static byte[] withoutMessageAuthenticator(byte[] packet) {
        byte[] rest = new byte[packet.length - HEADER_LENGTH];
        int length = 0;
        int pos = HEADER_LENGTH;
        while (pos < packet.length) {
            int attributeLength = RadiusWire.attributeLength(packet, pos);
            if ((packet[pos] & 0xff) != MESSAGE_AUTHENTICATOR) {
                System.arraycopy(packet, pos, rest, length, attributeLength);
                length += attributeLength;
            }
            pos += attributeLength;
        }
        return Arrays.copyOf(rest, length);
    }
}
