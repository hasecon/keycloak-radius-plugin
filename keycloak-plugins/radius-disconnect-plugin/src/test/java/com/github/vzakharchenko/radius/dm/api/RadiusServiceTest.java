package com.github.vzakharchenko.radius.dm.api;

import com.github.vzakharchenko.radius.dm.jpa.DmTableManager;
import com.github.vzakharchenko.radius.dm.models.DisconnectMessageModel;
import com.github.vzakharchenko.radius.dm.models.RadiusInfoModel;
import com.github.vzakharchenko.radius.dm.models.RadiusServiceModel;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import com.github.vzakharchenko.radius.test.ModelBuilder;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotAuthorizedException;
import jakarta.ws.rs.POST;
import org.keycloak.models.GroupModel;
import org.keycloak.models.RoleModel;
import org.keycloak.protocol.oidc.OIDCLoginProtocol;
import org.keycloak.representations.AccessToken;
import org.keycloak.util.JsonSerialization;
import org.mockito.Mock;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.lang.reflect.Method;
import java.util.List;
import java.util.stream.Stream;

import static com.github.vzakharchenko.radius.dm.api.RadiusServiceFactory.MANAGE_SESSIONS_ROLE;
import static com.github.vzakharchenko.radius.dm.api.RadiusServiceFactory.VIEW_SESSIONS_ROLE;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertSame;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.expectThrows;

public class RadiusServiceTest extends AbstractRadiusTest {

    @Mock
    private DmTableManager tableManager;
    @Mock
    private KeycloakStaticHelper keycloakStaticHelper;

    private RadiusServiceImpl radiusService;

    @BeforeMethod
    public void beforeTests() {
        reset(tableManager, keycloakStaticHelper);
        radiusService = new RadiusServiceImpl(session, tableManager, keycloakStaticHelper);
        tokenWithClientRole(CLIENT_ID, MANAGE_SESSIONS_ROLE);
        RoleModel role = mock(RoleModel.class);
        when(role.getName()).thenReturn("some-role");
        GroupModel group = mock(GroupModel.class);
        when(group.getName()).thenReturn("some-group");
        when(userModel.getRoleMappingsStream()).thenAnswer(i -> Stream.of(role));
        when(userModel.getGroupsStream()).thenAnswer(i -> Stream.of(group));
    }

    private void tokenWithClientRole(String clientId, String role) {
        AccessToken accessToken = new AccessToken();
        accessToken.addAccess(clientId).addRole(role);
        when(keycloakStaticHelper.getAccessToken(session)).thenReturn(accessToken);
    }

    private DisconnectMessageModel activeSession(String framedIp) {
        DisconnectMessageModel model = new DisconnectMessageModel();
        model.setClientId("clientId");
        model.setKeycloakSessionId("sessionId");
        model.setUserId(USER);
        model.setRealmId(REALM_RADIUS_ID);
        model.setFramedIp(framedIp);
        return model;
    }

    @Test
    public void resourceIsTheServiceItself() {
        assertSame(radiusService.getResource(), radiusService);
        radiusService.close();
    }

    @Test
    public void viewRoleMayRead() {
        tokenWithClientRole(CLIENT_ID, VIEW_SESSIONS_ROLE);
        radiusService.checkToken(VIEW_SESSIONS_ROLE, MANAGE_SESSIONS_ROLE);
    }

    @Test
    public void viewRoleMayNotLogOut() {
        tokenWithClientRole(CLIENT_ID, VIEW_SESSIONS_ROLE);
        expectThrows(ForbiddenException.class, () -> radiusService.logout("ip", "station"));
        verify(tableManager, never()).getActiveSession(any(), any(), any());
    }

    @Test
    public void realmRoleOfTheOldVersionGivesNoAccess() {
        AccessToken.Access access = new AccessToken.Access();
        access.addRole("Radius Session Role");
        access.addRole(VIEW_SESSIONS_ROLE);
        AccessToken accessToken = new AccessToken();
        accessToken.setRealmAccess(access);
        when(keycloakStaticHelper.getAccessToken(session)).thenReturn(accessToken);
        expectThrows(ForbiddenException.class, () -> radiusService.getRadiusInfo("x", 0, 10));
    }

    @Test
    public void roleOfAnotherClientGivesNoAccess() {
        tokenWithClientRole("some-other-client", MANAGE_SESSIONS_ROLE);
        expectThrows(ForbiddenException.class, () -> radiusService.getActiveUser("ip", "x"));
    }

    @Test
    public void roleOfANonRadiusClientGivesNoAccess() {
        when(clientModel.getProtocol()).thenReturn(OIDCLoginProtocol.LOGIN_PROTOCOL);
        expectThrows(ForbiddenException.class, () -> radiusService.getActiveUser("ip", "x"));
    }

    @Test
    public void roleOfADisabledRadiusClientGivesNoAccess() {
        when(clientModel.isEnabled()).thenReturn(false);
        expectThrows(ForbiddenException.class, () -> radiusService.getActiveUser("ip", "x"));
    }

    @Test
    public void tokenWithoutAnyRolesIsForbidden() {
        when(keycloakStaticHelper.getAccessToken(session)).thenReturn(new AccessToken());
        expectThrows(ForbiddenException.class, () -> radiusService.getActiveUser("ip", "x"));
    }

    @Test
    public void missingTokenIsUnauthorized() {
        when(keycloakStaticHelper.getAccessToken(session)).thenReturn(null);
        expectThrows(NotAuthorizedException.class, () -> radiusService.getActiveUser("ip", "x"));
        expectThrows(NotAuthorizedException.class, () -> radiusService.logout("ip", "x"));
        expectThrows(NotAuthorizedException.class, () -> radiusService.getRadiusInfo("x", 0, 1));
    }

    @Test
    public void getActiveUserTest() {
        when(tableManager.getActiveSession(any(), any(), any()))
                .thenReturn(activeSession("10.0.0.1"));
        RadiusServiceModel activeUser = radiusService.getActiveUser("test", "test");
        assertEquals(activeUser.getClientId(), "clientId");
        assertEquals(activeUser.getRoles(), List.of("some-role"));
        assertEquals(activeUser.getGroups(), List.of("some-group"));
    }

    @Test
    public void getActiveUserNullTest() {
        when(tableManager.getActiveSession(any(), any(), any())).thenReturn(null);
        RadiusServiceModel activeUser = radiusService.getActiveUser("test", "test");
        assertNotNull(activeUser);
        assertNull(activeUser.getClientId());
    }

    @Test
    public void sessionOfADeletedUserIsStillListed() {
        when(userProvider.getUserById(realmModel, USER)).thenReturn(null);
        when(tableManager.getActiveSession(any(), any(), any()))
                .thenReturn(activeSession("10.0.0.1"));
        RadiusServiceModel activeUser = radiusService.getActiveUser("test", "test");
        assertEquals(activeUser.getClientId(), "clientId");
        assertTrue(activeUser.getRoles().isEmpty());
        assertTrue(activeUser.getGroups().isEmpty());
    }

    @Test
    public void infoListsOnePageOfSessions() {
        when(tableManager.getAllActiveSessions(any(), any(), anyInt(), anyInt()))
                .thenReturn(List.of(activeSession("10.0.0.1")));
        RadiusInfoModel radiusInfo = radiusService.getRadiusInfo("test", 40, 20);
        assertEquals(radiusInfo.getActiveSessions().size(), 1);
        verify(tableManager).getAllActiveSessions(REALM_RADIUS_ID, "test", 40, 20);
    }

    @Test
    public void infoPageSizeHasADefaultAndALimit() {
        radiusService.getRadiusInfo("test", null, null);
        verify(tableManager).getAllActiveSessions(REALM_RADIUS_ID, "test", 0,
                RadiusServiceImpl.DEFAULT_PAGE_SIZE);
        radiusService.getRadiusInfo("test", -5, 1_000_000);
        verify(tableManager).getAllActiveSessions(REALM_RADIUS_ID, "test", 0,
                RadiusServiceImpl.MAX_PAGE_SIZE);
    }

    /** K7: the shared secret of the RADIUS server must not leave through the API. */
    @Test
    public void infoDoesNotContainTheSharedSecret() throws Exception {
        String json = JsonSerialization.writeValueAsString(
                radiusService.getRadiusInfo("test", 0, 10));
        assertFalse(json.toLowerCase().contains("secret"), json);
        assertFalse(json.contains(ModelBuilder.SHARED), json);
    }

    @Test
    public void logoutTest() {
        when(tableManager.getActiveSession(any(), any(), any()))
                .thenReturn(activeSession("test"));
        assertNotNull(radiusService.logout("test", "test"));
        verify(userSessionProvider).removeUserSession(realmModel, userSessionModel);
    }

    @Test
    public void logoutWithoutSessionTest() {
        when(tableManager.getActiveSession(any(), any(), any())).thenReturn(null);
        assertNotNull(radiusService.logout("test", "test"));
        verify(userSessionProvider, never()).removeUserSession(realmModel, userSessionModel);
    }

    @Test
    public void logoutwithoutIpTest() {
        when(tableManager.getActiveSession(any(), any(), any()))
                .thenReturn(activeSession(null));
        assertNotNull(radiusService.logout("test", "test"));
        verify(userSessionProvider, never()).removeUserSession(realmModel, userSessionModel);
    }

    @Test
    public void logoutSessionDoesNotExistTest() {
        when(tableManager.getActiveSession(any(), any(), any()))
                .thenReturn(activeSession("test"));
        when(userSessionProvider.getUserSession(eq(realmModel), anyString()))
                .thenReturn(null);
        assertNotNull(radiusService.logout("test", "test"));
        verify(userSessionProvider, never()).removeUserSession(realmModel, userSessionModel);
    }

    /** A request that changes state must not be reachable with GET. */
    @Test
    public void logoutIsAPostAndTheReadsAreGets() throws Exception {
        Method logout = RadiusService.class.getMethod("logout", String.class, String.class);
        assertNotNull(logout.getAnnotation(POST.class));
        assertNull(logout.getAnnotation(GET.class));
        assertNotNull(RadiusService.class.getMethod("getActiveUser", String.class,
                String.class).getAnnotation(GET.class));
        assertNotNull(RadiusService.class.getMethod("getRadiusInfo", String.class,
                Integer.class, Integer.class).getAnnotation(GET.class));
    }
}
