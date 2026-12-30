package com.github.vzakharchenko.radsec.test;

import com.github.vzakharchenko.radius.models.RadSecClient;
import com.github.vzakharchenko.radius.models.RadSecSettings;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;
import java.util.List;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

/**
 * The self-signed test certificate (subject alternative name 192.168.88.1) serves as server certificate, as the CA
 * that is trusted, and as the certificate of a device.
 */
public final class RadSecTestSettings {

    public static final String CERTIFICATE = "src/test/resources/cert.crt";
    public static final String PRIVATE_KEY = "src/test/resources/cert.key";
    public static final String ALTERNATIVE_NAME = "192.168.88.1";
    public static final String FINGERPRINT =
            "CF:DA:DA:A8:80:12:8B:34:2C:78:76:B7:F9:AC:99:9B:F2:86:2E:42:9F:FB:0F:48:74:8C:26:06:83:BC:4C:2B";

    private RadSecTestSettings() {
    }

    /** RadSec on a free port, with one client that is recognised by the given identity. */
    public static RadSecSettings settings(List<String> subjects, List<String> fingerprints) {
        RadSecSettings settings = new RadSecSettings();
        settings.setUseRadSec(true);
        settings.setCert(CERTIFICATE);
        settings.setPrivKey(PRIVATE_KEY);
        settings.setTrustedCertificates(CERTIFICATE);
        settings.setnThreads(1);
        settings.setPort(0);
        settings.setClients(List.of(
                new RadSecClient(RadSecPackets.client(), subjects, fingerprints)));
        return settings;
    }

    public static X509Certificate certificate() {
        try (InputStream in = Files.newInputStream(Path.of(CERTIFICATE))) {
            return (X509Certificate) CertificateFactory.getInstance("X.509")
                    .generateCertificate(in);
        } catch (IOException | GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static PrivateKey privateKey() throws IOException, GeneralSecurityException {
        String pem = Files.readString(Path.of(PRIVATE_KEY), StandardCharsets.US_ASCII)
                .replaceAll("-----[A-Z ]+-----", "").replaceAll("\\s", "");
        return KeyFactory.getInstance("RSA")
                .generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(pem)));
    }

    /**
     * @param withCertificate whether the client presents the test certificate
     */
    public static SSLContext clientContext(boolean withCertificate) {
        try {
            char[] password = "test".toCharArray();
            KeyStore trust = KeyStore.getInstance(KeyStore.getDefaultType());
            trust.load(null, null);
            trust.setCertificateEntry("server", certificate());
            TrustManagerFactory trustManagers = TrustManagerFactory
                    .getInstance(TrustManagerFactory.getDefaultAlgorithm());
            trustManagers.init(trust);
            KeyStore keys = KeyStore.getInstance(KeyStore.getDefaultType());
            keys.load(null, null);
            if (withCertificate) {
                keys.setKeyEntry("device", privateKey(), password,
                        new Certificate[]{certificate()});
            }
            KeyManagerFactory keyManagers = KeyManagerFactory
                    .getInstance(KeyManagerFactory.getDefaultAlgorithm());
            keyManagers.init(keys, password);
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(keyManagers.getKeyManagers(), trustManagers.getTrustManagers(), null);
            return context;
        } catch (IOException | GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
