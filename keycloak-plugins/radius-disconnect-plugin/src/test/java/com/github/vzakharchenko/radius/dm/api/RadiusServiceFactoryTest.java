package com.github.vzakharchenko.radius.dm.api;

import static org.mockito.Mockito.atLeast;
import static org.mockito.ArgumentMatchers.any;
import org.testng.annotations.AfterMethod;
import org.keycloak.utils.KeycloakSessionUtil;
import org.keycloak.models.KeycloakTransaction;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import org.keycloak.Config;
import org.keycloak.connections.jpa.JpaConnectionProvider;
import org.keycloak.models.ClientModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RoleModel;
import org.keycloak.models.utils.PostMigrationEvent;
import org.keycloak.protocol.oidc.OIDCLoginProtocol;
import org.keycloak.provider.ProviderEventListener;
import org.mockito.ArgumentCaptor;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import static com.github.vzakharchenko.radius.dm.api.RadiusServiceFactory.MANAGE_SESSIONS_ROLE;
import static com.github.vzakharchenko.radius.dm.api.RadiusServiceFactory.VIEW_SESSIONS_ROLE;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNotSame;

public class RadiusServiceFactoryTest extends AbstractRadiusTest {

    private final RadiusServiceFactory factory = new RadiusServiceFactory();
    private ProviderEventListener listener;

    @BeforeMethod
    public void beforeTests() {
        when(clientModel.addRole(anyString())).thenAnswer(i -> mock(RoleModel.class));
        ArgumentCaptor<ProviderEventListener> captor =
                ArgumentCaptor.forClass(ProviderEventListener.class);
        factory.postInit(keycloakSessionFactory);
        verify(keycloakSessionFactory, times(2)).register(captor.capture());
        listener = event -> captor.getAllValues().forEach(each -> each.onEvent(event));
        KeycloakSessionUtil.setKeycloakSession(session);
    }

    @AfterMethod(alwaysRun = true)
    public void afterTests() {
        KeycloakSessionUtil.setKeycloakSession(null);
    }

    private KeycloakSession sessionWithJpa() {
        KeycloakSession other = mock(KeycloakSession.class);
        when(other.getProvider(JpaConnectionProvider.class))
                .thenReturn(mock(JpaConnectionProvider.class));
        return other;
    }

    /** K6: one shared resource object would carry one request's session into the next. */
    @Test
    public void everyRequestGetsItsOwnResource() {
        RadiusService first = factory.create(sessionWithJpa());
        RadiusService second = factory.create(sessionWithJpa());
        assertNotNull(first);
        assertNotSame(first, second);
    }

    @Test
    public void methods() {
        factory.init(new Config.SystemPropertiesScope(null));
        factory.close();
        assertEquals(factory.getId(), "radius");
    }

    /** Ends the transaction in which a client was created, imported or changed. */
    private void transactionEnds(boolean committed) {
        ArgumentCaptor<KeycloakTransaction> enlisted =
                ArgumentCaptor.forClass(KeycloakTransaction.class);
        verify(keycloakTransactionManager, atLeast(0)).enlistAfterCompletion(enlisted.capture());
        enlisted.getAllValues().forEach(transaction -> {
            transaction.begin();
            if (committed) {
                transaction.commit();
            } else {
                transaction.rollback();
            }
        });
    }

    /**
     * The roles are added when the transaction of the client is done. Adding them in the
     * middle of it makes a realm import fail: the import adds the roles of its file later in
     * the same transaction, and they would then be there twice.
     */
    @Test
    public void radiusClientGetsBothRolesOnceItsTransactionIsDone() {
        listener.onEvent((ClientModel.ClientProtocolUpdatedEvent) () -> clientModel);
        verify(clientModel, never()).addRole(anyString());

        transactionEnds(true);
        verify(clientModel).addRole(VIEW_SESSIONS_ROLE);
        verify(clientModel).addRole(MANAGE_SESSIONS_ROLE);
    }

    @Test
    public void rolesThatAnImportBroughtAreNotAddedAgain() {
        listener.onEvent((ClientModel.ClientProtocolUpdatedEvent) () -> clientModel);
        // the import went on and created the roles of its file
        when(clientModel.getRole(anyString())).thenReturn(mock(RoleModel.class));
        transactionEnds(true);
        verify(clientModel, never()).addRole(anyString());
    }

    @Test
    public void nothingIsAddedWhenTheTransactionIsRolledBack() {
        listener.onEvent((ClientModel.ClientProtocolUpdatedEvent) () -> clientModel);
        transactionEnds(false);
        verify(clientModel, never()).addRole(anyString());
    }

    @Test
    public void clientThatIsGoneAfterTheCommitIsSkipped() {
        listener.onEvent((ClientModel.ClientProtocolUpdatedEvent) () -> clientModel);
        when(realmModel.getClientById(anyString())).thenReturn(null);
        transactionEnds(true);
        verify(clientModel, never()).addRole(anyString());
    }

    /** The client is committed by then: a failure here must not look like a failed create. */
    @Test
    public void failureAfterTheCommitStaysHere() {
        listener.onEvent((ClientModel.ClientProtocolUpdatedEvent) () -> clientModel);
        when(clientModel.addRole(anyString())).thenThrow(new IllegalStateException("database"));
        transactionEnds(true);
        verify(clientModel).addRole(anyString());
    }

    @Test
    public void withoutASessionTheRolesWaitForTheNextStart() {
        KeycloakSessionUtil.setKeycloakSession(null);
        listener.onEvent((ClientModel.ClientProtocolUpdatedEvent) () -> clientModel);
        verify(keycloakTransactionManager, never()).enlistAfterCompletion(any());
    }

    @Test
    public void otherClientsGetNoRoles() {
        when(clientModel.getProtocol()).thenReturn(OIDCLoginProtocol.LOGIN_PROTOCOL);
        listener.onEvent((ClientModel.ClientProtocolUpdatedEvent) () -> clientModel);
        verify(keycloakTransactionManager, never()).enlistAfterCompletion(any());
        verify(clientModel, never()).addRole(anyString());
    }

    @Test
    public void existingRadiusClientsGetTheRolesAtStartup() {
        listener.onEvent(new PostMigrationEvent(keycloakSessionFactory));
        verify(clientModel).addRole(VIEW_SESSIONS_ROLE);
        verify(clientModel).addRole(MANAGE_SESSIONS_ROLE);
    }

    @Test
    public void unrelatedEventsAreIgnored() {
        listener.onEvent((ClientModel.ClientCreationEvent) () -> clientModel);
        verify(clientModel, never()).addRole(anyString());
    }
}
