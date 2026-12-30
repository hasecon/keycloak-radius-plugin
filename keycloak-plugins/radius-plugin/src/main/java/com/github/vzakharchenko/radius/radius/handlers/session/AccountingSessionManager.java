package com.github.vzakharchenko.radius.radius.handlers.session;

import com.github.vzakharchenko.radius.event.log.LogText;
import com.github.vzakharchenko.radius.RadiusHelper;
import com.github.vzakharchenko.radius.configuration.RadiusConfigHelper;
import com.github.vzakharchenko.radius.models.CoASettings;
import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.providers.IRadiusCOAProvider;
import com.github.vzakharchenko.radius.radius.RadiusLibraryUtils;
import com.github.vzakharchenko.radius.radius.handlers.clientconnection.RadiusClientConnection;
import com.github.vzakharchenko.radius.radius.holder.IRadiusUserInfo;
import com.github.vzakharchenko.radius.radius.holder.IRadiusUserInfoGetter;
import com.github.vzakharchenko.radius.radius.holder.RadiusUserInfoBuilder;
import org.jboss.logging.Logger;
import org.keycloak.common.ClientConnection;
import org.keycloak.common.util.Time;
import org.keycloak.models.*;
import org.tinyradius.packet.AccountingRequest;
import org.tinyradius.util.RadiusEndpoint;

import java.util.Objects;
import java.util.Optional;

import static com.github.vzakharchenko.radius.radius.handlers.session.RadiusAccountState.UNSUPPORTED;

public class AccountingSessionManager implements IAccountingSessionManager {

    public static final String RADIUS_SESSION_ID = "RADIUS_SESSION_ID";
    public static final String ACCT_SESSION_ID = "Acct-Session-Id";
    public static final String ACCT_STATUS_TYPE = "Acct-Status-Type";
    private static final Logger LOGGER = Logger.getLogger(AccountingSessionManager.class);
    private final KeycloakSession session;
    private final AccountingRequest accountingRequest;
    private final RadiusEndpoint endpoint;
    private IRadiusUserInfoGetter radiusUserInfoGetter;
    private String userName;
    private UserSessionModel sessionModel;
    private boolean isLogout;
    private AuthenticatedClientSessionModel authClientSession;

    public AccountingSessionManager(AccountingRequest accountingRequest,
                                    KeycloakSession session,
                                    RadiusEndpoint endpoint) {
        this.session = session;
        this.accountingRequest = accountingRequest;
        this.endpoint = endpoint;
    }


    @Override
    public IAccountingSessionManager init() {
        RealmModel realm = RadiusHelper.getRealm(session, accountingRequest);
        userName = RadiusLibraryUtils.getUserName(accountingRequest);
        if (realm == null || !realm.isEnabled()) {
            LOGGER.warnf("Accounting for %s ignored: unknown or disabled realm",
                    LogText.safe(userName));
            return this;
        }
        // user lookups need the realm on the session context (Keycloak 26 refuses them otherwise)
        session.getContext().setRealm(realm);
        initUserInfo(realm);
        return this;
    }

    private void initUserInfo(RealmModel realm) {
        ClientConnection clientConnection = new RadiusClientConnection(endpoint.getAddress(),
                accountingRequest);
        ClientModel client = RadiusLibraryUtils.getClient(clientConnection, session, realm);
        UserModel user = RadiusLibraryUtils.getUserModel(session, userName, realm);
        if (client == null || user == null) {
            LOGGER.warnf("Accounting for %s ignored: no enabled RADIUS client or unknown user",
                    LogText.safe(userName));
            return;
        }
        this.radiusUserInfoGetter = RadiusUserInfoBuilder.create().realmModel(realm)
                .userModel(user).clientModel(client)
                .addPassword(RadiusLibraryUtils.getServiceAccountPassword(user, realm))
                .clientConnection(clientConnection).address(endpoint.getAddress())
                .radiusSecret(endpoint.getSecret()).getRadiusUserInfoGetter();
        KeycloakSessionUtils.addRadiusUserInfo(session, radiusUserInfoGetter);
    }

    @Override
    public IAccountingSessionManager updateContext() {
        if (radiusUserInfoGetter != null) {
            KeycloakSessionUtils.context(session, radiusUserInfoGetter);
        }
        return this;
    }


    private AuthenticatedClientSessionModel findAuthClientSession(
            UserSessionModel sm,
            String sessionId) {
        return sm.getAuthenticatedClientSessions().values().stream().filter(
                acsm ->
                        Objects.equals(acsm.getNote(RADIUS_SESSION_ID), sessionId))
                .findFirst().orElse(null);
    }

    private UserSessionModel getSession(String sessionId) {
        IRadiusUserInfo radiusUserInfo = radiusUserInfoGetter.getRadiusUserInfo();
        // only the sessions of this user are read, never all sessions of the RADIUS client
        Optional<UserSessionModel> found = session.sessions()
                .getUserSessionsStream(radiusUserInfo.getRealmModel(),
                        radiusUserInfo.getUserModel())
                .filter(sm -> findAuthClientSession(sm, sessionId) != null)
                .findFirst();
        authClientSession = found.map(sm -> findAuthClientSession(sm, sessionId)).orElse(null);
        return found.orElse(null);
    }

    private void initSession(String sessionId) {
        CoASettings coA = RadiusConfigHelper.getConfig().getRadiusSettings().getCoASettings();
        IRadiusCOAProvider provider = session.getProvider(IRadiusCOAProvider.class);
        if (provider != null && coA.isUseCoAPackage()) {
            provider.initSession(accountingRequest, session, authClientSession
                    .getUserSession().getId());
        }
        authClientSession.setNote(RADIUS_SESSION_ID, sessionId);
    }

    private boolean loginIsProven(IRadiusUserInfo radiusUserInfo) {
        NasClient device = NasClient.of(session);
        return device != null && !device.isAccountingRequiresLogin()
                || AcceptProof.isIn(accountingRequest, session,
                radiusUserInfo.getRealmModel(), radiusUserInfo.getUserModel());
    }

    private UserSessionModel startSession(String sessionId) {
        IRadiusUserInfo radiusUserInfo = radiusUserInfoGetter.getRadiusUserInfo();
        String refusal = RadiusLibraryUtils.loginRefusalReason(radiusUserInfo.getUserModel());
        if (refusal != null) {
            LOGGER.warnf("Accounting Start for %s creates no session: %s",
                    LogText.safe(userName), refusal);
        } else if (!loginIsProven(radiusUserInfo)) {
            LOGGER.warnf("Accounting Start for %s creates no session: it does not carry the "
                    + "Class attribute of an Access-Accept of the last %d minutes for this "
                    + "user and device", LogText.safe(userName),
                    AcceptProof.VALIDITY.toMinutes());
        } else if (sessionModel == null) {
            UserSessionProvider sessions = session.sessions();
            sessionModel = sessions
                    .createUserSession(null, radiusUserInfo.getRealmModel(),
                            radiusUserInfo.getUserModel(), userName,
                            radiusUserInfo.getClientConnection().getLocalAddr(), "radius", false,
                            null, null, UserSessionModel.SessionPersistenceState.PERSISTENT);
            authClientSession = sessions
                    .createClientSession(radiusUserInfo.getRealmModel(),
                            radiusUserInfo.getClientModel(), sessionModel);
            initSession(sessionId);
        }
        return sessionModel;
    }

    private RadiusAccountState getRadiusAccountState() {
        String accountStatusType = RadiusLibraryUtils.getAttributeValue(accountingRequest,
                ACCT_STATUS_TYPE);
        return RadiusAccountState
                .getByRadiusState(accountStatusType);
    }

    @Override
    @SuppressWarnings("PMD.UnusedAssignment") // a PMD false positive
    public IAccountingSessionManager manageSession() {
        if (radiusUserInfoGetter == null) {
            return this;
        }
        String sessionId = RadiusLibraryUtils.getAttributeValue(accountingRequest,
                ACCT_SESSION_ID);
        RadiusAccountState radiusAccountState = getRadiusAccountState();
        sessionModel = getSession(sessionId);
        switch (radiusAccountState) {
            case START:
                sessionModel = startSession(sessionId);
                break;
            case STOP:
                removeSession();
                break;
            case UNSUPPORTED:
                break;
            default:
                updateSession();
                break;
        }
        return this;
    }

    private void removeSession() {
        if (sessionModel != null) {
            session.sessions().removeUserSession(radiusUserInfoGetter
                    .getRadiusUserInfo().getRealmModel(), sessionModel);
        }
        isLogout = true;
    }

    @Override
    public boolean isValidSession() {
        return sessionModel != null && !isLogout;
    }


    @Override
    public Runnable logout() {
        if (radiusUserInfoGetter == null) {
            return null;
        }
        RadiusAccountState radiusAccountState = getRadiusAccountState();
        CoASettings coA = RadiusConfigHelper.getConfig().getRadiusSettings().getCoASettings();
        if (radiusAccountState != UNSUPPORTED && coA.isUseCoAPackage()) {
            IRadiusCOAProvider provider = session.getProvider(IRadiusCOAProvider.class);
            if (provider != null) {
                return provider.logout(accountingRequest, session);
            }
        }
        return null;
    }

    private void updateSession() {
        if (sessionModel != null) {
            sessionModel.setLastSessionRefresh(Math.toIntExact(Time.currentTimeSeconds()));
        }
    }


}
