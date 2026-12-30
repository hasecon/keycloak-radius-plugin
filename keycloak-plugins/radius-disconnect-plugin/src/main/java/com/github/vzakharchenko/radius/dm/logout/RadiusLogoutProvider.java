package com.github.vzakharchenko.radius.dm.logout;

import com.github.vzakharchenko.radius.providers.IRadiusCOAProvider;
import org.keycloak.models.KeycloakSession;
import org.tinyradius.packet.AccountingRequest;

/**
 * What a Keycloak session gets from the factory. Keycloak closes every provider at the end
 * of the session that used it; that must not stop the worker of the factory, so closing this
 * object does nothing.
 */
final class RadiusLogoutProvider implements IRadiusCOAProvider {

    private final IRadiusCOAProvider radiusLogout;

    /* default */ RadiusLogoutProvider(IRadiusCOAProvider radiusLogout) {
        this.radiusLogout = radiusLogout;
    }

    @Override
    public void initSession(AccountingRequest accountingRequest, KeycloakSession session,
                            String sessionId) {
        radiusLogout.initSession(accountingRequest, session, sessionId);
    }

    @Override
    public Runnable logout(AccountingRequest accountingRequest, KeycloakSession session) {
        return radiusLogout.logout(accountingRequest, session);
    }

    @Override
    public void close() {
        // nothing belongs to the session
    }
}
