package com.github.vzakharchenko.radius.radius;

import com.github.vzakharchenko.radius.event.log.EventLoggerUtils;
import com.github.vzakharchenko.radius.models.Attribute26Holder;
import org.apache.commons.lang3.Strings;
import org.jboss.logging.Logger;
import org.keycloak.authentication.authenticators.client.ClientIdAndSecretAuthenticator;
import org.keycloak.common.ClientConnection;
import org.keycloak.events.EventBuilder;
import org.keycloak.events.EventType;
import org.keycloak.models.ClientModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.util.JsonSerialization;
import org.tinyradius.attribute.AttributeType;
import org.tinyradius.attribute.RadiusAttribute;
import org.tinyradius.dictionary.Dictionary;
import org.tinyradius.packet.RadiusPacket;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.Comparator;
import java.util.Objects;

import static com.github.vzakharchenko.radius.client.RadiusLoginProtocolFactory.RADIUS_PROTOCOL;

public final class RadiusLibraryUtils {

    /**
     * Client attribute: "true" lets the service account of the client log in to RADIUS with
     * the client secret as password. Off unless set.
     */
    public static final String SERVICE_ACCOUNT_PASSWORD = "radius.serviceAccountPassword";

    private static final Logger LOGGER = Logger.getLogger(RadiusLibraryUtils.class);
    private static final String NO_RADIUS_CLIENT =
            "No enabled client with the radius protocol was found";

    private RadiusLibraryUtils() {
    }

    private static void replaceTypeType(AttributeType attributeType, int type) {
        try {
            Field typeCode = AttributeType.class.getDeclaredField("typeCode");
            try {
                typeCode.setAccessible(true);
                typeCode.set(attributeType, type);
            } finally {
                typeCode.setAccessible(false);
            }
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static RadiusAttribute get26Attribute(
            Dictionary dictionary,
            Attribute26Holder attribute26Holder) {
        AttributeType attributeType = new AttributeType(attribute26Holder.getVendor(),
                254, attribute26Holder.getAttributeName(),
                "string");
        replaceTypeType(attributeType, attribute26Holder.getNewType());
        return attributeType
                .create(dictionary, attribute26Holder.getValue());
    }

    public static String getRealUserName(String username, RealmModel realm) {
        return Strings.CS.removeEnd(username, "@" + realm.getName());
    }

    public static UserModel getUserByUsername(KeycloakSession localSession,
                                              String username, RealmModel realm) {
        UserModel user = localSession.users().getUserByUsername(realm, username);
        if (user == null) {
            user = localSession.users().getUserByUsername(realm, getRealUserName(username, realm));
        }
        return user;
    }

    public static UserModel getServiceAccount(KeycloakSession localSession,
                                              String username, RealmModel realm) {
        ClientModel clientModel = realm.getClientsStream()
                .filter(cm -> cm.isEnabled() && (cm.getClientId().equalsIgnoreCase(username) ||
                        cm.getClientId().equalsIgnoreCase(getRealUserName(username, realm))))
                .findFirst().orElse(null);

        return clientModel != null ? localSession.users().getServiceAccount(clientModel) : null;
    }

    public static UserModel getUserByEmail(KeycloakSession localSession,
                                           String username, RealmModel realm) {
        UserModel user = localSession.users().getUserByEmail(realm, username);
        if (user == null) {
            user = localSession.users().getUserByEmail(realm, getRealUserName(username, realm));
        }
        return user;
    }

    /**
     * @return false for a name from a packet that cannot be the name of a user or a realm: it
     * holds a NUL character. Such a name is not looked up, because a database refuses it as
     * a value, with an error.
     */
    public static boolean canBeAName(String name) {
        return name != null && name.indexOf('\0') < 0;
    }

    public static UserModel getUserModel(KeycloakSession localSession,
                                         String username, RealmModel realm) {
        if (!canBeAName(username)) {
            return null;
        }
        UserModel user = getUserByUsername(localSession, username, realm);
        if (user == null) {
            user = getUserByEmail(localSession, username, realm);
        }
        return user == null ? getServiceAccount(localSession, username, realm) : user;
    }

    public static String getUserName(RadiusPacket radiusPacket) {
        final RadiusAttribute attribute = radiusPacket.getAttribute(1);
        return attribute == null ?
                "" : attribute.getValueString();
    }

    public static void setUserName(RadiusPacket radiusPacket, String userName) {
        radiusPacket.addAttribute("User-Name", userName);
    }

    public static ClientModel getClient(ClientConnection clientConnection,
                                        KeycloakSession session,
                                        RealmModel realmModel) {
        // disabled clients do not count, and the choice must not depend on database order
        ClientModel client = realmModel.getClientsStream()
                .filter(c -> c.isEnabled() && Objects.equals(c.getProtocol(), RADIUS_PROTOCOL))
                .min(Comparator.comparing(ClientModel::getClientId))
                .orElse(null);
        if (client == null) {
            EventBuilder event = EventLoggerUtils.createEvent(session, realmModel,
                    clientConnection);
            LOGGER.error(NO_RADIUS_CLIENT);
            event.event(EventType.LOGIN_ERROR)
                    .detail(EventLoggerUtils.RADIUS_MESSAGE, NO_RADIUS_CLIENT)
                    .error(NO_RADIUS_CLIENT);
        }
        return client;
    }

    public static String getAttributeValue(RadiusPacket radiusPacket, String attributeName) {
        String attributeValue = radiusPacket.getAttributeValue(attributeName);
        return attributeValue == null ? "" : attributeValue;
    }

    public static byte[] getOrEmpty(byte[] data, int size) {
        return data != null ? data : new byte[size];
    }

    public static String writeValueAsString(Object obj) {
        try {
            return JsonSerialization.writeValueAsString(obj);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Why this account may not log in through RADIUS, or null if it may. A pending required
     * action (a temporary password, an unfinished OTP setup, ...) blocks a web login until it
     * is completed; RADIUS cannot complete it, so it refuses.
     */
    public static String loginRefusalReason(UserModel user) {
        String reason = null;
        if (user == null) {
            reason = "user does not exist";
        } else if (!user.isEnabled()) {
            reason = "user is disabled";
        } else if (user.getRequiredActionsStream().findAny().isPresent()) {
            reason = "user has a pending required action";
        }
        return reason;
    }

    /**
     * @return the client secret as RADIUS password of the service account of a client, if
     * that client has opted in with the attribute {@link #SERVICE_ACCOUNT_PASSWORD}; else null
     */
    public static String getServiceAccountPassword(UserModel userModel,
                                                   RealmModel realmModel) {
        if (userModel != null && userModel.isEnabled()
                && userModel.getServiceAccountClientLink() != null) {
            ClientModel clientModel = realmModel.
                    getClientById(userModel
                            .getServiceAccountClientLink());
            return clientModel != null && clientModel.isEnabled()
                    && Boolean.parseBoolean(clientModel.getAttribute(SERVICE_ACCOUNT_PASSWORD))
                    && ClientIdAndSecretAuthenticator.PROVIDER_ID.equals(
                    clientModel.getClientAuthenticatorType()) ? clientModel.getSecret() : null;
        }
        return null;
    }
}
