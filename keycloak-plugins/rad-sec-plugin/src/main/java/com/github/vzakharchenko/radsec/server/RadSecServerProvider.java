package com.github.vzakharchenko.radsec.server;

import com.github.vzakharchenko.radius.configuration.RadiusConfigHelper;
import com.github.vzakharchenko.radius.models.RadSecSettings;
import com.github.vzakharchenko.radius.providers.AbstractRadiusServerProvider;
import com.github.vzakharchenko.radsec.codec.RadSecCodec;
import com.github.vzakharchenko.radsec.providers.IRadiusRadSecHandlerProvider;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.ChannelFuture;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.ssl.SslContext;
import org.jboss.logging.Logger;
import org.keycloak.models.KeycloakSession;

import java.net.InetSocketAddress;

/**
 * The RADIUS over TLS listener (RFC 6614). The TLS settings are read once, when Keycloak
 * starts; unusable settings stop the start instead of leaving a listener that trusts
 * everybody or nobody.
 */
public final class RadSecServerProvider extends AbstractRadiusServerProvider {

    private static final Logger LOGGER = Logger.getLogger(RadSecServerProvider.class);
    private EventLoopGroup eventLoopGroup;
    private ChannelFuture channelFuture;

    public RadSecServerProvider(KeycloakSession session) {
        super();
        RadSecSettings settings = RadiusConfigHelper.getConfig().getRadiusSettings()
                .getRadSecSettings();
        if (settings.isUseRadSec()) {
            start(session, settings);
        }
    }

    private void start(KeycloakSession session, RadSecSettings settings) {
        SslContext tls = RadSecTls.serverContext(settings);
        eventLoopGroup = new NioEventLoopGroup(settings.getnThreads());
        channelFuture = new ServerBootstrap()
                .channel(NioServerSocketChannel.class).group(eventLoopGroup)
                .childHandler(new RadSecChannelInitializer(tls, settings,
                        new RadSecCodec(createPacketEncoder(session)),
                        session.getProvider(IRadiusRadSecHandlerProvider.class)
                                .getChannelHandler(session)))
                .bind(settings.getPort());
        channelFuture.addListener(f -> {
            if (f.isSuccess()) {
                LOGGER.infof("RADIUS over TLS listens on port %d for %d configured clients",
                        settings.getPort(), settings.getClients().size());
            } else {
                LOGGER.error("RADIUS over TLS could not be started on port "
                        + settings.getPort(), f.cause());
                stop();
            }
        });
    }

    @Override
    public void stop() {
        if (channelFuture != null) {
            channelFuture.channel().close();
            eventLoopGroup.shutdownGracefully();
        }
    }

    /** @return the port the listener is bound to; blocks until the port is open */
    public int port() {
        return ((InetSocketAddress) channelFuture.syncUninterruptibly().channel()
                .localAddress()).getPort();
    }

    /** @return true if the listener was started */
    public boolean isStarted() {
        return channelFuture != null;
    }
}
