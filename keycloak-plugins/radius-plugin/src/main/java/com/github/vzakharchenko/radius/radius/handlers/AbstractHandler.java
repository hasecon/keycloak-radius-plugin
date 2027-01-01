package com.github.vzakharchenko.radius.radius.handlers;

import com.github.vzakharchenko.radius.providers.IRadiusProxyProvider;
import com.github.vzakharchenko.radius.providers.IUpstreamCall;
import com.github.vzakharchenko.radius.radius.metrics.RadiusMetrics;
import com.github.vzakharchenko.radius.radius.server.UnansweredRequest;
import io.netty.channel.ChannelHandlerContext;
import org.jboss.logging.Logger;
import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.provider.Provider;
import org.keycloak.provider.ProviderFactory;
import org.tinyradius.packet.AccessRequest;
import org.tinyradius.packet.RadiusPacket;
import org.tinyradius.packet.RadiusPackets;
import org.tinyradius.server.RequestCtx;

import static com.github.vzakharchenko.radius.radius.handlers.session.KeycloakSessionUtils.getUser;
import static org.tinyradius.packet.PacketType.ACCESS_REJECT;

public abstract class AbstractHandler<T extends Provider>
        extends AbstractThreadRequestHandler
        implements ProviderFactory<T> {

    private static final Logger LOGGER = Logger.getLogger(AbstractHandler.class);
    private static final int PROXY_STATE = 33;

    protected KeycloakSessionFactory sessionFactory;

    /**
     * Asks the proxy provider, inside the transaction of the request, whether the request is
     * forwarded to an upstream RADIUS server.
     *
     * @return the call to make after the transaction, or null if there is none to make
     */
    protected IUpstreamCall prepareProxy(KeycloakSession session, RequestCtx msg,
                                         RadiusPacket answer) {
        // a request that Keycloak itself rejects is never sent on to the upstream server
        if (session == null || getUser(session) == null || answer.getType() == ACCESS_REJECT) {
            return null;
        }
        IRadiusProxyProvider proxyProvider = session.getProvider(IRadiusProxyProvider.class);
        if (proxyProvider == null) {
            return null;
        }
        try {
            return proxyProvider.prepare(session, msg);
        } catch (RuntimeException e) {
            LOGGER.error("RADIUS proxy is not usable for this request", e);
            return localAnswer -> null;
        }
    }

    /**
     * Forwards the request. Called without a transaction.
     *
     * @return the answer to send; null if nothing may be sent
     */
    protected RadiusPacket callUpstream(IUpstreamCall call, RequestCtx msg,
                                        RadiusPacket answer) {
        if (call == null) {
            return answer;
        }
        boolean accessRequest = msg.getRequest() instanceof AccessRequest;
        try {
            // bounded: a silent upstream server must not take all request threads
            RadiusPacket proxied = UpstreamLimit.shared().call(call, answer);
            return proxied == null && accessRequest ? reject(msg) : proxied;
        } catch (RuntimeException e) {
            LOGGER.error("RADIUS proxy failed", e);
            return accessRequest ? reject(msg) : null;
        }
    }

    private static RadiusPacket reject(RequestCtx msg) {
        return RadiusPackets.create(msg.getRequest().getDictionary(),
                ACCESS_REJECT, msg.getRequest().getIdentifier());
    }

    /**
     * Sends the answer. Called after the transaction of the request has been committed, so a
     * device never acts on a decision that Keycloak did not record.
     */
    protected void send(ChannelHandlerContext ctx, RequestCtx msg, RadiusPacket finalAnswer) {
        if (finalAnswer == null) {
            LOGGER.warn("No answer is sent: the upstream RADIUS server did not confirm");
            // the device sends the request again; that must not be taken for a repeat
            UnansweredRequest.signal(ctx, msg);
            return;
        }
        msg.getRequest().getAttributes(PROXY_STATE).forEach(finalAnswer::addAttribute);
        RadiusMetrics.response(finalAnswer.getType());
        ctx.writeAndFlush(msg.withResponse(finalAnswer));
    }

    @Override
    public void init(Config.Scope config) {

    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
        this.sessionFactory = factory;
    }

    @Override
    public void close() {

    }
}
