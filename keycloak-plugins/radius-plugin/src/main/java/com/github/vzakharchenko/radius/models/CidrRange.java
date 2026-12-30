package com.github.vzakharchenko.radius.models;

import io.netty.util.NetUtil;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;

/**
 * An IPv4 or IPv6 address range in CIDR notation. Only literal addresses are accepted: a host
 * name is never looked up, so DNS cannot change which device is trusted.
 */
public final class CidrRange {

    private static final int BITS_PER_BYTE = 8;
    private static final int BYTE_MASK = 0xff;

    private final byte[] network;
    private final int prefixLength;
    private final String text;

    private CidrRange(byte[] network, int prefixLength, String text) {
        this.network = network;
        this.prefixLength = prefixLength;
        this.text = text;
    }

    /**
     * @param value an address ("10.0.0.1", "2001:db8::1") or a range ("10.0.0.0/24")
     * @throws IllegalArgumentException if the value is not a literal address or range
     */
    public static CidrRange parse(String value) {
        String trimmed = value == null ? "" : value.trim();
        int slash = trimmed.indexOf('/');
        String addressPart = slash < 0 ? trimmed : trimmed.substring(0, slash);
        byte[] address = literal(addressPart, trimmed);
        int bits = address.length * BITS_PER_BYTE;
        int prefix = slash < 0 ? bits : parsePrefix(trimmed, slash, bits);
        return new CidrRange(mask(address, prefix), prefix, trimmed);
    }

    /**
     * @param value one literal IP address
     * @throws IllegalArgumentException if the value is anything else; host names are not
     *                                  looked up
     */
    public static InetAddress address(String value) {
        String trimmed = value == null ? "" : value.trim();
        try {
            return InetAddress.getByAddress(literal(trimmed, trimmed));
        } catch (UnknownHostException e) {
            throw new IllegalArgumentException('"' + trimmed + "\" is not an IP address", e);
        }
    }

    private static int parsePrefix(String value, int slash, int maxBits) {
        try {
            int prefix = Integer.parseInt(value.substring(slash + 1));
            if (prefix >= 0 && prefix <= maxBits) {
                return prefix;
            }
        } catch (NumberFormatException e) {
            // reported below
        }
        throw new IllegalArgumentException("\"" + value + "\" has an invalid prefix length");
    }

    private static byte[] literal(String address, String value) {
        byte[] bytes = NetUtil.createByteArrayFromIpAddressString(address);
        try {
            if (bytes != null) {
                // turns an IPv4-mapped IPv6 address into its IPv4 form
                return InetAddress.getByAddress(bytes).getAddress();
            }
        } catch (UnknownHostException e) {
            // reported below
        }
        throw new IllegalArgumentException('"' + value
                + "\" is not an IP address or CIDR range (host names are not allowed)");
    }

    private static byte[] mask(byte[] address, int prefix) {
        byte[] masked = new byte[address.length];
        for (int i = 0; i < address.length; i++) {
            int bitsInByte = Math.min(BITS_PER_BYTE, Math.max(0, prefix - i * BITS_PER_BYTE));
            int byteMask = BYTE_MASK << (BITS_PER_BYTE - bitsInByte) & BYTE_MASK;
            masked[i] = (byte) (address[i] & byteMask);
        }
        return masked;
    }

    public boolean contains(InetAddress address) {
        if (address == null) {
            return false;
        }
        byte[] bytes = address.getAddress();
        return bytes.length == network.length && Arrays.equals(mask(bytes, prefixLength), network);
    }

    public int getPrefixLength() {
        return prefixLength;
    }

    /**
     * @return true if the range is exactly one address
     */
    public boolean isSingleAddress() {
        return prefixLength == network.length * BITS_PER_BYTE;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof CidrRange && ((CidrRange) other).prefixLength == prefixLength
                && Arrays.equals(((CidrRange) other).network, network);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(network) * BITS_PER_BYTE + prefixLength;
    }

    @Override
    public String toString() {
        return text;
    }
}
