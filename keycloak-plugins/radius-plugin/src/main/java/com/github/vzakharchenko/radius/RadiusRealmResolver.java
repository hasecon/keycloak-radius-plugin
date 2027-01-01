package com.github.vzakharchenko.radius;

import com.github.vzakharchenko.radius.client.RadiusLoginProtocolFactory;
import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.radius.RadiusLibraryUtils;
import org.apache.commons.lang3.StringUtils;
import org.jboss.logging.Logger;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.tinyradius.attribute.RadiusAttribute;
import org.tinyradius.packet.RadiusPacket;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Decides which realm a RADIUS request is for: a realm attribute of the request, then the
 * "user@realm" suffix, then the first realm of the RADIUS client that sent it, then the only
 * realm that has a RADIUS client. The result must be a realm the sending client may use.
 */
public final class RadiusRealmResolver {

    private static final Logger LOGGER = Logger.getLogger(RadiusRealmResolver.class);
    private static final int SINGLE = 1;

    private RadiusRealmResolver() {
    }

    /**
     * @param realmAttributes names of the request attributes that may carry a realm name
     * @return the realm, or null if the request names an unknown realm or one that the sending
     * client may not use
     */
    public static RealmModel resolve(KeycloakSession session, RadiusPacket radiusPacket,
                                     Collection<String> realmAttributes) {
        RealmModel realm = named(session, radiusPacket, realmAttributes);
        NasClient nasClient = NasClient.of(session);
        if (realm != null && nasClient != null && !nasClient.allowsRealm(realm.getName())) {
            LOGGER.warnf("RADIUS client \"%s\" asked for realm %s, which it may not use",
                    nasClient.getName(), realm.getName());
            return null;
        }
        return realm;
    }

    private static RealmModel named(KeycloakSession session, RadiusPacket radiusPacket,
                                    Collection<String> realmAttributes) {
        for (String attributeName : realmAttributes) {
            RadiusAttribute attribute = radiusPacket.getAttribute(attributeName);
            if (attribute != null) {
                return byName(session, attribute.getValueString());
            }
        }
        return fromUserName(session, radiusPacket);
    }

    private static RealmModel fromUserName(KeycloakSession session, RadiusPacket radiusPacket) {
        RadiusAttribute userName = radiusPacket.getAttribute("User-Name");
        String realmName = userName == null ? null
                : StringUtils.substringAfterLast(userName.getValueString(), "@");
        RealmModel realm = null;
        if (StringUtils.isNotEmpty(realmName)) {
            realm = byName(session, realmName);
        }
        return realm == null ? fallback(session) : realm;
    }

    /** @return the realm a packet names, or null: a name that cannot be one is not looked up */
    private static RealmModel byName(KeycloakSession session, String name) {
        return RadiusLibraryUtils.canBeAName(name)
                ? session.realms().getRealmByName(name) : null;
    }

    private static RealmModel fallback(KeycloakSession session) {
        NasClient nasClient = NasClient.of(session);
        String bound = nasClient == null ? null : nasClient.defaultRealm();
        if (bound == null) {
            return onlyRadiusRealm(session);
        }
        RealmModel realm = session.realms().getRealmByName(bound);
        if (realm == null) {
            LOGGER.warnf("RADIUS client \"%s\": its first realm in radius.config, \"%s\", "
                    + "does not exist. Realm names are case sensitive.", nasClient.getName(),
                    bound);
        }
        return realm;
    }

    private static RealmModel onlyRadiusRealm(KeycloakSession session) {
        List<RealmModel> realms = session.realms()
                .getRealmsStream().filter(realmModel -> realmModel.isEnabled() && realmModel
                        .getClientsStream().anyMatch(clientModel -> clientModel.isEnabled()
                                && Objects.equals(clientModel.getProtocol(),
                                RadiusLoginProtocolFactory.RADIUS_PROTOCOL)))
                .toList();
        if (realms.isEmpty()) {
            throw new IllegalStateException("Radius Realm does not exist. "
                    + "Please create at least one realm with radius client");
        }
        if (realms.size() > SINGLE) {
            throw new IllegalStateException("Found more than one Radius Realm ("
                    + realms.stream().map(RealmModel::getName).collect(Collectors.joining(", "))
                    + "). Name the realm in the request, or list the realms of each client "
                    + "under \"clients\" in radius.config: the first one is its default.");
        }
        return realms.getFirst();
    }
}
