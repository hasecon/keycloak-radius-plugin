package com.github.vzakharchenko.radius.radius.handlers.session;

import com.github.vzakharchenko.radius.RadiusHelper;
import com.github.vzakharchenko.radius.client.RadiusLoginProtocolFactory;
import com.github.vzakharchenko.radius.radius.RadiusLibraryUtils;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import com.github.vzakharchenko.radius.test.ModelBuilder;
import org.keycloak.models.ClientModel;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.models.UserSessionModel;
import org.mockito.Mock;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.tinyradius.packet.AccessRequest;
import org.tinyradius.packet.AccountingRequest;
import org.tinyradius.server.SecretProvider;
import org.tinyradius.util.RadiusEndpoint;

import java.net.InetSocketAddress;
import java.util.stream.Stream;

import static com.github.vzakharchenko.radius.radius.handlers.session.AccountingSessionManager.ACCT_SESSION_ID;
import static com.github.vzakharchenko.radius.radius.handlers.session.AccountingSessionManager.ACCT_STATUS_TYPE;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertSame;
import static org.testng.Assert.assertTrue;

/**
 * H1 and H6: a disabled realm, a disabled RADIUS client and an account with a pending required
 * action must not get in, for authentication and for accounting alike.
 */
public class AccessPreconditionsTest extends AbstractRadiusTest {

    @Mock
    private SecretProvider secretProvider;

    private AuthRequestInitialization initialization;
    private InetSocketAddress address;

    @BeforeMethod
    public void beforeMethod() {
        reset(secretProvider);
        when(secretProvider.getSharedSecret(any())).thenReturn("test");
        initialization = new AuthRequestInitialization(secretProvider);
        address = new InetSocketAddress(ModelBuilder.IP, 0);
    }

    private boolean init() {
        return initialization.init(address, USER, authProtocol, session);
    }

    private ClientModel radiusClient(String clientId, boolean enabled) {
        ClientModel client = mock(ClientModel.class);
        when(client.getClientId()).thenReturn(clientId);
        when(client.getProtocol()).thenReturn(RadiusLoginProtocolFactory.RADIUS_PROTOCOL);
        when(client.isEnabled()).thenReturn(enabled);
        return client;
    }

    @Test
    public void enabledRealmClientAndUserAreAdmitted() {
        assertTrue(init());
    }

    @Test
    public void disabledRealmIsRefused() {
        when(realmModel.isEnabled()).thenReturn(false);
        assertFalse(init());
    }

    @Test
    public void disabledClientIsRefused() {
        when(clientModel.isEnabled()).thenReturn(false);
        assertFalse(init());
    }

    @Test
    public void temporaryPasswordIsRefused() {
        when(userModel.getRequiredActionsStream()).thenAnswer(i ->
                Stream.of(UserModel.RequiredAction.UPDATE_PASSWORD.name()));
        assertFalse(init());
    }

    @Test
    public void anyOtherPendingRequiredActionIsRefused() {
        when(userModel.getRequiredActionsStream()).thenAnswer(i ->
                Stream.of(UserModel.RequiredAction.CONFIGURE_TOTP.name()));
        assertFalse(init());
    }

    @Test
    public void clientChoiceDoesNotDependOnTheOrderOfTheClients() {
        ClientModel first = radiusClient("a-nas", true);
        ClientModel second = radiusClient("b-nas", true);
        when(realmModel.getClientsStream()).thenAnswer(i -> Stream.of(second, first));
        assertSame(RadiusLibraryUtils.getClient(clientConnection, session, realmModel), first);
        when(realmModel.getClientsStream()).thenAnswer(i -> Stream.of(first, second));
        assertSame(RadiusLibraryUtils.getClient(clientConnection, session, realmModel), first);
    }

    @Test
    public void disabledClientIsSkippedWhenChoosing() {
        ClientModel disabled = radiusClient("a-nas", false);
        ClientModel enabled = radiusClient("b-nas", true);
        when(realmModel.getClientsStream()).thenAnswer(i -> Stream.of(disabled, enabled));
        assertSame(RadiusLibraryUtils.getClient(clientConnection, session, realmModel), enabled);
    }

    @Test
    public void serviceAccountOfADisabledClientIsNotFound() {
        when(userProvider.getServiceAccount(clientModel)).thenReturn(userModel);
        assertSame(RadiusLibraryUtils.getServiceAccount(session, CLIENT_ID, realmModel),
                userModel);
        when(clientModel.isEnabled()).thenReturn(false);
        assertNull(RadiusLibraryUtils.getServiceAccount(session, CLIENT_ID, realmModel));
    }

    @Test
    public void disabledRealmIsNotTheDefaultRealm() {
        RealmModel disabledRealm = mock(RealmModel.class);
        ClientModel otherClient = radiusClient("other-nas", true);
        when(disabledRealm.getName()).thenReturn("disabled-realm");
        when(disabledRealm.isEnabled()).thenReturn(false);
        when(disabledRealm.getClientsStream()).thenAnswer(i -> Stream.of(otherClient));
        when(realmProvider.getRealmsStream()).thenAnswer(i ->
                Stream.of(disabledRealm, realmModel));
        AccessRequest request = new AccessRequest(realDictionary, 1, new byte[16]);
        request.addAttribute("User-Name", USER);
        assertEquals(RadiusHelper.getRealm(session, request), realmModel);
    }

    private IAccountingSessionManager accountingStart() {
        AccountingRequest request = new AccountingRequest(realDictionary, 0, new byte[16]);
        request.addAttribute("realm-radius", realmModel.getName());
        request.addAttribute("User-Name", userModel.getUsername());
        request.addAttribute(ACCT_SESSION_ID, "new Session");
        request.addAttribute(ACCT_STATUS_TYPE, "Start");
        RadiusEndpoint endpoint = new RadiusEndpoint(new InetSocketAddress(0), "test");
        return new AccountingSessionManager(request, session, endpoint)
                .init().updateContext().manageSession();
    }

    private void verifyNoSessionWasCreated() {
        verify(userSessionProvider, never()).createUserSession(any(), any(), any(), any(),
                any(), any(), any(Boolean.class), any(), any(),
                any(UserSessionModel.SessionPersistenceState.class));
    }

    @Test
    public void accountingStartForADisabledRealmCreatesNoSession() {
        when(realmModel.isEnabled()).thenReturn(false);
        assertFalse(accountingStart().isValidSession());
        verifyNoSessionWasCreated();
    }

    @Test
    public void accountingStartForADisabledClientCreatesNoSession() {
        when(clientModel.isEnabled()).thenReturn(false);
        assertFalse(accountingStart().isValidSession());
        verifyNoSessionWasCreated();
    }

    @Test
    public void accountingStartForADisabledUserCreatesNoSession() {
        when(userModel.isEnabled()).thenReturn(false);
        assertFalse(accountingStart().isValidSession());
        verifyNoSessionWasCreated();
    }

    @Test
    public void accountingStartForAnUnknownUserCreatesNoSession() {
        when(userProvider.getUserByUsername(realmModel, USER)).thenReturn(null);
        when(userProvider.getUserByEmail(realmModel, USER)).thenReturn(null);
        assertFalse(accountingStart().isValidSession());
        verifyNoSessionWasCreated();
    }

    @Test
    public void accountingForAnUnusableRequestSendsNoDisconnect() {
        when(realmModel.isEnabled()).thenReturn(false);
        accountingStart().logout();
        verify(session, never()).getProvider(
                com.github.vzakharchenko.radius.providers.IRadiusCOAProvider.class);
    }
}
