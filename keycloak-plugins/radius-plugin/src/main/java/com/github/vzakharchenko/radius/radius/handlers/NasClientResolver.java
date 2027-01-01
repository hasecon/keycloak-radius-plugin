package com.github.vzakharchenko.radius.radius.handlers;

import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.radius.handlers.protocols.ProtocolType;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.util.AttributeKey;
import org.jboss.logging.Logger;
import org.keycloak.models.KeycloakSession;
import org.tinyradius.packet.AccessRequest;

import java.net.InetSocketAddress;

/**
 * Finds the configured RADIUS client behind a request. A transport that authenticates its peer
 * itself (RadSec, by certificate) puts the client on the channel; for UDP the sender address
 * decides.
 */
public final class NasClientResolver {

    public static final AttributeKey<NasClient> CHANNEL_CLIENT =
            AttributeKey.valueOf("radius.nasClient");

    private static final Logger LOGGER = Logger.getLogger(NasClientResolver.class);

    private NasClientResolver() {
    }

    /**
     * @return the client, or null if the peer is not configured: the request must then be
     * refused
     */
    public static NasClient resolve(ChannelHandlerContext ctx, InetSocketAddress address) {
        Channel channel = ctx == null ? null : ctx.channel();
        NasClient onChannel = channel == null || !channel.hasAttr(CHANNEL_CLIENT)
                ? null : channel.attr(CHANNEL_CLIENT).get();
        return onChannel == null ? KeycloakSecretProvider.findClient(address) : onChannel;
    }

    /**
     * Makes the client of the request known to the session, so the realm of the request can
     * be chosen from the realms of that client.
     */
    public static void attach(ChannelHandlerContext ctx, InetSocketAddress address,
                              KeycloakSession session) {
        NasClient client = resolve(ctx, address);
        if (client != null) {
            client.attachTo(session);
        }
    }

    /**
     * @return true if the client behind the request may use the protocol
     */
    public static boolean allows(ChannelHandlerContext ctx, InetSocketAddress address,
                                 ProtocolType protocol) {
        NasClient client = resolve(ctx, address);
        if (client == null) {
            LOGGER.warn("RADIUS login refused: the sender is not a configured client");
            return false;
        }
        boolean allowed = client.allowsProtocol(protocol);
        if (!allowed) {
            LOGGER.warnf("RADIUS login refused: client \"%s\" may not use %s (see "
                    + "\"protocols\" in radius.config)", client.getName(), protocol);
        }
        return allowed;
    }

    /**
     * EAP is not supported. A device that is set up for it is told so in the log and gets
     * Access-Reject, like a device that uses a protocol it may not use.
     *
     * @return true if the request holds an EAP message
     */
    public static boolean usesEap(ChannelHandlerContext ctx, InetSocketAddress address,
                                  AccessRequest request) {
        boolean eap = AccessRequest.AUTH_EAP.equals(request.getAuthProtocol());
        if (eap) {
            NasClient client = resolve(ctx, address);
            LOGGER.warnf("RADIUS login refused: client \"%s\" sent an EAP message, and EAP is "
                    + "not supported; set the device to PAP", client == null ? "unknown"
                    : client.getName());
        }
        return eap;
    }
}
