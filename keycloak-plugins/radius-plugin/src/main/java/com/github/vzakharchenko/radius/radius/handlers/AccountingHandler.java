package com.github.vzakharchenko.radius.radius.handlers;

import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.providers.IRadiusAccountHandlerProvider;
import com.github.vzakharchenko.radius.providers.IRadiusAccountHandlerProviderFactory;
import com.github.vzakharchenko.radius.providers.IUpstreamCall;
import com.github.vzakharchenko.radius.radius.RadiusLibraryUtils;
import com.github.vzakharchenko.radius.radius.handlers.session.AccountingSessionManager;
import com.github.vzakharchenko.radius.radius.handlers.session.IAccountingSessionManager;
import com.github.vzakharchenko.radius.radius.server.UnansweredRequest;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import org.jboss.logging.Logger;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.utils.KeycloakModelUtils;
import org.tinyradius.packet.AccountingRequest;
import org.tinyradius.packet.RadiusPacket;
import org.tinyradius.packet.RadiusPackets;
import org.tinyradius.server.RequestCtx;

import static org.tinyradius.packet.PacketType.ACCOUNTING_RESPONSE;

public class AccountingHandler
        extends AbstractHandler<IRadiusAccountHandlerProvider>
        implements IRadiusAccountHandlerProviderFactory,
        IRadiusAccountHandlerProvider {

    private static final Logger LOGGER = Logger.getLogger(AccountingHandler.class);

    public static final String DEFAULT_ACCOUNT_RADIUS_PROVIDER = "default-account-radius-provider";
    public static final String ACCT_AUTHENTIC = "Acct-Authentic";

    @Override
    protected Class<AccountingRequest> acceptedPacketType() {
        return AccountingRequest.class;
    }

    private boolean isRequestFromRadius(RadiusPacket request) {
        String acctType = RadiusLibraryUtils
                .getAttributeValue(request,
                        ACCT_AUTHENTIC);
        return (acctType.isEmpty() || !"Local"
                .equalsIgnoreCase(acctType));
    }

    private static RadiusPacket accountingResponse(RadiusPacket request) {
        return RadiusPackets.create(request.getDictionary(),
                ACCOUNTING_RESPONSE, request.getIdentifier());
    }

    /**
     * What the transaction of an accounting record leaves behind: the acknowledgement, the
     * call to the upstream server it still depends on, and work for afterwards.
     */
    private record Accounted(RadiusPacket answer, IUpstreamCall upstream, Runnable afterwards) {
    }

    private Accounted account(KeycloakSession session, AccountingRequest request,
                              RequestCtx msg) {
        IAccountingSessionManager manageSession = new AccountingSessionManager(
                request,
                session,
                msg.getEndpoint()
        ).init().updateContext().manageSession();
        Runnable afterwards = manageSession.isValidSession() ? null : manageSession.logout();
        RadiusPacket answer = accountingResponse(request);
        return new Accounted(answer, prepareProxy(session, msg, answer), afterwards);
    }

    protected void channelRead(ChannelHandlerContext ctx, RequestCtx msg) {
        final RadiusPacket request = msg.getRequest();
        if (!isRequestFromRadius(request)) {
            send(ctx, msg, accountingResponse(request));
            return;
        }
        NasClient nasClient = NasClientResolver.resolve(ctx, msg.getEndpoint().getAddress());
        if (nasClient == null || !nasClient.isAccounting()) {
            LOGGER.warn("Accounting-Request dropped: the sender is not a configured "
                    + "client, or accounting is switched off for it");
            UnansweredRequest.signal(ctx, msg);
            return;
        }
        Accounted accounted = KeycloakModelUtils.runJobInTransactionWithResult(sessionFactory,
                session -> {
                    nasClient.attachTo(session);
                    return account(session, (AccountingRequest) request, msg);
                });
        // sent after the commit, and after the upstream server confirmed: the device stops
        // retransmitting only once the data is stored
        send(ctx, msg, callUpstream(accounted.upstream(), msg, accounted.answer()));
        if (accounted.afterwards() != null) {
            accounted.afterwards().run();
        }
    }

    @Override
    protected void channelReadRadius(ChannelHandlerContext ctx, RequestCtx msg) {
        try {
            channelRead(ctx, msg);
        } catch (RuntimeException e) {
            // no Accounting-Response: the device keeps the record and sends it again
            LOGGER.error("Accounting-Request not processed, it is not acknowledged", e);
            UnansweredRequest.signal(ctx, msg);
        }
    }


    @Override
    public IRadiusAccountHandlerProvider create(KeycloakSession session) {
        return this;
    }

    @Override
    public String getId() {
        return DEFAULT_ACCOUNT_RADIUS_PROVIDER;
    }

    @Override
    public ChannelHandler getChannelHandler(KeycloakSession session) {
        return (ChannelHandler) create(session);
    }

    @Override
    public void directRead(ChannelHandlerContext ctx, RequestCtx msg) {
        channelReadRadius(ctx, msg);
    }
}
