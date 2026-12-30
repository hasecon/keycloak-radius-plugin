package com.github.vzakharchenko.radsec.server;

import com.github.vzakharchenko.radius.models.RadSecClient;
import com.github.vzakharchenko.radius.models.RadSecSettings;
import com.github.vzakharchenko.radius.radius.handlers.NasClientResolver;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.handler.ssl.SslHandler;
import io.netty.handler.ssl.SslHandshakeCompletionEvent;
import io.netty.handler.timeout.IdleStateEvent;
import org.jboss.logging.Logger;

import javax.net.ssl.SSLPeerUnverifiedException;
import javax.net.ssl.SSLSession;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;

/**
 * Decides, once the TLS handshake is over, which configured device is on the other side. TLS
 * has verified that the certificate was issued by a trusted CA; here the certificate must
 * also be one that radius.config lists. Otherwise, and when the connection stays silent for
 * too long, the connection is closed. One instance per connection.
 */
public class RadSecPeerAuthenticator extends ChannelInboundHandlerAdapter {

    private static final Logger LOGGER = Logger.getLogger(RadSecPeerAuthenticator.class);
    private final RadSecSettings settings;

    public RadSecPeerAuthenticator(RadSecSettings settings) {
        super();
        this.settings = settings;
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        if (evt instanceof SslHandshakeCompletionEvent) {
            handshakeOver(ctx, (SslHandshakeCompletionEvent) evt);
        } else if (isIdle(evt)) {
            LOGGER.debugf("RadSec connection from %s closed: idle", ctx.channel()
                    .remoteAddress());
            ctx.close();
        } else {
            super.userEventTriggered(ctx, evt);
        }
    }

    private static boolean isIdle(Object evt) {
        return evt instanceof IdleStateEvent;
    }

    private void handshakeOver(ChannelHandlerContext ctx, SslHandshakeCompletionEvent event) {
        if (event.isSuccess()) {
            identify(ctx);
        } else {
            Throwable cause = event.cause();
            refuse(ctx, "the TLS handshake failed (" + (cause.getMessage() == null
                    ? cause.getClass().getSimpleName() : cause.getMessage()) + ')');
        }
    }

    private void identify(ChannelHandlerContext ctx) {
        SslHandler tls = ctx.pipeline().get(SslHandler.class);
        X509Certificate certificate = tls == null ? null
                : peerCertificate(tls.engine().getSession());
        if (certificate == null) {
            refuse(ctx, "the device did not present a certificate");
            return;
        }
        accept(ctx, certificate, tls.engine().getSession());
    }

    /* default */ void accept(ChannelHandlerContext ctx, X509Certificate certificate,
                              SSLSession tls) {
        String fingerprint = RadSecTls.fingerprint(certificate);
        RadSecClient client = settings.findClient(RadSecTls.names(certificate), fingerprint);
        if (client == null) {
            refuse(ctx, "its certificate (" + certificate.getSubjectX500Principal().getName()
                    + ", SHA-256 " + fingerprint + ") is not listed under \"radsec.clients\"");
            return;
        }
        ctx.channel().attr(NasClientResolver.CHANNEL_CLIENT).set(client.getNasClient());
        LOGGER.infof("RadSec client \"%s\" connected from %s (%s, %s)",
                client.getNasClient().getName(), ctx.channel().remoteAddress(),
                tls.getProtocol(), tls.getCipherSuite());
    }

    private static X509Certificate peerCertificate(SSLSession session) {
        try {
            Certificate[] chain = session.getPeerCertificates();
            return chain.length > 0 && chain[0] instanceof X509Certificate x509 ? x509 : null;
        } catch (SSLPeerUnverifiedException e) {
            LOGGER.debug("no verified certificate", e);
            return null;
        }
    }

    private static void refuse(ChannelHandlerContext ctx, String reason) {
        LOGGER.warnf("RadSec connection from %s refused: %s", ctx.channel().remoteAddress(),
                reason);
        ctx.close();
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        // the handshake event has said why; a later TLS error only ends the connection
        LOGGER.debugf(cause, "RadSec connection from %s closed", ctx.channel().remoteAddress());
        ctx.close();
    }
}
