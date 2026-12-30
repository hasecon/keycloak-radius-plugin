package com.github.vzakharchenko.radius.radius.handlers;

import com.github.vzakharchenko.radius.configuration.RadiusConfigHelper;
import com.github.vzakharchenko.radius.models.NasClient;
import org.tinyradius.server.SecretProvider;

import java.net.InetSocketAddress;

/**
 * Looks up the shared secret of a peer in the configured RADIUS clients. A peer that is not
 * configured has no secret, and its packets are dropped.
 */
public class KeycloakSecretProvider implements SecretProvider {

    /**
     * @return the configured client for this peer, or null if the peer is unknown
     */
    public static NasClient findClient(InetSocketAddress address) {
        if (address == null || address.getAddress() == null) {
            return null;
        }
        return RadiusConfigHelper.getConfig().getRadiusSettings()
                .findNasClient(address.getAddress());
    }

    @Override
    public String getSharedSecret(InetSocketAddress address) {
        NasClient client = findClient(address);
        return client == null ? null : client.getSecret();
    }
}
