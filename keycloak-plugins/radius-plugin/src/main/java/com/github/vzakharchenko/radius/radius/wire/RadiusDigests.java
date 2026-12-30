package com.github.vzakharchenko.radius.radius.wire;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;

import static com.github.vzakharchenko.radius.radius.wire.RadiusWire.AUTHENTICATOR_LENGTH;

/**
 * The digests RADIUS prescribes for its authenticators: MD5 (RFC 2865, RFC 2866) and HMAC-MD5
 * (RFC 2869). They are weak by current standards and only as strong as the shared secret; the
 * protocol leaves no choice.
 */
public final class RadiusDigests {

    private RadiusDigests() {
    }

    /**
     * The authenticator of a request whose authenticator is a hash rather than a random value:
     * Accounting-Request (RFC 2866 section 3), Disconnect- and CoA-Request (RFC 5176).
     */
    public static byte[] hashedRequestAuthenticator(byte[] packet, byte[] secret) {
        return md5(RadiusWire.withAuthenticator(packet, new byte[AUTHENTICATOR_LENGTH]),
                secret);
    }

    /**
     * Response Authenticator of RFC 2865 section 3.
     */
    public static byte[] responseAuthenticator(byte[] response, byte[] requestAuthenticator,
                                               byte[] secret) {
        return md5(RadiusWire.withAuthenticator(response, requestAuthenticator), secret);
    }

    public static byte[] md5(byte[] first, byte[] second) {
        try {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            digest.update(first);
            digest.update(second);
            return digest.digest();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("MD5 is not available; RADIUS cannot work", e);
        }
    }

    public static byte[] hmacMd5(byte[] key, byte[] data) {
        try {
            Mac mac = Mac.getInstance("HmacMD5");
            mac.init(new SecretKeySpec(key, "HmacMD5"));
            return mac.doFinal(data);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-MD5 is not available; RADIUS cannot work", e);
        }
    }
}
