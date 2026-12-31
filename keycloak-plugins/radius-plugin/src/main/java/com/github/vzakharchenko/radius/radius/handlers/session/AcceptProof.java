package com.github.vzakharchenko.radius.radius.handlers.session;

import com.github.vzakharchenko.radius.models.NasClient;
import org.keycloak.common.util.Time;
import org.keycloak.crypto.Algorithm;
import org.keycloak.crypto.KeyUse;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.SingleUseObjectProvider;
import org.keycloak.models.UserModel;
import org.tinyradius.attribute.Attributes;
import org.tinyradius.attribute.RadiusAttribute;
import org.tinyradius.packet.RadiusPacket;

import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;

/**
 * Proof that this server accepted a login, carried in a Class attribute (RFC 2865, 5.25) of
 * the Access-Accept. A device sends the attribute back, unchanged, in its accounting
 * records. An Accounting Start only creates a Keycloak session when it carries the proof of
 * a recent login of the same user through the same device, so a device cannot create
 * sessions for users who never logged in through it.
 * <p>
 * The proof is a time, a random number and an HMAC-SHA256 over realm, user, device, time and
 * that number. The key is derived from the realm's HS512 key, which all nodes of a cluster
 * share.
 * <p>
 * One login gives one session: the first Accounting Start that carries a proof takes it, and
 * a Start for another session with the same proof is refused. The random number keeps the
 * proofs of two logins in the same second apart.
 */
public final class AcceptProof {

    /** How long after the Access-Accept an Accounting Start may still create a session. */
    public static final Duration VALIDITY = Duration.ofMinutes(5);

    private static final int CLASS = 25;
    private static final byte[] MARK = {'K', 'R', 'P', 1};
    private static final int MAC_BYTES = 16;
    private static final int NONCE_BYTES = 8;
    private static final int SIGNED = MARK.length + Long.BYTES + NONCE_BYTES;
    private static final int LENGTH = SIGNED + MAC_BYTES;
    private static final String TAKEN = "radius.accept.";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final long CLOCK_SKEW_SECONDS = 60;
    private static final String HMAC = "HmacSHA256";
    private static final byte[] PURPOSE = "keycloak-radius-plugin/accounting-accept/v1"
            .getBytes(StandardCharsets.UTF_8);

    private AcceptProof() {
    }

    /**
     * Adds the proof to an Access-Accept, if the device of this request does accounting.
     */
    public static void addTo(RadiusPacket accept, KeycloakSession session,
                             RealmModel realm, UserModel user) {
        NasClient device = NasClient.of(session);
        if (device != null && device.isAccounting()) {
            accept.addAttribute(Attributes.createAttribute(accept.getDictionary(), -1, CLASS,
                    issue(session, realm, user, Time.currentTimeSeconds())));
        }
    }

    /* default */ static byte[] issue(KeycloakSession session, RealmModel realm,
                                      UserModel user, long issuedAt) {
        byte[] nonce = new byte[NONCE_BYTES];
        RANDOM.nextBytes(nonce);
        byte[] signed = ByteBuffer.allocate(SIGNED).put(MARK).putLong(issuedAt).put(nonce)
                .array();
        return ByteBuffer.allocate(LENGTH).put(signed)
                .put(mac(session, realm, user, signed), 0, MAC_BYTES).array();
    }

    /**
     * @return true if the accounting record carries the proof of a recent login of this user
     * through the device that sent the record
     */
    public static boolean isIn(RadiusPacket accounting, KeycloakSession session,
                               RealmModel realm, UserModel user) {
        return find(accounting, session, realm, user).isPresent();
    }

    /**
     * @return the proof of a recent login of this user through the device that sent the
     * record, if the record carries one
     */
    public static Optional<byte[]> find(RadiusPacket accounting, KeycloakSession session,
                                        RealmModel realm, UserModel user) {
        if (NasClient.of(session) == null) {
            return Optional.empty();
        }
        return accounting.getAttributes(CLASS).stream().map(RadiusAttribute::getValue)
                .filter(value -> matches(value, session, realm, user))
                .findFirst();
    }

    /**
     * Takes the proof for one accounting session. Keycloak's store for single use objects is
     * shared by the nodes of a cluster and forgets the proof when it has expired anyway.
     *
     * @param proof               a proof that {@link #find} returned
     * @param accountingSessionId the Acct-Session-Id of the Accounting Start
     * @return false if the proof already started another session; true for the first Start
     * and for a repeated Start of the same session
     */
    public static boolean claim(KeycloakSession session, byte[] proof,
                                String accountingSessionId) {
        SingleUseObjectProvider taken = session.singleUseObjects();
        String key = TAKEN + HexFormat.of().formatHex(proof, MARK.length, LENGTH);
        String owner = key + '.' + HexFormat.of().formatHex(sha256(accountingSessionId));
        long seconds = VALIDITY.toSeconds() + CLOCK_SKEW_SECONDS;
        if (taken.putIfAbsent(key, seconds)) {
            taken.put(owner, seconds, Map.of());
            return true;
        }
        return taken.contains(owner);
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(String.valueOf(value).getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is part of every Java runtime", e);
        }
    }

    private static boolean matches(byte[] value, KeycloakSession session,
                                   RealmModel realm, UserModel user) {
        if (value == null || value.length != LENGTH
                || !Arrays.equals(value, 0, MARK.length, MARK, 0, MARK.length)) {
            return false;
        }
        long issuedAt = ByteBuffer.wrap(value, MARK.length, Long.BYTES).getLong();
        long age = Time.currentTimeSeconds() - issuedAt;
        byte[] expected = Arrays.copyOf(
                mac(session, realm, user, Arrays.copyOf(value, SIGNED)), MAC_BYTES);
        byte[] received = Arrays.copyOfRange(value, LENGTH - MAC_BYTES, LENGTH);
        return MessageDigest.isEqual(expected, received)
                && age >= -CLOCK_SKEW_SECONDS && age <= VALIDITY.toSeconds();
    }

    private static byte[] mac(KeycloakSession session, RealmModel realm, UserModel user,
                              byte[] signed) {
        try {
            // a key of its own, so that the proof can never be taken for a Keycloak token
            Mac derive = keyed(session.keys()
                    .getActiveKey(realm, KeyUse.SIG, Algorithm.HS512).getSecretKey());
            Mac mac = keyed(new SecretKeySpec(derive.doFinal(PURPOSE), HMAC));
            field(mac, realm.getId());
            field(mac, user.getId());
            field(mac, NasClient.of(session).getName());
            return mac.doFinal(signed);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("the proof of an Access-Accept cannot be made", e);
        }
    }

    private static Mac keyed(SecretKey key) throws GeneralSecurityException {
        Mac mac = Mac.getInstance(HMAC);
        mac.init(key);
        return mac;
    }

    /** Length first, so that two fields can never be read as one. */
    private static void field(Mac mac, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        mac.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
        mac.update(bytes);
    }
}
