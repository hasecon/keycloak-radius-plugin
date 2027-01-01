package com.github.vzakharchenko.radius.radius.server;

import com.github.vzakharchenko.radius.configuration.RadiusConfigHelper;
import com.github.vzakharchenko.radius.models.RadiusServerSettings;
import com.github.vzakharchenko.radius.providers.AbstractRadiusServerProvider;
import com.github.vzakharchenko.radius.providers.IRadiusAccountHandlerProvider;
import com.github.vzakharchenko.radius.providers.IRadiusAuthHandlerProvider;
import com.github.vzakharchenko.radius.radius.handlers.KeycloakSecretProvider;
import com.github.vzakharchenko.radius.radius.wire.RadiusWire;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.FixedRecvByteBufAllocator;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.DatagramChannel;
import io.netty.channel.socket.nio.NioDatagramChannel;
import org.jboss.logging.Logger;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.RequiredActionProviderModel;
import org.tinyradius.server.RadiusServer;

import java.net.InetSocketAddress;

import static com.github.vzakharchenko.radius.password.UpdateRadiusPassword.RADIUS_UPDATE_PASSWORD;
import static com.github.vzakharchenko.radius.password.UpdateRadiusPassword.UPDATE_RADIUS_PASSWORD_ID;

public final class KeycloakRadiusServer
        extends AbstractRadiusServerProvider {

    public static final String MS = "MS";
    private static final Logger LOGGER = Logger.getLogger(KeycloakRadiusServer.class);
    private RadiusServer server;
    private EventLoopGroup eventLoopGroup;


    public KeycloakRadiusServer(KeycloakSession session) {
        super();
        RadiusServerSettings radiusSettings = RadiusConfigHelper
                .getConfig().getRadiusSettings();
        if (radiusSettings.isUseUdpRadius()) {
            eventLoopGroup = createEventLoopGroup(radiusSettings);
            final Bootstrap bootstrap = bootstrap(eventLoopGroup);
            server = createRadiusServer(session, bootstrap, radiusSettings);
            server.isReady().addListener(future1 -> {
                if (future1.isSuccess()) {
                    LOGGER.info("Server started");
                } else {
                    LOGGER.info("Failed to start server: " + future1.cause());
                    server.close();
                    eventLoopGroup.shutdownGracefully();
                }
            });
        }
    }

    /**
     * Netty reads a datagram into a buffer of 2048 bytes unless it is told otherwise, and
     * drops the rest. A RADIUS packet may be 4096 bytes long (RFC 2865 section 3).
     */
    static Bootstrap bootstrap(EventLoopGroup group) {
        return new Bootstrap().channel(NioDatagramChannel.class).group(group)
                .option(ChannelOption.RCVBUF_ALLOCATOR,
                        new FixedRecvByteBufAllocator(RadiusWire.MAX_LENGTH));
    }

    private EventLoopGroup createEventLoopGroup(RadiusServerSettings radiusSettings) {
        return new NioEventLoopGroup(radiusSettings.getNumberThreads());
    }

    private ChannelHandler accountChannel(KeycloakSession session) {
        IRadiusAccountHandlerProvider provider = session
                .getProvider(IRadiusAccountHandlerProvider.class);
        return provider.getChannelHandler(session);
    }

    private ChannelHandler authChannel(KeycloakSession session) {
        IRadiusAuthHandlerProvider provider = session
                .getProvider(IRadiusAuthHandlerProvider.class);
        return provider.getChannelHandler(session);
    }

    private RadiusServer createRadiusServer(KeycloakSession session,
                                            Bootstrap bootstrap,
                                            RadiusServerSettings radiusSettings) {
        ChannelHandler codec = new RadiusDatagramCodec(createPacketEncoder(session),
                new KeycloakSecretProvider());
        // The handlers are looked up here, by the thread that starts the server. The channels
        // are set up by network threads, after Keycloak has gone on: it closes this session
        // meanwhile, and a session that is used while it is closed makes the start fail.
        return new RadiusServer(bootstrap,
                pipeline(RadiusDatagramGuard.Port.AUTHENTICATION, codec, authChannel(session)),
                pipeline(RadiusDatagramGuard.Port.ACCOUNTING, codec, accountChannel(session)),
                new InetSocketAddress(radiusSettings.getAuthPort()),
                new InetSocketAddress(radiusSettings.getAccountPort()));
    }

    private static ChannelInitializer<DatagramChannel> pipeline(
            RadiusDatagramGuard.Port port, ChannelHandler codec, ChannelHandler handler) {
        return new ChannelInitializer<>() {
            @Override
            protected void initChannel(DatagramChannel ch) {
                ch.pipeline().addLast(new RadiusDatagramGuard(port), codec, handler);
            }
        };
    }

    @Override
    public void stop() {
        if (server != null) {
            server.close();
            eventLoopGroup.shutdownGracefully();
            LOGGER.info("RADIUS server stopped");
        }
    }

    /**
     * A separate RADIUS password is only needed for CHAP and MSCHAPv2; PAP checks the
     * Keycloak credentials.
     */
    private static boolean legacyProtocolAllowed() {
        return RadiusConfigHelper.getConfig().getRadiusSettings()
                .legacyProtocolClient().isPresent();
    }

    /**
     * Offers the action "Update Radius Password" in a new realm, if a client may use a
     * protocol that needs a RADIUS password.
     */
    @Override
    public boolean init(RealmModel realmModel) {
        boolean changed = false;
        if (legacyProtocolAllowed() && realmModel
                .getRequiredActionProviderByAlias(
                        RADIUS_UPDATE_PASSWORD) == null) {
            RequiredActionProviderModel updatePassword = new RequiredActionProviderModel();
            updatePassword.setEnabled(true);
            updatePassword.setAlias(RADIUS_UPDATE_PASSWORD);
            updatePassword.setName("Update Radius Password");
            updatePassword.setProviderId(UPDATE_RADIUS_PASSWORD_ID);
            updatePassword.setDefaultAction(false);
            updatePassword.setPriority(30);
            realmModel.addRequiredActionProvider(updatePassword);
            changed = true;
        }
        return changed;
    }

    // use for testing only
    RadiusServer getServer() {
        return server;
    }
}
