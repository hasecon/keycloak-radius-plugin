package com.github.vzakharchenko.radsec.server;

import com.github.vzakharchenko.radius.models.RadSecSettings;
import com.github.vzakharchenko.radius.models.RadiusServerSettings;
import com.github.vzakharchenko.radius.radius.wire.MessageAuthenticator;
import com.github.vzakharchenko.radius.radius.wire.MessageAuthenticator.Verdict;
import com.github.vzakharchenko.radius.radius.wire.RadiusWire;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import com.github.vzakharchenko.radsec.providers.IRadiusRadSecHandlerProvider;
import com.github.vzakharchenko.radsec.test.RadSecPackets;
import com.github.vzakharchenko.radsec.test.RadSecTestSettings;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelInboundHandlerAdapter;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import javax.net.ssl.SSLSocket;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

/**
 * The listener with real TLS connections over the loopback interface.
 */
public class RadSecServerProviderTest extends AbstractRadiusTest {

    @ChannelHandler.Sharable
    private static final class NoHandler extends ChannelInboundHandlerAdapter {
    }

    private RadSecServerProvider server;

    private void start(RadSecSettings radSec) {
        RadiusServerSettings settings = new RadiusServerSettings();
        settings.setRadSecSettings(radSec);
        when(configuration.getRadiusSettings()).thenReturn(settings);
        when(getProvider(IRadiusRadSecHandlerProvider.class).getChannelHandler(session))
                .thenReturn(new NoHandler());
        server = new RadSecServerProvider(session);
    }

    private void startWithTheTestCertificateListed() {
        start(RadSecTestSettings.settings(List.of(), List.of(RadSecTestSettings.FINGERPRINT)));
    }

    @AfterMethod(alwaysRun = true)
    public void afterMethods() {
        if (server != null) {
            server.stop();
            server = null;
        }
    }

    private SSLSocket connect(boolean withCertificate) throws IOException {
        SSLSocket socket = (SSLSocket) RadSecTestSettings.clientContext(withCertificate)
                .getSocketFactory().createSocket("127.0.0.1", server.port());
        socket.setSoTimeout(5000);
        return socket;
    }

    /** @return the reply to a Status-Server, or null if the server ended the connection */
    private static byte[] statusServer(SSLSocket socket, byte[] request) {
        try {
            socket.getOutputStream().write(request);
            socket.getOutputStream().flush();
            InputStream in = socket.getInputStream();
            byte[] header = in.readNBytes(4);
            if (header.length < 4) {
                return null;
            }
            int length = (header[2] & 0xff) << 8 | header[3] & 0xff;
            byte[] reply = new byte[length];
            System.arraycopy(header, 0, reply, 0, 4);
            return in.readNBytes(reply, 4, length - 4) == length - 4 ? reply : null;
        } catch (IOException e) {
            // TLS alert or reset: the server refused the connection
            return null;
        }
    }

    @Test
    public void deviceWithAListedCertificateIsServed() throws IOException {
        startWithTheTestCertificateListed();
        try (SSLSocket socket = connect(true)) {
            byte[] request = RadSecPackets.signed(RadiusWire.STATUS_SERVER, 21);
            byte[] reply = statusServer(socket, request);
            assertNotNull(reply, "no answer to Status-Server");
            assertEquals(RadiusWire.code(reply), RadiusWire.ACCESS_ACCEPT);
            assertEquals(MessageAuthenticator.verify(reply, RadSecPackets.SECRET,
                    RadiusWire.authenticator(request)), Verdict.VALID);
            String protocol = socket.getSession().getProtocol();
            assertTrue("TLSv1.3".equals(protocol) || "TLSv1.2".equals(protocol), protocol);
        }
    }

    /** K5: before 2.0 any client was served, with or without a certificate. */
    @Test
    public void deviceWithoutACertificateIsRefused() throws IOException {
        startWithTheTestCertificateListed();
        try (SSLSocket socket = connect(false)) {
            assertNull(statusServer(socket, RadSecPackets.signed(RadiusWire.STATUS_SERVER, 22)));
        }
    }

    /** K5: a certificate that the CA vouches for, but that radius.config does not list. */
    @Test
    public void deviceWithACertificateThatIsNotListedIsRefused() throws IOException {
        start(RadSecTestSettings.settings(List.of("some-other-device.example"), List.of()));
        try (SSLSocket socket = connect(true)) {
            assertNull(statusServer(socket, RadSecPackets.signed(RadiusWire.STATUS_SERVER, 23)));
        }
    }

    @Test
    public void oldTlsVersionsAreRefused() throws IOException {
        startWithTheTestCertificateListed();
        try (SSLSocket socket = connect(true)) {
            socket.setEnabledProtocols(new String[]{"TLSv1.1", "TLSv1"});
            assertNull(statusServer(socket, RadSecPackets.signed(RadiusWire.STATUS_SERVER, 24)));
        } catch (IllegalArgumentException e) {
            // this JDK cannot even offer them
        }
    }

    @Test(expectedExceptions = IllegalStateException.class)
    public void unusableTlsSettingsStopTheStart() {
        RadSecSettings settings = RadSecTestSettings.settings(List.of(),
                List.of(RadSecTestSettings.FINGERPRINT));
        settings.setTrustedCertificates("src/test/resources/no-such-ca.pem");
        start(settings);
    }

    @Test
    public void listenerIsNotStartedWhenRadSecIsOff() {
        RadSecSettings settings = new RadSecSettings();
        start(settings);
        assertFalse(server.isStarted());
        server.stop();
    }
}
