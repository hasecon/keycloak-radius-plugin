package com.github.vzakharchenko.radsec.handlers;

import com.github.vzakharchenko.radius.providers.IRadiusAccountHandlerProvider;
import com.github.vzakharchenko.radius.providers.IRadiusAuthHandlerProvider;
import com.github.vzakharchenko.radius.radius.handlers.AbstractThreadRequestHandler;
import com.github.vzakharchenko.radius.radius.server.UnansweredRequest;
import com.github.vzakharchenko.radsec.providers.IRadiusRadSecHandlerProvider;
import com.github.vzakharchenko.radsec.providers.IRadiusRadSecHandlerProviderFactory;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import org.jboss.logging.Logger;
import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.utils.KeycloakModelUtils;
import org.tinyradius.packet.PacketType;
import org.tinyradius.packet.RadiusPacket;
import org.tinyradius.server.RequestCtx;

/**
 * Passes a request that arrived over TLS to the same handlers that serve RADIUS over UDP.
 * Those open their own transactions and answer after the commit; none is held open here.
 */
@ChannelHandler.Sharable
public class RadSecHandler
        extends AbstractThreadRequestHandler
        implements IRadiusRadSecHandlerProviderFactory,
        IRadiusRadSecHandlerProvider {

    public static final String DEFAULT_RADSEC_RADIUS_PROVIDER = "default-radsec-radius-provider";
    private static final Logger LOGGER = Logger.getLogger(RadSecHandler.class);

    private KeycloakSessionFactory sessionFactory;

    @Override
    protected Class<RadiusPacket> acceptedPacketType() {
        return RadiusPacket.class;
    }

    private IRadiusAuthHandlerProvider authHandler() {
        return KeycloakModelUtils.runJobInTransactionWithResult(sessionFactory, session -> {
            IRadiusAuthHandlerProvider provider = session
                    .getProvider(IRadiusAuthHandlerProvider.class);
            provider.getChannelHandler(session);
            return provider;
        });
    }

    private IRadiusAccountHandlerProvider accountingHandler() {
        return KeycloakModelUtils.runJobInTransactionWithResult(sessionFactory, session -> {
            IRadiusAccountHandlerProvider provider = session
                    .getProvider(IRadiusAccountHandlerProvider.class);
            provider.getChannelHandler(session);
            return provider;
        });
    }

    @Override
    protected void channelReadRadius(ChannelHandlerContext ctx, RequestCtx msg) {
        int type = msg.getRequest().getType();
        if (type == PacketType.ACCESS_REQUEST) {
            authHandler().directRead(ctx, msg);
        } else if (type == PacketType.ACCOUNTING_REQUEST) {
            accountingHandler().directRead(ctx, msg);
        } else {
            LOGGER.warnf("RADIUS packet of type %d from %s has no handler", type,
                    ctx.channel().remoteAddress());
            UnansweredRequest.signal(ctx, msg);
        }
    }

    @Override
    public IRadiusRadSecHandlerProvider create(KeycloakSession session) {
        this.sessionFactory = session.getKeycloakSessionFactory();
        return this;
    }

    @Override
    public void init(Config.Scope config) {
        // nothing to configure
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
        this.sessionFactory = factory;
    }

    /** Also called at the end of every Keycloak session; there is nothing to release. */
    @Override
    public void close() {
        // shared by all connections
    }

    @Override
    public String getId() {
        return DEFAULT_RADSEC_RADIUS_PROVIDER;
    }

    @Override
    public ChannelHandler getChannelHandler(KeycloakSession session) {
        return (ChannelHandler) create(session);
    }
}
