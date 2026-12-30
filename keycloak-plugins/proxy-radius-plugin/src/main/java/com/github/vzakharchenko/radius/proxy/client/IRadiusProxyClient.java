package com.github.vzakharchenko.radius.proxy.client;

import com.github.vzakharchenko.radius.models.RadiusUpstream;
import org.tinyradius.packet.RadiusPacket;

/** Sends a request to an upstream RADIUS server. */
@FunctionalInterface
public interface IRadiusProxyClient {
    /**
     * @return the verified answer of the upstream server, or null if it gave none
     */
    RadiusPacket request(RadiusPacket request, RadiusUpstream upstream);
}
