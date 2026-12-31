package com.github.vzakharchenko.radsec.server;

import com.github.vzakharchenko.radius.models.RadSecSettings;
import com.github.vzakharchenko.radsec.test.RadSecTestSettings;
import io.netty.handler.ssl.SslContext;
import org.testng.annotations.Test;

import java.util.List;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class RadSecTlsTest {

    private static RadSecSettings settings() {
        return RadSecTestSettings.settings(List.of(), List.of(RadSecTestSettings.FINGERPRINT));
    }

    @Test
    public void onlyModernTlsWithAuthenticatedEncryptionIsOffered() {
        SslContext context = RadSecTls.serverContext(settings());
        assertTrue(context.isServer());
        assertFalse(context.cipherSuites().isEmpty());
        for (String suite : context.cipherSuites()) {
            assertTrue(suite.contains("_GCM_") || suite.contains("CHACHA20_POLY1305"), suite);
            assertFalse(suite.startsWith("TLS_RSA_"), suite);
        }
        String[] protocols = context.newEngine(io.netty.buffer.UnpooledByteBufAllocator.DEFAULT)
                .getEnabledProtocols();
        assertEquals(List.of(protocols), List.of("TLSv1.3", "TLSv1.2"));
    }

    /** K5: the listener asks every device for a certificate and does not go on without. */
    @Test
    public void clientCertificateIsRequired() {
        assertTrue(RadSecTls.serverContext(settings())
                .newEngine(io.netty.buffer.UnpooledByteBufAllocator.DEFAULT)
                .getNeedClientAuth());
    }

    @Test(expectedExceptions = IllegalStateException.class,
            expectedExceptionsMessageRegExp = ".*trustedCertificates.*not a readable file.*")
    public void missingCaFileStopsTheStart() {
        RadSecSettings settings = settings();
        settings.setTrustedCertificates("");
        RadSecTls.serverContext(settings);
    }

    @Test(expectedExceptions = IllegalStateException.class,
            expectedExceptionsMessageRegExp = ".*privateKey.*not a readable file.*")
    public void missingKeyStopsTheStart() {
        RadSecSettings settings = settings();
        settings.setPrivKey("src/test/resources/no-such.key");
        RadSecTls.serverContext(settings);
    }

    @Test(expectedExceptions = IllegalStateException.class,
            expectedExceptionsMessageRegExp = ".*cannot be used.*")
    public void fileThatIsNotACertificateStopsTheStart() {
        RadSecSettings settings = settings();
        settings.setCert(RadSecTestSettings.PRIVATE_KEY);
        RadSecTls.serverContext(settings);
    }

    @Test
    public void namesAndFingerprintOfACertificate() {
        assertTrue(RadSecTls.names(RadSecTestSettings.certificate())
                .contains(RadSecTestSettings.ALTERNATIVE_NAME));
        assertEquals(RadSecTls.fingerprint(RadSecTestSettings.certificate()),
                RadSecTestSettings.FINGERPRINT.replace(":", "").toLowerCase());
    }
}
