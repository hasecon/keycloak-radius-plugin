package com.github.vzakharchenko.radius.it.support;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

/** One-time codes of RFC 4226 (HOTP) and RFC 6238 (TOTP): HMAC-SHA1, six digits. */
public final class OtpCodes {

    private static final int PERIOD_SECONDS = 30;

    private OtpCodes() {
    }

    public static String hotp(String secret, long counter) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA1"));
            byte[] hash = mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(counter).array());
            int offset = hash[hash.length - 1] & 0x0f;
            int binary = (hash[offset] & 0x7f) << 24 | (hash[offset + 1] & 0xff) << 16
                    | (hash[offset + 2] & 0xff) << 8 | hash[offset + 3] & 0xff;
            return String.format("%06d", binary % 1_000_000);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The code of the current period. */
    public static String totp(String secret) {
        return totp(secret, 0);
    }

    /**
     * The code a token shows whose clock is a number of periods ahead (or, negative, behind).
     */
    public static String totp(String secret, int periodsAhead) {
        return hotp(secret, System.currentTimeMillis() / 1000 / PERIOD_SECONDS + periodsAhead);
    }

    /** Seconds until the current TOTP period ends. */
    public static long secondsLeftInPeriod() {
        return PERIOD_SECONDS - System.currentTimeMillis() / 1000 % PERIOD_SECONDS;
    }
}
