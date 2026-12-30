package com.github.vzakharchenko.radius.dm.api;

import com.github.vzakharchenko.radius.client.RadiusLoginProtocolFactory;
import com.github.vzakharchenko.radius.dm.jpa.DisconnectMessageManager;
import org.keycloak.Config;
import org.keycloak.models.ClientModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.utils.KeycloakModelUtils;
import org.keycloak.models.utils.PostMigrationEvent;
import org.keycloak.services.resource.RealmResourceProviderFactory;

/**
 * Factory of the session REST API under {@code /realms/{realm}/radius}. It holds no request
 * state: every request gets its own {@link RadiusServiceImpl}.
 */
public class RadiusServiceFactory implements RealmResourceProviderFactory {

    public static final String RADIUS_SERVICE = "radius";
    /** Client role on a RADIUS client: read the active RADIUS sessions of the realm. */
    public static final String VIEW_SESSIONS_ROLE = "view-radius-sessions";
    /** Client role on a RADIUS client: end RADIUS sessions; includes viewing them. */
    public static final String MANAGE_SESSIONS_ROLE = "manage-radius-sessions";

    @Override
    public RadiusService create(KeycloakSession session) {
        return new RadiusServiceImpl(session, new DisconnectMessageManager(session),
                new KeycloakStaticHelperImpl());
    }

    @Override
    public void init(Config.Scope scope) {
        // no configuration
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
        // fired inside the transaction that creates, imports or changes the client
        factory.register(event -> {
            if (event instanceof ClientModel.ClientProtocolUpdatedEvent protocolUpdated) {
                ensureRoles(protocolUpdated.getClient());
            }
        });
        // at startup: clients that existed before this version was installed
        factory.register(event -> {
            if (event instanceof PostMigrationEvent started) {
                KeycloakModelUtils.runJobInTransaction(started.getFactory(),
                        RadiusServiceFactory::ensureRolesInAllRealms);
            }
        });
    }

    private static void ensureRolesInAllRealms(KeycloakSession session) {
        session.realms().getRealmsStream().forEach(realm -> {
            session.getContext().setRealm(realm);
            realm.getClientsStream().toList().forEach(RadiusServiceFactory::ensureRoles);
        });
    }

    /** Gives a RADIUS client the two API roles; other clients are left alone. */
    private static void ensureRoles(ClientModel client) {
        if (client != null && RadiusLoginProtocolFactory.RADIUS_PROTOCOL
                .equalsIgnoreCase(client.getProtocol())) {
            addRole(client, VIEW_SESSIONS_ROLE, "Read the active RADIUS sessions of this realm");
            addRole(client, MANAGE_SESSIONS_ROLE, "End RADIUS sessions of this realm");
        }
    }

    private static void addRole(ClientModel client, String name, String description) {
        if (client.getRole(name) == null) {
            client.addRole(name).setDescription(description);
        }
    }

    @Override
    public void close() {
        // nothing to release
    }

    @Override
    public String getId() {
        return RADIUS_SERVICE;
    }
}
