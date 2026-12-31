package com.github.vzakharchenko.radius.radius.wire;

import java.util.Arrays;

/**
 * RADIUS packets as plain bytes (RFC 2865 section 3). The integrity checks of this plugin work
 * on the bytes that were received or are about to be sent, independent of the RADIUS library.
 */
public final class RadiusWire {

    public static final int ACCESS_REQUEST = 1;
    public static final int ACCESS_ACCEPT = 2;
    public static final int ACCESS_REJECT = 3;
    public static final int ACCOUNTING_REQUEST = 4;
    public static final int ACCOUNTING_RESPONSE = 5;
    public static final int ACCESS_CHALLENGE = 11;
    public static final int STATUS_SERVER = 12;
    public static final int DISCONNECT_REQUEST = 40;
    public static final int COA_REQUEST = 43;

    public static final int PROXY_STATE = 33;
    public static final int MESSAGE_AUTHENTICATOR = 80;

    public static final int HEADER_LENGTH = 20;
    public static final int AUTHENTICATOR_OFFSET = 4;
    public static final int AUTHENTICATOR_LENGTH = 16;
    public static final int MAX_LENGTH = 4096;

    private static final int LENGTH_OFFSET = 2;
    private static final int ATTRIBUTE_HEADER = 2;
    private static final int BYTE_MASK = 0xff;
    private static final int BYTE_BITS = 8;

    private RadiusWire() {
    }

    /**
     * Checks the framing of a received datagram: header, length field and attribute lengths.
     */
    public static boolean isWellFormed(byte[] datagram) {
        if (datagram == null || datagram.length < HEADER_LENGTH) {
            return false;
        }
        int length = lengthField(datagram);
        return length >= HEADER_LENGTH && length <= MAX_LENGTH && length <= datagram.length
                && attributesWellFormed(Arrays.copyOf(datagram, length));
    }

    /**
     * @param datagram a well-formed datagram
     * @return the packet without padding after its length field (RFC 2865 section 3)
     */
    public static byte[] trim(byte[] datagram) {
        return Arrays.copyOf(datagram, lengthField(datagram));
    }

    private static int lengthField(byte[] datagram) {
        return (datagram[LENGTH_OFFSET] & BYTE_MASK) << BYTE_BITS
                | datagram[LENGTH_OFFSET + 1] & BYTE_MASK;
    }

    private static boolean attributesWellFormed(byte[] packet) {
        int pos = HEADER_LENGTH;
        while (pos < packet.length) {
            if (pos + ATTRIBUTE_HEADER > packet.length) {
                return false;
            }
            int attributeLength = packet[pos + 1] & BYTE_MASK;
            if (attributeLength < ATTRIBUTE_HEADER || pos + attributeLength > packet.length) {
                return false;
            }
            pos += attributeLength;
        }
        return true;
    }

    public static int code(byte[] packet) {
        return packet[0] & BYTE_MASK;
    }

    public static int identifier(byte[] packet) {
        return packet[1] & BYTE_MASK;
    }

    public static byte[] authenticator(byte[] packet) {
        return Arrays.copyOfRange(packet, AUTHENTICATOR_OFFSET, HEADER_LENGTH);
    }

    /**
     * @return a copy of the packet with the given value in its authenticator field
     */
    public static byte[] withAuthenticator(byte[] packet, byte[] authenticator) {
        byte[] copy = packet.clone();
        System.arraycopy(authenticator, 0, copy, AUTHENTICATOR_OFFSET, AUTHENTICATOR_LENGTH);
        return copy;
    }

    /**
     * @param from offset to start at; HEADER_LENGTH for the first attribute
     * @return the offset of the next attribute of this type, or -1
     */
    public static int indexOf(byte[] packet, int type, int from) {
        int pos = from;
        while (pos < packet.length) {
            if ((packet[pos] & BYTE_MASK) == type) {
                return pos;
            }
            pos += packet[pos + 1] & BYTE_MASK;
        }
        return -1;
    }

    public static boolean hasAttribute(byte[] packet, int type) {
        return indexOf(packet, type, HEADER_LENGTH) >= 0;
    }

    public static int attributeLength(byte[] packet, int offset) {
        return packet[offset + 1] & BYTE_MASK;
    }

    public static void setLength(byte[] packet) {
        packet[LENGTH_OFFSET] = (byte) (packet.length >>> BYTE_BITS);
        packet[LENGTH_OFFSET + 1] = (byte) packet.length;
    }
}
