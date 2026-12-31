package com.github.vzakharchenko.radsec.server;

import com.github.vzakharchenko.radius.models.RadSecSettings;
import io.netty.handler.ssl.ClientAuth;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import io.netty.handler.ssl.SslProvider;
import io.netty.handler.ssl.SupportedCipherSuiteFilter;

import javax.net.ssl.SSLException;
import java.io.File;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.cert.CertificateEncodingException;
import java.security.cert.CertificateParsingException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;

/**
 * The TLS side of RADIUS over TLS (RFC 6614): TLS 1.3 and 1.2 only, cipher suites with
 * forward secrecy and authenticated encryption only, and a certificate is demanded from every
 * device and checked against the configured CA certificates.
 */
public final class RadSecTls {

    private static final String[] PROTOCOLS = {"TLSv1.3", "TLSv1.2"};
    private static final List<String> CIPHERS = List.of(
            "TLS_AES_256_GCM_SHA384",
            "TLS_AES_128_GCM_SHA256",
            "TLS_CHACHA20_POLY1305_SHA256",
            "TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384",
            "TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384",
            "TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256",
            "TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256",
            "TLS_ECDHE_ECDSA_WITH_CHACHA20_POLY1305_SHA256",
            "TLS_ECDHE_RSA_WITH_CHACHA20_POLY1305_SHA256");
    private static final String PREFIX = "radius.config: radsec: ";
    /** dNSName and iPAddress of the subject alternative names. */
    private static final Set<Object> NAME_TYPES = Set.of(2, 7);

    private RadSecTls() {
    }

    /**
     * Reads the key material once. A file that is missing or unusable is an error: the
     * listener must not come up half configured.
     */
    public static SslContext serverContext(RadSecSettings settings) {
        File certificate = readable("certificate", settings.getCert());
        File privateKey = readable("privateKey", settings.getPrivKey());
        File trusted = readable("trustedCertificates", settings.getTrustedCertificates());
        try {
            return SslContextBuilder.forServer(certificate, privateKey)
                    .sslProvider(SslProvider.JDK)
                    .trustManager(trusted)
                    .clientAuth(ClientAuth.REQUIRE)
                    .protocols(PROTOCOLS)
                    .ciphers(CIPHERS, SupportedCipherSuiteFilter.INSTANCE)
                    .build();
        } catch (SSLException | IllegalArgumentException e) {
            throw new IllegalStateException(PREFIX + "the certificate, key or CA file cannot "
                    + "be used: " + e.getMessage(), e);
        }
    }

    private static File readable(String setting, String path) {
        File file = new File(path == null ? "" : path);
        if (!file.isFile() || !file.canRead()) {
            throw new IllegalStateException(PREFIX + '"' + setting + "\" (" + file
                    .getAbsolutePath() + ") is not a readable file");
        }
        return file;
    }

    /**
     * @return the names a certificate can be listed under: the DNS names and IP addresses of
     * its subject alternative names. The common name is not used (RFC 9525); a certificate
     * without alternative names is listed by its fingerprint.
     */
    public static List<String> names(X509Certificate certificate) {
        List<String> names = new ArrayList<>();
        try {
            Collection<List<?>> alternatives = certificate.getSubjectAlternativeNames();
            if (alternatives != null) {
                alternatives.stream()
                        .filter(entry -> NAME_TYPES.contains(entry.get(0)))
                        .forEach(entry -> names.add(String.valueOf(entry.get(1))));
            }
        } catch (CertificateParsingException e) {
            throw new IllegalStateException("unreadable certificate", e);
        }
        return names;
    }

    /**
     * @return the SHA-256 fingerprint of the certificate, as lower-case hexadecimal digits
     */
    public static String fingerprint(X509Certificate certificate) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(certificate.getEncoded()));
        } catch (NoSuchAlgorithmException | CertificateEncodingException e) {
            throw new IllegalStateException("unreadable certificate", e);
        }
    }
}
