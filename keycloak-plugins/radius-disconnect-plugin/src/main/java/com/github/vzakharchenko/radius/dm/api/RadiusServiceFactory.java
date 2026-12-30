package com.github.vzakharchenko.radius.dm.api;

import com.github.vzakharchenko.radius.client.RadiusLoginProtocolFactory;
import com.github.vzakharchenko.radius.dm.jpa.DisconnectMessageManager;
import org.jboss.logging.Logger;
import org.keycloak.Config;
import org.keycloak.models.AbstractKeycloakTransaction;
import org.keycloak.models.ClientModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.RealmModel;
import org.keycloak.models.utils.KeycloakModelUtils;
import org.keycloak.models.utils.PostMigrationEvent;
import org.keycloak.services.resource.RealmResourceProviderFactory;
import org.keycloak.utils.KeycloakSessionUtil;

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

    private static final Logger LOGGER = Logger.getLogger(RadiusServiceFactory.class);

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
        factory.register(event -> {
            if (event instanceof ClientModel.ClientProtocolUpdatedEvent protocolUpdated) {
                ensureRolesAfterCommit(factory, protocolUpdated.getClient());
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

    /**
     * The event comes in the middle of the transaction that creates, imports or changes the
     * client. An import adds the roles from its file after that; a role added here in the
     * meantime would keep its generated id instead of the one in the file. So the roles are
     * added when that transaction is done, and only the ones that are still missing.
     */
    private static void ensureRolesAfterCommit(KeycloakSessionFactory factory,
                                               ClientModel client) {
        if (client != null && isRadiusClient(client)) {
            // the session of the request that changes the client; it is not ours to close
            afterCommit(KeycloakSessionUtil.getKeycloakSession(), factory, client);
        }
    }

    private static void afterCommit(KeycloakSession current, KeycloakSessionFactory factory,
                                    ClientModel client) {
        if (current == null) {
            // without a session to follow, the roles are added at the next start
            return;
        }
        String realmId = client.getRealm().getId();
        String id = client.getId();
        current.getTransactionManager().enlistAfterCompletion(new AbstractKeycloakTransaction() {
            @Override
            protected void commitImpl() {
                ensureRolesNow(factory, realmId, id);
            }

            @Override
            protected void rollbackImpl() {
                // the client was not created or changed after all
            }
        });
    }

    /** Never fails: the transaction that created the client is already committed. */
    private static void ensureRolesNow(KeycloakSessionFactory factory, String realmId,
                                       String id) {
        try {
            KeycloakModelUtils.runJobInTransaction(factory, session -> {
                RealmModel realm = session.realms().getRealm(realmId);
                if (realm != null) {
                    session.getContext().setRealm(realm);
                    ensureRoles(realm.getClientById(id));
                }
            });
        } catch (RuntimeException e) {
            LOGGER.error("the roles of the RADIUS session API could not be added to a new "
                    + "client; they are added when Keycloak starts again", e);
        }
    }

    private static boolean isRadiusClient(ClientModel client) {
        return RadiusLoginProtocolFactory.RADIUS_PROTOCOL
                .equalsIgnoreCase(client.getProtocol());
    }

    private static void ensureRolesInAllRealms(KeycloakSession session) {
        session.realms().getRealmsStream().forEach(realm -> {
            session.getContext().setRealm(realm);
            realm.getClientsStream().toList().forEach(RadiusServiceFactory::ensureRoles);
        });
    }

    /** Gives a RADIUS client the two API roles; other clients are left alone. */
    private static void ensureRoles(ClientModel client) {
        if (client != null && isRadiusClient(client)) {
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
