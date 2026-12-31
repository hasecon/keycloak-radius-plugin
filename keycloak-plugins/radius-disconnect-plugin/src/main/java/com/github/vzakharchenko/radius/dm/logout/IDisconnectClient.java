package com.github.vzakharchenko.radius.dm.logout;

import org.tinyradius.packet.RadiusPacket;

import java.net.InetSocketAddress;

/** Sends a Disconnect-Request to a device. */
@FunctionalInterface
public interface IDisconnectClient {
    /**
     * @return the verified answer of the device, or null if it gave none
     */
    RadiusPacket request(RadiusPacket request, InetSocketAddress target, String secret);
}
