package com.github.vzakharchenko.radius.dm.api;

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

    @Test
    public void radiusClientGetsBothRolesWhenItsProtocolIsSet() {
        listener.onEvent((ClientModel.ClientProtocolUpdatedEvent) () -> clientModel);
        verify(clientModel).addRole(VIEW_SESSIONS_ROLE);
        verify(clientModel).addRole(MANAGE_SESSIONS_ROLE);
    }

    @Test
    public void existingRolesAreNotCreatedAgain() {
        when(clientModel.getRole(anyString())).thenReturn(mock(RoleModel.class));
        listener.onEvent((ClientModel.ClientProtocolUpdatedEvent) () -> clientModel);
        verify(clientModel, never()).addRole(anyString());
    }

    @Test
    public void otherClientsGetNoRoles() {
        when(clientModel.getProtocol()).thenReturn(OIDCLoginProtocol.LOGIN_PROTOCOL);
        listener.onEvent((ClientModel.ClientProtocolUpdatedEvent) () -> clientModel);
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
