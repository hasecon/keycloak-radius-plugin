package com.github.vzakharchenko.radius.providers;

import org.keycloak.models.KeycloakSession;
import org.keycloak.provider.Provider;
import org.tinyradius.packet.AccountingRequest;

public interface IRadiusCOAProvider extends Provider {
    void initSession(AccountingRequest accountingRequest,
                     KeycloakSession session, String sessionId);

    /**
     * Handles an accounting record of a RADIUS session that has no Keycloak session (any more).
     * Called inside the transaction of the request.
     *
     * @return what remains to be done once that transaction has ended, such as telling the
     * device to disconnect, or null. It must not block the caller for long.
     */
    Runnable logout(AccountingRequest accountingRequest, KeycloakSession session);
}
