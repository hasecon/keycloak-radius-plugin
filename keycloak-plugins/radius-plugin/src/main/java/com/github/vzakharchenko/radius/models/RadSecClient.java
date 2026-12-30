package com.github.vzakharchenko.radius.models;

import java.util.Collection;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A device that may connect with RADIUS over TLS, and how its certificate is recognised: by
 * a DNS name or IP address among the subject alternative names of the certificate, or by the
 * SHA-256 fingerprint of the certificate.
 */
public final class RadSecClient {

    private final NasClient nasClient;
    private final Set<String> subjects;
    private final Set<String> fingerprints;

    public RadSecClient(NasClient nasClient, Collection<String> subjects,
                        Collection<String> fingerprints) {
        this.nasClient = nasClient;
        this.subjects = subjects.stream().map(RadSecClient::normalizeName)
                .collect(Collectors.toUnmodifiableSet());
        this.fingerprints = fingerprints.stream().map(RadSecClient::normalizeFingerprint)
                .collect(Collectors.toUnmodifiableSet());
    }

    public static String normalizeName(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * @return the fingerprint as lower-case hexadecimal digits, without "sha256:" and colons
     */
    public static String normalizeFingerprint(String fingerprint) {
        String value = fingerprint.trim().toLowerCase(Locale.ROOT);
        if (value.startsWith("sha256:")) {
            value = value.substring("sha256:".length());
        }
        return value.replace(":", "").replace(" ", "");
    }

    public NasClient getNasClient() {
        return nasClient;
    }

    public Set<String> getSubjects() {
        return subjects;
    }

    public Set<String> getFingerprints() {
        return fingerprints;
    }

    /**
     * @param certificateNames the subject alternative names of a verified certificate
     * @param sha256           the SHA-256 fingerprint of that certificate
     * @return true if the certificate belongs to this client
     */
    public boolean matches(Collection<String> certificateNames, String sha256) {
        return fingerprints.contains(normalizeFingerprint(sha256))
                || certificateNames.stream().map(RadSecClient::normalizeName)
                .anyMatch(subjects::contains);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof RadSecClient
                && nasClient.equals(((RadSecClient) other).nasClient);
    }

    @Override
    public int hashCode() {
        return nasClient.hashCode();
    }

    @Override
    public String toString() {
        return "RadSecClient{" + nasClient.getName() + '}';
    }
}
