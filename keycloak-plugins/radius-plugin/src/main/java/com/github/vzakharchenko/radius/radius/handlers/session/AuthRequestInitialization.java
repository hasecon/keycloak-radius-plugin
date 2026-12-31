package com.github.vzakharchenko.radius.radius.handlers.session;

import com.github.vzakharchenko.radius.event.log.LogText;
import com.github.vzakharchenko.radius.password.PasswordExpiry;
import com.github.vzakharchenko.radius.RadiusHelper;
import com.github.vzakharchenko.radius.event.log.EventLoggerUtils;
import com.github.vzakharchenko.radius.mappers.RadiusSessionPasswordManager;
import com.github.vzakharchenko.radius.radius.RadiusLibraryUtils;
import com.github.vzakharchenko.radius.radius.handlers.clientconnection.RadiusClientConnection;
import com.github.vzakharchenko.radius.radius.handlers.protocols.AuthProtocol;
import com.github.vzakharchenko.radius.radius.holder.IRadiusUserInfoBuilder;
import com.github.vzakharchenko.radius.radius.holder.IRadiusUserInfoGetter;
import com.github.vzakharchenko.radius.radius.holder.RadiusUserInfoBuilder;
import org.jboss.logging.Logger;
import org.keycloak.events.Errors;
import org.keycloak.events.EventBuilder;
import org.keycloak.events.EventType;
import com.github.vzakharchenko.radius.models.NasClient;
import org.keycloak.models.ClientModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.tinyradius.server.SecretProvider;

import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;


public class AuthRequestInitialization implements IAuthRequestInitialization {
    private static final Logger LOGGER = Logger.getLogger(AuthRequestInitialization.class);

    private final SecretProvider secretProvider;

    public AuthRequestInitialization(SecretProvider secretProvider) {
        this.secretProvider = secretProvider;
    }

    private List<PasswordData> getSessionPasswords(
            KeycloakSession keycloakSession,
            RealmModel realmModel,
            UserModel userModel
    ) {
        List<PasswordData> passwords = new ArrayList<>();
        if (userModel.isEnabled()) {
            keycloakSession.sessions().getUserSessionsStream(realmModel, userModel)
                    .forEach(userSession -> {
                        String sessionPassword = RadiusSessionPasswordManager.getInstance()
                                .getCurrentPassword(userSession);
                        if (sessionPassword != null) {
                            passwords.add(PasswordData.create(sessionPassword, true));
                        }
                    });
        }
        return passwords;
    }

    private IRadiusUserInfoBuilder create(
            KeycloakSession keycloakSession,
            UserModel userModel,
            RealmModel realmModel,
            ClientModel client) {
        IRadiusUserInfoBuilder radiusUserInfoBuilder = RadiusUserInfoBuilder.create();
        radiusUserInfoBuilder.realmModel(realmModel);
        List<PasswordData> passwords = new ArrayList<>(
                getSessionPasswords(keycloakSession, realmModel, userModel));
        String currentPassword = RadiusHelper.getCurrentPassword(realmModel, userModel);
        if (currentPassword != null && !currentPassword.isEmpty()) {
            passwords.add(PasswordData.create(currentPassword));
        }
        return radiusUserInfoBuilder.addPasswords(passwords).userModel(userModel)
                .clientModel(client);
    }

    private static String refusalReason(KeycloakSession session, RealmModel realm,
                                        UserModel user) {
        String refusal = LoginAttempts.detectionGap(realm);
        if (refusal == null) {
            refusal = RadiusLibraryUtils.loginRefusalReason(user);
        }
        if (refusal == null && PasswordExpiry.keycloakPasswordExpired(realm, user)) {
            refusal = "password has expired";
        }
        if (refusal == null) {
            refusal = LoginAttempts.lockoutReason(session, realm, user);
        }
        return refusal == null ? LoginAttempts.secondFactorGap(user) : refusal;
    }

    /**
     * The secret the device shares with this server on the transport the request came over:
     * that of the client the request was accepted for. Over TLS that is not the secret of a
     * UDP client that happens to have the same address.
     */
    private String sharedSecret(KeycloakSession session,
                                RadiusClientConnection clientConnection) {
        NasClient nasClient = NasClient.of(session);
        return nasClient == null
                ? secretProvider.getSharedSecret(clientConnection.getInetSocketAddress())
                : nasClient.getSecret();
    }

    //CHECKSTYLE:OFF
    private boolean init(RadiusClientConnection clientConnection,
                         String username,
                         AuthProtocol protocol,
                         KeycloakSession threadSession,
                         RealmModel realm,
                         ClientModel client) {
        //CHECKSTYLE:ON
        EventBuilder event = EventLoggerUtils
                .createEvent(threadSession, realm, client, clientConnection);
        UserModel user = RadiusLibraryUtils.getUserModel(threadSession, username, realm);
        String refusal = refusalReason(threadSession, realm, user);
        if (refusal == null) {
            IRadiusUserInfoGetter radiusUserInfoGetter = create(
                    threadSession, user, realm, client
            ).radiusSecret(sharedSecret(threadSession, clientConnection))
                    .clientConnection(clientConnection)
                    .address(clientConnection.getInetSocketAddress())
                    .protocol(protocol)
                    .addPassword(RadiusLibraryUtils.getServiceAccountPassword(user, realm))
                    .getRadiusUserInfoGetter();
            KeycloakSessionUtils.addRadiusUserInfo(threadSession, radiusUserInfoGetter);
            KeycloakSessionUtils.context(threadSession, radiusUserInfoGetter);
            return true;
        } else {
            event.event(EventType.LOGIN_ERROR).detail(
                            EventLoggerUtils.RADIUS_MESSAGE, refusal)
                    .error("Login to RADIUS " + LogText.safe(username) + " refused: "
                            + refusal);
        }
        return false;
    }


    @Override
    public boolean init(InetSocketAddress address,
                        String username,
                        AuthProtocol protocol,
                        KeycloakSession threadSession) {
        boolean successInit = false;
        RealmModel realm = protocol.getRealm();
        if (realm != null && !realm.isEnabled()) {
            LOGGER.warnf("RADIUS login refused: realm %s is disabled", realm.getName());
        } else if (realm != null) {
            // set realm as early as possible to provide realm information for further processing
            threadSession.getContext().setRealm(realm);
            RadiusClientConnection clientConnection = new RadiusClientConnection(
                    address, protocol.getAccessRequest());
            ClientModel client = RadiusLibraryUtils.getClient(clientConnection,
                    threadSession, realm);
            if (client != null) {
                successInit = init(clientConnection, username, protocol,
                        threadSession, realm, client);
            }
        }
        return successInit;
    }


    @Override
    public void afterAuth(AuthOutcome outcome,
                          KeycloakSession threadSession,
                          AuthSubject subject) {
        RealmModel realm = subject == null ? null
                : threadSession.realms().getRealm(subject.realmId());
        if (realm == null) {
            return;
        }
        // Keycloak needs the realm on the session before it loads a user
        threadSession.getContext().setRealm(realm);
        UserModel user = threadSession.users().getUserById(realm, subject.userId());
        if (user == null) {
            return;
        }
        EventBuilder event = EventLoggerUtils.createEvent(threadSession, realm,
                realm.getClientById(subject.clientId()), subject.connection()).user(user);
        report(event, outcome, user.getUsername());
        if (outcome != AuthOutcome.REFUSED) {
            LoginAttempts.record(threadSession, user, subject,
                    outcome == AuthOutcome.ACCEPTED);
        }
    }

    private static void report(EventBuilder event, AuthOutcome outcome, String userName) {
        if (outcome == AuthOutcome.ACCEPTED) {
            event.event(EventType.LOGIN).detail(EventLoggerUtils.RADIUS_MESSAGE,
                    "Access-Accept for " + userName).success();
        } else if (outcome == AuthOutcome.WRONG_CREDENTIALS) {
            event.event(EventType.LOGIN_ERROR).detail(EventLoggerUtils.RADIUS_MESSAGE,
                            "Access-Reject for " + userName + ": wrong password or OTP code")
                    .error(Errors.INVALID_USER_CREDENTIALS);
        } else {
            event.event(EventType.LOGIN_ERROR).detail(EventLoggerUtils.RADIUS_MESSAGE,
                            "Access-Reject for " + userName + ": refused by an attribute rule "
                                    + "or by the upstream RADIUS server")
                    .error(Errors.ACCESS_DENIED);
        }
    }
}
