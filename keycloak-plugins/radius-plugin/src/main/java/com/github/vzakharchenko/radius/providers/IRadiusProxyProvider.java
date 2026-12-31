package com.github.vzakharchenko.radius.providers;

import org.keycloak.models.KeycloakSession;
import org.keycloak.provider.Provider;
import org.tinyradius.server.RequestCtx;

public interface IRadiusProxyProvider extends Provider {
    /**
     * Decides, inside the transaction of the request, whether it is forwarded.
     *
     * @return the pending call, or null if the request is not forwarded
     */
    IUpstreamCall prepare(KeycloakSession session, RequestCtx msg);
}
