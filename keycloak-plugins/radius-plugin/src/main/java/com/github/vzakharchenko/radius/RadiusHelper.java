package com.github.vzakharchenko.radius;

import com.github.vzakharchenko.radius.password.PasswordExpiry;
import org.jboss.logging.Logger;
import com.github.vzakharchenko.radius.configuration.IRadiusConfiguration;
import com.github.vzakharchenko.radius.configuration.RadiusConfigHelper;
import com.github.vzakharchenko.radius.models.RadiusServerSettings;
import com.github.vzakharchenko.radius.password.RadiusCredentialModel;
import com.github.vzakharchenko.radius.password.UpdateRadiusPassword;
import com.github.vzakharchenko.radius.providers.IRadiusDictionaryProvider;
import com.github.vzakharchenko.radius.providers.IRadiusServiceProvider;
import org.keycloak.common.util.Time;
import org.keycloak.credential.CredentialModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.tinyradius.packet.RadiusPacket;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

public final class RadiusHelper {

    private static final Logger LOGGER = Logger.getLogger(RadiusHelper.class);

    /** Long enough to be out of reach of guessing, short enough to type in a login form. */
    public static final int MAX_PASSWORD_SIZE = 24;
    private static final char[] PSEUDO = {
            '1', '2', '3', '4', '5', '6', '7',
            '8', '9', 'a', 'b', 'c', 'd', 'e',
            'f', 'g', 'h', 'i', 'j', 'k', 'm',
            'n', 'o', 'p', 'q', 'r', 'u', 's',
            't', 'v', 'w', 'x', 'y', 'z', 'A',
            'B', 'C', 'D', 'E', 'F', 'G', 'H',
            'I', 'J', 'K', 'L', 'M', 'N', 'P',
            'Q', 'R', 'S', 'T', 'U', 'V', 'W',
            'X', 'Y', 'Z'};
    public static final int DEFAULT_REALM = 1;
    // SecureRandom is thread-safe; one instance instead of a new one for every random byte
    private static final SecureRandom RANDOM = getSecureRandom("NativePRNGNonBlocking");

    // filled once from the providers and then only read; a new value replaces the old one
    // as a whole, so request threads never see a collection that is being changed
    private static final AtomicReference<List<String>> REALM_ATTRIBUTES =
            new AtomicReference<>(List.of());

    private static final AtomicReference<Map<String, List<IRadiusServiceProvider>>>
            SERVICE_MAP = new AtomicReference<>(Map.of());

    private RadiusHelper() {
    }

    public static String generatePassword() {

        StringBuilder out = new StringBuilder(MAX_PASSWORD_SIZE);
        for (int i = 0; i < MAX_PASSWORD_SIZE; i++) {
            // nextInt(bound) is uniform; "random byte modulo length" favours some characters
            out.append(PSEUDO[RANDOM.nextInt(PSEUDO.length)]);
        }
        return out.toString();

    }


    /**
     * Compares two secrets without stopping at the first difference, so the time taken does not
     * tell how much of a guess was right. Null never equals anything, not even null.
     */
    public static boolean constantTimeEquals(String expected, String actual) {
        return expected != null && actual != null && MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8));
    }

    public static SecureRandom getSecureRandom() {
        return RANDOM;
    }

    public static SecureRandom getSecureRandom(String alg) {
        try {
            return SecureRandom.getInstance(alg);
        } catch (NoSuchAlgorithmException e) {
            return new SecureRandom();
        }
    }

    public static byte getRandomByte() {
        byte[] bytes = new byte[1];
        RANDOM.nextBytes(bytes);
        return bytes[0];
    }

    public static String getCurrentPassword(UserModel userModel) {
        return getCurrentPassword(null, userModel);
    }

    /**
     * A RADIUS password stored by version 1.x has no date. Where the realm limits the age of
     * passwords, the age of such a password counts from its first use under this version: it
     * is neither refused at once nor accepted for ever.
     */
    private static boolean isTooOld(RealmModel realm, UserModel userModel,
                                    CredentialModel stored) {
        if (stored.getCreatedDate() == null && PasswordExpiry.limitsAge(realm)) {
            stored.setCreatedDate(Time.currentTimeMillis());
            userModel.credentialManager().updateStoredCredential(stored);
        }
        return PasswordExpiry.isExpired(realm, stored);
    }

    private static boolean mustChange(UserModel userModel) {
        return userModel.getRequiredActionsStream()
                .anyMatch(rAction -> Objects.equals(rAction,
                        UpdateRadiusPassword.RADIUS_UPDATE_PASSWORD) ||
                        Objects.equals(rAction,
                                UserModel.RequiredAction.UPDATE_PASSWORD.name()));
    }

    /**
     * @param realm the realm whose password policy limits the age of the RADIUS password, or
     *              null to leave the age unchecked
     * @return the RADIUS password of the user, or null if there is none that may be used
     */
    public static String getCurrentPassword(RealmModel realm, UserModel userModel) {
        CredentialModel stored = userModel.credentialManager()
                .getStoredCredentialsByTypeStream(RadiusCredentialModel.TYPE)
                .findFirst().orElse(null);
        if (stored == null || mustChange(userModel) || isTooOld(realm, userModel, stored)) {
            return null;
        }
        try {
            String password = RadiusCredentialModel.createFromCredentialModel(stored)
                    .getSecret().getPassword();
            sealPasswordOf1x(userModel, stored);
            return password;
        } catch (IllegalStateException e) {
            // fail closed: without the password there is nothing to compare with
            LOGGER.error("the RADIUS password of " + userModel.getUsername()
                    + " cannot be used: " + e.getMessage());
            return null;
        }
    }

    /**
     * Version 1.x stored the RADIUS password readable. With a key configured it is encrypted
     * the first time it is read, so the readable value does not stay in the database until
     * the user happens to set a new password.
     */
    private static void sealPasswordOf1x(UserModel userModel, CredentialModel stored) {
        if (RadiusCredentialModel.sealStored(stored)) {
            userModel.credentialManager().updateStoredCredential(stored);
            LOGGER.debugf("the RADIUS password of %s, stored readable by version 1.x, is "
                    + "now stored encrypted", userModel.getUsername());
        }
    }

    public static String getPassword(
            UserModel userModel
    ) {
        String currentPassword = getCurrentPassword(userModel);
        if (currentPassword == null) {
            throw new IllegalStateException(userModel.getUsername() +
                    " does not have radius password");
        }
        return currentPassword;
    }

    private static List<String> loadRealmAttributes(KeycloakSession session) {
        List<String> loaded = new ArrayList<>();
        for (IRadiusDictionaryProvider provider : session
                .getAllProviders(IRadiusDictionaryProvider.class)) {
            List<String> attributes = provider.getRealmAttributes();
            if (attributes != null) {
                loaded.addAll(attributes);
            }
        }
        return List.copyOf(loaded);
    }

    private static List<String> getRealmAttributes(KeycloakSession session) {
        List<String> attributes = REALM_ATTRIBUTES.get();
        if (attributes.isEmpty()) {
            attributes = loadRealmAttributes(session);
            REALM_ATTRIBUTES.set(attributes);
        }
        return attributes;
    }


    public static boolean isUseRadius() {
        IRadiusConfiguration config = RadiusConfigHelper.getConfig();
        RadiusServerSettings radiusSettings = config.getRadiusSettings();
        return radiusSettings
                .isUseUdpRadius() ||
                radiusSettings
                        .getRadSecSettings()
                        .isUseRadSec();
    }


    private static Map<String, List<IRadiusServiceProvider>> loadServiceMap(
            KeycloakSession session) {
        Map<String, List<IRadiusServiceProvider>> loaded = new HashMap<>();
        for (IRadiusServiceProvider provider : session
                .getAllProviders(IRadiusServiceProvider.class)) {
            loaded.computeIfAbsent(provider.attributeName(), name -> new ArrayList<>())
                    .add(provider);
        }
        loaded.replaceAll((name, providers) -> List.copyOf(providers));
        return Map.copyOf(loaded);
    }

    /** @return the service providers by attribute name; the map cannot be changed */
    public static Map<String, List<IRadiusServiceProvider>> getServiceMap(
            KeycloakSession session) {
        Map<String, List<IRadiusServiceProvider>> services = SERVICE_MAP.get();
        if (services.isEmpty()) {
            services = loadServiceMap(session);
            SERVICE_MAP.set(services);
        }
        return services;
    }

    public static RealmModel getRealm(KeycloakSession session, RadiusPacket radiusPacket) {
        return RadiusRealmResolver.resolve(session, radiusPacket,
                getRealmAttributes(session));
    }

    // use for testing only
    public static void setServiceMap(Map<String, List<IRadiusServiceProvider>> services) {
        SERVICE_MAP.set(Map.copyOf(services));
    }

    // use for testing only
    public static void setRealmAttributes(List<String> realmAttributes) {
        REALM_ATTRIBUTES.set(List.copyOf(realmAttributes));
    }
}
