package com.github.vzakharchenko.radius.radius.handlers.session;

import com.github.vzakharchenko.radius.radius.holder.IRadiusUserInfo;
import com.github.vzakharchenko.radius.radius.holder.IRadiusUserInfoGetter;
import org.keycloak.common.ClientConnection;
import org.keycloak.models.KeycloakSession;

/**
 * Who tried to log in, by identifier, so the outcome can be recorded in another transaction
 * than the one that checked the password.
 *
 * @param connection where the request came from
 */
public record AuthSubject(String realmId, String userId, String clientId,
                          ClientConnection connection) {

    /**
     * @return the subject of the login this session is handling, or null if the request did
     * not get as far as a known user
     */
    public static AuthSubject from(KeycloakSession session) {
        IRadiusUserInfoGetter getter = KeycloakSessionUtils.getRadiusUserInfo(session);
        if (getter == null) {
            return null;
        }
        IRadiusUserInfo info = getter.getRadiusUserInfo();
        return new AuthSubject(info.getRealmModel().getId(), info.getUserModel().getId(),
                info.getClientModel().getId(), info.getClientConnection());
    }
}
