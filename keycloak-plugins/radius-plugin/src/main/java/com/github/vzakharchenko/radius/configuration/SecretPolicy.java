package com.github.vzakharchenko.radius.configuration;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Minimum requirements for a RADIUS shared secret. RADIUS over UDP protects passwords and
 * replies with nothing but this value, and it can be attacked offline from captured traffic.
 */
public final class SecretPolicy {

    public static final int MIN_LENGTH = 16;
    private static final int MIN_DISTINCT_CHARACTERS = 5;

    private static final Set<String> WELL_KNOWN = Set.of(
            "secret", "radsec", "testing123", "password", "changeme", "radius", "shared",
            "sharedsecret", "mysecret", "mikrotik", "cisco", "admin", "keycloak", "radius-secret",
            "0123456789abcdef", "1234567890123456", "1234567890abcdef", "secretsecretsecret",
            "changemechangeme", "radiusradiusradius");

    /** Fragments that give away a value copied from documentation or an example file. */
    private static final List<String> PLACEHOLDERS = List.of(
            "changeme", "change-me", "change_me", "replace", "placeholder", "example",
            "your-secret", "yoursecret", "your_secret");

    private SecretPolicy() {
    }

    /**
     * @param owner  what the secret belongs to, for the error message
     * @param secret the configured value
     * @throws IllegalStateException if the secret is missing, a well-known default or too weak;
     *                               the message never contains the secret itself
     */
    public static void check(String owner, String secret) {
        String problem = problem(secret);
        if (problem != null) {
            throw new IllegalStateException("radius.config: the shared secret of " + owner + ' '
                    + problem + ". Use a random value of at least " + MIN_LENGTH
                    + " characters, for example from \"openssl rand -base64 24\".");
        }
    }

    /**
     * @return what is wrong with the secret, or null if it is acceptable
     */
    public static String problem(String secret) {
        if (secret == null || secret.isBlank()) {
            return "is missing";
        }
        String lower = secret.toLowerCase(Locale.ROOT);
        if (WELL_KNOWN.contains(lower)) {
            return "is a well-known default";
        }
        if (PLACEHOLDERS.stream().anyMatch(lower::contains)) {
            return "is a placeholder from an example";
        }
        if (secret.length() < MIN_LENGTH) {
            return "is shorter than " + MIN_LENGTH + " characters";
        }
        if (secret.chars().distinct().count() < MIN_DISTINCT_CHARACTERS) {
            return "repeats the same few characters";
        }
        return null;
    }
}
