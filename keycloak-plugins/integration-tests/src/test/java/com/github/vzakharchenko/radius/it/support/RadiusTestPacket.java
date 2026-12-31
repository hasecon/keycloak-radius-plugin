package com.github.vzakharchenko.radius.it.support;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A RADIUS packet as plain bytes (RFC 2865). Deliberately independent of the library the plugin
 * uses, so the tests can also send packets that a well-behaved client never would.
 */
public final class RadiusTestPacket {

    public static final int ACCESS_REQUEST = 1;
    public static final int ACCESS_ACCEPT = 2;
    public static final int ACCESS_REJECT = 3;
    public static final int ACCOUNTING_REQUEST = 4;
    public static final int ACCOUNTING_RESPONSE = 5;
    public static final int ACCESS_CHALLENGE = 11;

    public static final int USER_NAME = 1;
    public static final int USER_PASSWORD = 2;
    public static final int NAS_IP_ADDRESS = 4;
    public static final int REPLY_MESSAGE = 18;
    public static final int CLASS = 25;
    public static final int FRAMED_IP_ADDRESS = 8;
    public static final int CALLED_STATION_ID = 30;
    public static final int NAS_IDENTIFIER = 32;
    public static final int PROXY_STATE = 33;
    public static final int ACCT_STATUS_TYPE = 40;
    public static final int ACCT_SESSION_ID = 44;
    public static final int MESSAGE_AUTHENTICATOR = 80;

    public static final int HEADER_LENGTH = 20;
    public static final int AUTHENTICATOR_OFFSET = 4;
    public static final int AUTHENTICATOR_LENGTH = 16;

    /** One attribute: type and raw value. */
    public record Attribute(int type, byte[] value) {
        public String text() {
            return new String(value, StandardCharsets.UTF_8);
        }
    }

    private final int code;
    private final int identifier;
    private byte[] authenticator = new byte[AUTHENTICATOR_LENGTH];
    private final List<Attribute> attributes = new ArrayList<>();

    public RadiusTestPacket(int code, int identifier) {
        this.code = code;
        this.identifier = identifier;
    }

    public int code() {
        return code;
    }

    public int identifier() {
        return identifier;
    }

    public byte[] authenticator() {
        return authenticator.clone();
    }

    public RadiusTestPacket authenticator(byte[] value) {
        this.authenticator = value.clone();
        return this;
    }

    public List<Attribute> attributes() {
        return List.copyOf(attributes);
    }

    public RadiusTestPacket add(int type, byte[] value) {
        attributes.add(new Attribute(type, value.clone()));
        return this;
    }

    public RadiusTestPacket add(int type, String value) {
        return add(type, value.getBytes(StandardCharsets.UTF_8));
    }

    public RadiusTestPacket addInteger(int type, int value) {
        return add(type, new byte[]{(byte) (value >>> 24), (byte) (value >>> 16),
                (byte) (value >>> 8), (byte) value});
    }

    public List<Attribute> all(int type) {
        return attributes.stream().filter(a -> a.type() == type).toList();
    }

    public Attribute first(int type) {
        return attributes.stream().filter(a -> a.type() == type).findFirst().orElse(null);
    }

    /** Position of the first attribute of this type, or -1. */
    public int indexOf(int type) {
        for (int i = 0; i < attributes.size(); i++) {
            if (attributes.get(i).type() == type) {
                return i;
            }
        }
        return -1;
    }

    public byte[] encode() {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        for (Attribute attribute : attributes) {
            body.write(attribute.type());
            body.write(attribute.value().length + 2);
            body.writeBytes(attribute.value());
        }
        int length = HEADER_LENGTH + body.size();
        ByteArrayOutputStream out = new ByteArrayOutputStream(length);
        out.write(code);
        out.write(identifier);
        out.write(length >>> 8);
        out.write(length);
        out.writeBytes(authenticator);
        out.writeBytes(body.toByteArray());
        return out.toByteArray();
    }

    public static RadiusTestPacket decode(byte[] data, int received) {
        if (received < HEADER_LENGTH) {
            throw new IllegalArgumentException("packet shorter than the RADIUS header");
        }
        int length = ((data[2] & 0xff) << 8) | (data[3] & 0xff);
        if (length < HEADER_LENGTH || length > received) {
            throw new IllegalArgumentException("bad length field " + length + " for " + received
                    + " received bytes");
        }
        RadiusTestPacket packet = new RadiusTestPacket(data[0] & 0xff, data[1] & 0xff);
        packet.authenticator = Arrays.copyOfRange(data, AUTHENTICATOR_OFFSET, HEADER_LENGTH);
        int pos = HEADER_LENGTH;
        while (pos < length) {
            int attributeLength = data[pos + 1] & 0xff;
            if (attributeLength < 2 || pos + attributeLength > length) {
                throw new IllegalArgumentException("bad attribute length at offset " + pos);
            }
            packet.attributes.add(new Attribute(data[pos] & 0xff,
                    Arrays.copyOfRange(data, pos + 2, pos + attributeLength)));
            pos += attributeLength;
        }
        return packet;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("code=" + code + " id=" + identifier);
        for (Attribute attribute : attributes) {
            sb.append(' ').append(attribute.type()).append('=').append(attribute.value().length)
                    .append("b");
        }
        return sb.toString();
    }
}
