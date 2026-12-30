package com.github.vzakharchenko.radius.password;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Encrypts the RADIUS password of a user before it goes into the Keycloak database. CHAP and
 * MSCHAPv2 need the password itself, so it cannot be hashed; with AES-256-GCM and a key that
 * is kept outside the database, a copy of the database does not give the passwords away.
 * <p>
 * The key is 32 random bytes in Base64 ("openssl rand -base64 32"), from the environment
 * variable {@value #ENVIRONMENT_VARIABLE} or from "credentialEncryptionKey" in radius.config.
 */
public final class CredentialCipher {

    public static final String ENVIRONMENT_VARIABLE = "RADIUS_CREDENTIAL_KEY";
    private static final String MARK = "enc:v1:";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int KEY_BYTES = 32;
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String MALFORMED = "radius.config: the key for RADIUS passwords "
            + "(\"credentialEncryptionKey\" or " + ENVIRONMENT_VARIABLE + ") must be 32 bytes "
            + "in Base64, as made by \"openssl rand -base64 32\"";

    private CredentialCipher() {
    }

    /**
     * @param configured      the value of "credentialEncryptionKey" in radius.config, or null
     * @param fromEnvironment the value of the environment variable, or null; it wins
     * @return the key, or null if none is configured
     */
    public static SecretKey key(String configured, String fromEnvironment) {
        String value = fromEnvironment == null || fromEnvironment.isBlank()
                ? configured : fromEnvironment;
        if (value == null || value.isBlank()) {
            return null;
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(value.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(MALFORMED, e);
        }
        if (bytes.length != KEY_BYTES) {
            throw new IllegalStateException(MALFORMED);
        }
        return new SecretKeySpec(bytes, "AES");
    }

    public static boolean isSealed(String stored) {
        return stored != null && stored.startsWith(MARK);
    }

    /**
     * @return the password in the form that is stored
     * @throws IllegalStateException without a key: a RADIUS password is not stored readable
     */
    public static String seal(String password, SecretKey key) {
        if (key == null) {
            throw new IllegalStateException("RADIUS passwords cannot be stored: no "
                    + "\"credentialEncryptionKey\" is configured in radius.config");
        }
        byte[] nonce = new byte[NONCE_BYTES];
        RANDOM.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
            byte[] sealed = cipher.doFinal(password.getBytes(StandardCharsets.UTF_8));
            return MARK + Base64.getEncoder().encodeToString(ByteBuffer
                    .allocate(nonce.length + sealed.length).put(nonce).put(sealed).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("the RADIUS password could not be encrypted", e);
        }
    }

    /**
     * @param stored what the database holds: an encrypted password, or a readable one from
     *               before 2.0
     * @return the password
     * @throws IllegalStateException if it is encrypted and the key is missing or not the one
     *                               it was encrypted with
     */
    public static String open(String stored, SecretKey key) {
        if (!isSealed(stored)) {
            return stored;
        }
        if (key == null) {
            throw new IllegalStateException("an encrypted RADIUS password cannot be read: no "
                    + "\"credentialEncryptionKey\" is configured in radius.config");
        }
        try {
            byte[] data = Base64.getDecoder().decode(stored.substring(MARK.length()));
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key,
                    new GCMParameterSpec(TAG_BITS, data, 0, NONCE_BYTES));
            return new String(cipher.doFinal(data, NONCE_BYTES, data.length - NONCE_BYTES),
                    StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("an encrypted RADIUS password cannot be read: it "
                    + "was encrypted with another key, or it is damaged", e);
        }
    }
}
