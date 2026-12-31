package com.github.vzakharchenko.radius.radius.wire;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * The User-Password attribute of PAP (RFC 2865 section 5.2): the password, padded with zero
 * bytes to a multiple of 16, at most 128, and hidden block by block with MD5 over the shared
 * secret and the previous block. The library reads two blocks only and fails on a third.
 */
public final class PapPassword {

    public static final int USER_PASSWORD = 2;

    private static final int BLOCK = 16;
    private static final int MAX_LENGTH = 128;

    private PapPassword() {
    }

    /**
     * @param hidden               the value of the attribute
     * @param requestAuthenticator of the Access-Request that carries it
     * @return the password the device sent. A password of zero bytes only is returned as it
     * is, as the library does: it matches no password, and the device gets its answer.
     * @throws IllegalArgumentException when the value has not the length of one to eight blocks
     */
    public static String reveal(byte[] hidden, byte[] requestAuthenticator, byte[] secret) {
        if (hidden.length < BLOCK || hidden.length > MAX_LENGTH || hidden.length % BLOCK != 0) {
            throw new IllegalArgumentException("Malformed User-Password attribute");
        }
        byte[] plain = new byte[hidden.length];
        byte[] previous = requestAuthenticator;
        for (int offset = 0; offset < hidden.length; offset += BLOCK) {
            byte[] mask = RadiusDigests.md5(secret, previous);
            for (int i = 0; i < BLOCK; i++) {
                plain[offset + i] = (byte) (hidden[offset + i] ^ mask[i]);
            }
            previous = Arrays.copyOfRange(hidden, offset, offset + BLOCK);
        }
        return new String(plain, 0, lengthWithoutPadding(plain), StandardCharsets.UTF_8);
    }

    private static int lengthWithoutPadding(byte[] plain) {
        int end = 0;
        while (end < plain.length && plain[end] != 0) {
            end++;
        }
        return end == 0 ? plain.length : end;
    }
}
