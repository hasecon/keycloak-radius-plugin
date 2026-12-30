package com.github.vzakharchenko.radius.proxy.providers;

import org.keycloak.models.KeycloakSession;
import org.keycloak.provider.Provider;

public interface IRadiusProxyEndpointProvider extends Provider {
    /**
     * @return the name of the upstream RADIUS server (an entry of "upstreams" in radius.config)
     * that requests of the current user are forwarded to, or null
     * @throws IllegalStateException if the user is set up for proxying in a way that is no
     *                               longer supported
     */
    String getUpstreamName(KeycloakSession session);
}
