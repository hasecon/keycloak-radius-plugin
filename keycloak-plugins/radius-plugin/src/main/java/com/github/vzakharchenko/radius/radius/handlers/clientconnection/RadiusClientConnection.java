package com.github.vzakharchenko.radius.radius.handlers.clientconnection;

import com.github.vzakharchenko.radius.radius.RadiusLibraryUtils;
import org.keycloak.common.ClientConnection;
import org.tinyradius.packet.RadiusPacket;

import java.net.InetAddress;
import java.net.InetSocketAddress;

/**
 * The peer of a RADIUS request as Keycloak sees it. The remote address is the address the
 * packet really came from; what the request claims about itself (NAS-IP-Address) is available
 * separately and is never used to identify the peer.
 */
public class RadiusClientConnection implements ClientConnection {

    private final InetSocketAddress inetSocketAddress;
    private final RadiusPacket radiusPacket;

    public RadiusClientConnection(InetSocketAddress inetSocketAddress,
                                  RadiusPacket radiusPacket) {
        this.inetSocketAddress = inetSocketAddress;
        this.radiusPacket = radiusPacket;
    }

    @Override
    public String getRemoteAddr() {
        InetAddress address = inetSocketAddress.getAddress();
        return address == null ? "" : address.getHostAddress();
    }

    /**
     * @return the remote address as well: no reverse DNS lookup is made, it would block the
     * request and let the peer's DNS choose what ends up in logs and lockouts
     */
    @Override
    public String getRemoteHost() {
        return getRemoteAddr();
    }

    @Override
    public int getRemotePort() {
        return inetSocketAddress.getPort();
    }

    /**
     * @return the NAS-IP-Address attribute of the request, or an empty string; for information
     * only
     */
    public String getNasIpAddress() {
        return RadiusLibraryUtils.getAttributeValue(radiusPacket, "NAS-IP-Address");
    }

    @Override
    public String getLocalAddr() {
        String attributeValue = radiusPacket.getAttributeValue("Calling-Station-Id");
        return attributeValue == null ? getRemoteAddr() : attributeValue;
    }

    @Override
    public int getLocalPort() {
        return 0;
    }

    public InetSocketAddress getInetSocketAddress() {
        return inetSocketAddress;
    }
}
