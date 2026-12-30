package com.github.vzakharchenko.radius.providers;

import org.tinyradius.packet.RadiusPacket;

/**
 * A request that is ready to be forwarded to an upstream RADIUS server. It is prepared inside
 * the transaction of the request and carried out after that transaction has ended, so a slow
 * upstream server never holds a database connection.
 */
@FunctionalInterface
public interface IUpstreamCall {
    /**
     * Forwards the request. It runs without a Keycloak session.
     *
     * @param localAnswer the answer Keycloak itself would give
     * @return the answer to send to the device; null if nothing may be sent
     */
    RadiusPacket send(RadiusPacket localAnswer);
}
