package com.github.vzakharchenko.radius.radius.handlers;

import com.github.vzakharchenko.radius.providers.IRadiusAuthHandlerProvider;
import com.github.vzakharchenko.radius.providers.IRadiusAuthHandlerProviderFactory;
import com.github.vzakharchenko.radius.providers.IUpstreamCall;
import com.github.vzakharchenko.radius.radius.handlers.protocols.AuthProtocol;
import com.github.vzakharchenko.radius.radius.handlers.protocols.RadiusAuthProtocolFactory;
import com.github.vzakharchenko.radius.radius.handlers.session.AcceptProof;
import com.github.vzakharchenko.radius.radius.handlers.session.AuthOutcome;
import com.github.vzakharchenko.radius.radius.handlers.session.AuthRequestInitialization;
import com.github.vzakharchenko.radius.radius.handlers.session.AuthSubject;
import com.github.vzakharchenko.radius.radius.handlers.session.IAuthRequestInitialization;
import com.github.vzakharchenko.radius.radius.handlers.session.KeycloakSessionUtils;
import com.github.vzakharchenko.radius.radius.handlers.session.PasswordData;
import com.github.vzakharchenko.radius.radius.holder.IRadiusUserInfoGetter;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import org.apache.commons.lang3.StringUtils;
import org.jboss.logging.Logger;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.utils.KeycloakModelUtils;
import org.tinyradius.packet.AccessRequest;
import org.tinyradius.packet.RadiusPacket;
import org.tinyradius.packet.RadiusPackets;
import org.tinyradius.server.RequestCtx;

import java.net.InetSocketAddress;
import java.util.List;

import static org.tinyradius.packet.PacketType.ACCESS_ACCEPT;
import static org.tinyradius.packet.PacketType.ACCESS_REJECT;

public class AuthHandler extends AbstractHandler<IRadiusAuthHandlerProvider>
        implements IRadiusAuthHandlerProvider, IRadiusAuthHandlerProviderFactory {

    public static final String DEFAULT_AUTH_RADIUS_PROVIDER = "default-auth-radius-provider";

    private static final Logger LOGGER = Logger.getLogger(AuthHandler.class);

    private KeycloakSessionFactory sessionFactory;

    private IAuthRequestInitialization authRequestInitialization;

    protected boolean verifyPassword0(IRadiusUserInfoGetter radiusUserInfoGetter,
                                      AuthProtocol authProtocol) {
        if (radiusUserInfoGetter != null) {
            List<PasswordData> passwords = radiusUserInfoGetter.getRadiusUserInfo().getPasswords();
            for (PasswordData password : passwords) {
                if (authProtocol.verifyPassword(password)) {
                    if (StringUtils.isEmpty(radiusUserInfoGetter
                            .getRadiusUserInfo()
                            .getActivePassword())) { //otp password
                        radiusUserInfoGetter.getBuilder().activePassword(password.getPassword());
                    }
                    return true;
                }
            }
        }
        return authProtocol.verifyPassword();
    }

    /** The local answer, and whether the password and OTP code were right. */
    private record Decision(RadiusPacket answer, boolean credentialsValid) {
    }

    /** What the first transaction leaves behind for the steps after it. */
    protected record Pending(RadiusPacket answer, IUpstreamCall upstream, AuthSubject subject) {
    }

    private static RadiusPacket reject(RadiusPacket request) {
        return RadiusPackets.create(request.getDictionary(), ACCESS_REJECT,
                request.getIdentifier());
    }

    private Decision handleAnswer(AccessRequest request,
                                  AuthProtocol authProtocol,
                                  KeycloakSession threadSession,
                                  InetSocketAddress remoteAddress) {
        if (!authRequestInitialization.init(remoteAddress, request.getUserName(),
                authProtocol, threadSession)) {
            return new Decision(reject(request), false);
        }
        IRadiusUserInfoGetter userInfo = KeycloakSessionUtils.getRadiusUserInfo(threadSession);
        boolean credentialsValid = verifyPassword0(userInfo, authProtocol)
                && authProtocol.consumeOtp();
        RadiusPacket answer = reject(request);
        if (credentialsValid && !userInfo.getRadiusUserInfo().isForceReject()) {
            // the attribute rules are read here and may still turn the answer into a reject
            answer = authProtocol.prepareAnswer(RadiusPackets.create(request.getDictionary(),
                    ACCESS_ACCEPT, request.getIdentifier()));
            if (answer.getType() == ACCESS_ACCEPT) {
                AcceptProof.addTo(answer, threadSession, userInfo.getRadiusUserInfo()
                        .getRealmModel(), userInfo.getRadiusUserInfo().getUserModel());
            }
        }
        return new Decision(answer, credentialsValid);
    }

    @Override
    protected Class<? extends RadiusPacket> acceptedPacketType() {
        return AccessRequest.class;
    }


    private Decision localDecision(ChannelHandlerContext ctx, AccessRequest request,
                                   KeycloakSession threadSession, InetSocketAddress address) {
        NasClientResolver.attach(ctx, address, threadSession);
        if (NasClientResolver.usesEap(ctx, address, request)) {
            return new Decision(reject(request), false);
        }
        AuthProtocol authProtocol = RadiusAuthProtocolFactory
                .getInstance().create(request, threadSession);
        boolean valid = NasClientResolver.allows(ctx, address, authProtocol.getType())
                && authProtocol.isValid(address);
        return valid ? handleAnswer(request, authProtocol, threadSession, address)
                : new Decision(reject(request), false);
    }

    private static AuthOutcome outcome(boolean credentialsValid, RadiusPacket answer) {
        if (!credentialsValid) {
            return AuthOutcome.WRONG_CREDENTIALS;
        }
        return answer.getType() == ACCESS_REJECT ? AuthOutcome.REFUSED : AuthOutcome.ACCEPTED;
    }

    /**
     * The first transaction: the local checks. If no upstream server has to be asked, the
     * outcome is final and is recorded here as well.
     */
    protected Pending decide(ChannelHandlerContext ctx, RequestCtx msg,
                             KeycloakSession threadSession) {
        AccessRequest request = (AccessRequest) msg.getRequest();
        InetSocketAddress address = msg.getEndpoint().getAddress();
        Decision decision = localDecision(ctx, request, threadSession, address);
        IUpstreamCall upstream = prepareProxy(threadSession, msg, decision.answer());
        AuthSubject subject = AuthSubject.from(threadSession);
        if (upstream == null) {
            authRequestInitialization.afterAuth(outcome(decision.credentialsValid(),
                    decision.answer()), threadSession, subject);
        }
        return new Pending(decision.answer(), upstream, subject);
    }

    /**
     * Asks the upstream server without holding a transaction, then records the final outcome
     * in a transaction of its own.
     */
    private RadiusPacket afterUpstream(RequestCtx msg, Pending pending) {
        RadiusPacket answer = callUpstream(pending.upstream(), msg, pending.answer());
        KeycloakModelUtils.runJobInTransaction(sessionFactory, session ->
                authRequestInitialization.afterAuth(outcome(true, answer), session,
                        pending.subject()));
        return answer;
    }

    @Override
    protected void channelReadRadius(ChannelHandlerContext ctx, RequestCtx msg) {
        RadiusPacket answer;
        try {
            Pending pending = KeycloakModelUtils.runJobInTransactionWithResult(sessionFactory,
                    threadSession -> decide(ctx, msg, threadSession));
            answer = pending.upstream() == null ? pending.answer()
                    : afterUpstream(msg, pending);
        } catch (RuntimeException e) {
            // nothing was committed: the only safe answer is a reject
            LOGGER.error("RADIUS login failed", e);
            answer = reject(msg.getRequest());
        }
        send(ctx, msg, answer);
    }

    @Override
    public IRadiusAuthHandlerProvider create(KeycloakSession session) {
        return this;
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
        this.sessionFactory = factory;
        this.authRequestInitialization = new AuthRequestInitialization(
                new KeycloakSecretProvider());
    }

    @Override
    public String getId() {
        return DEFAULT_AUTH_RADIUS_PROVIDER;
    }

    @Override
    public ChannelHandler getChannelHandler(KeycloakSession session) {
        return (ChannelHandler) create(session);
    }

    @Override
    public void directRead(ChannelHandlerContext ctx, RequestCtx msg) {
        channelReadRadius(ctx, msg);
    }

    // use for testing only
    public void setAuthRequestInitialization(
            IAuthRequestInitialization authRequestInitialization) {
        this.authRequestInitialization = authRequestInitialization;
    }
}
