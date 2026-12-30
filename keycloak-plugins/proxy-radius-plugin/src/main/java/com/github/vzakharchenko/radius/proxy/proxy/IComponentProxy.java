package com.github.vzakharchenko.radius.proxy.proxy;

import com.github.vzakharchenko.radius.providers.IUpstreamCall;
import org.keycloak.models.KeycloakSession;
import org.tinyradius.packet.RadiusPacket;

@FunctionalInterface
public interface IComponentProxy {
    /**
     * @return the call to the upstream server of the current user, or null if there is none
     */
    IUpstreamCall prepare(KeycloakSession session, RadiusPacket request);
}
