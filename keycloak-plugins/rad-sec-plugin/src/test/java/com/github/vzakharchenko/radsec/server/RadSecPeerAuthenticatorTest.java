package com.github.vzakharchenko.radsec.server;

import com.github.vzakharchenko.radius.radius.handlers.NasClientResolver;
import com.github.vzakharchenko.radsec.test.RadSecTestSettings;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.ssl.SslHandshakeCompletionEvent;
import io.netty.handler.timeout.IdleStateEvent;
import org.testng.annotations.Test;

import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLSession;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

public class RadSecPeerAuthenticatorTest {

    private EmbeddedChannel channel;
    private RadSecPeerAuthenticator authenticator;

    private ChannelHandlerContext listed(List<String> subjects, List<String> fingerprints) {
        authenticator = new RadSecPeerAuthenticator(
                RadSecTestSettings.settings(subjects, fingerprints));
        channel = new EmbeddedChannel(authenticator);
        return channel.pipeline().context(authenticator);
    }

    @Test
    public void certificateListedByNameIsRecognised() {
        ChannelHandlerContext ctx = listed(List.of(RadSecTestSettings.ALTERNATIVE_NAME), List.of());
        authenticator.accept(ctx, RadSecTestSettings.certificate(), mock(SSLSession.class));
        assertTrue(channel.isOpen());
        assertEquals(channel.attr(NasClientResolver.CHANNEL_CLIENT).get().getName(),
                "radsec-device");
    }

    @Test
    public void certificateListedByFingerprintIsRecognised() {
        ChannelHandlerContext ctx = listed(List.of(), List.of(RadSecTestSettings.FINGERPRINT));
        authenticator.accept(ctx, RadSecTestSettings.certificate(), mock(SSLSession.class));
        assertTrue(channel.isOpen());
        assertEquals(channel.attr(NasClientResolver.CHANNEL_CLIENT).get().getName(),
                "radsec-device");
    }

    /** K5: a certificate of the trusted CA is not enough; it must be a listed one. */
    @Test
    public void validCertificateThatIsNotListedIsRefused() {
        ChannelHandlerContext ctx = listed(List.of("another-device.example"), List.of());
        authenticator.accept(ctx, RadSecTestSettings.certificate(), mock(SSLSession.class));
        assertFalse(channel.isOpen());
        assertNull(channel.attr(NasClientResolver.CHANNEL_CLIENT).get());
    }

    @Test
    public void failedHandshakeClosesTheConnection() {
        listed(List.of(RadSecTestSettings.ALTERNATIVE_NAME), List.of());
        channel.pipeline().fireUserEventTriggered(new SslHandshakeCompletionEvent(
                new SSLHandshakeException("no certificate")));
        assertFalse(channel.isOpen());
    }

    /** Without TLS in front there is no verified certificate: nobody is recognised. */
    @Test
    public void handshakeWithoutACertificateClosesTheConnection() {
        listed(List.of(RadSecTestSettings.ALTERNATIVE_NAME), List.of());
        channel.pipeline().fireUserEventTriggered(SslHandshakeCompletionEvent.SUCCESS);
        assertFalse(channel.isOpen());
    }

    @Test
    public void silentConnectionIsClosed() {
        listed(List.of(RadSecTestSettings.ALTERNATIVE_NAME), List.of());
        channel.pipeline().fireUserEventTriggered(IdleStateEvent.FIRST_READER_IDLE_STATE_EVENT);
        assertFalse(channel.isOpen());
    }

    @Test
    public void errorClosesTheConnection() {
        listed(List.of(RadSecTestSettings.ALTERNATIVE_NAME), List.of());
        channel.pipeline().fireExceptionCaught(new IllegalStateException("broken"));
        assertFalse(channel.isOpen());
    }

    @Test
    public void otherEventsArePassedOn() {
        listed(List.of(RadSecTestSettings.ALTERNATIVE_NAME), List.of());
        channel.pipeline().fireUserEventTriggered("something else");
        assertTrue(channel.isOpen());
    }
}
