package com.github.vzakharchenko.radius.radius.handlers.session;

import static org.testng.Assert.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyString;
import org.mockito.ArgumentCaptor;
import com.github.vzakharchenko.radius.radius.holder.IRadiusUserInfoGetter;
import com.github.vzakharchenko.radius.models.NasClient;
import java.util.concurrent.TimeUnit;
import org.keycloak.models.credential.PasswordCredentialModel;
import org.keycloak.models.PasswordPolicy;
import com.github.vzakharchenko.radius.password.RadiusCredentialModel;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import com.github.vzakharchenko.radius.test.ModelBuilder;
import org.keycloak.credential.CredentialModel;
import org.keycloak.models.RealmProvider;
import org.mockito.Mock;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.tinyradius.server.SecretProvider;

import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.mockito.Mockito.mock;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class AuthRequestInitializationTest extends AbstractRadiusTest {


    @Mock
    SecretProvider secretProvider;
    private AuthRequestInitialization authRequestInitialization;
    private InetSocketAddress inetSocketAddress;

    @BeforeMethod
    public void beforeMethod() {
        reset(secretProvider);
        when(secretProvider.getSharedSecret(any())).thenReturn("test");
        authRequestInitialization = new AuthRequestInitialization(secretProvider);
        inetSocketAddress = new InetSocketAddress(ModelBuilder.IP, 0);
    }


    @Test
    public void testgetRadiusPasswordsRealmNull() {
        when(authProtocol.getRealm()).thenReturn(null);
        assertFalse(authRequestInitialization
                .init(inetSocketAddress, USER, authProtocol, session));
    }

    @Test
    public void testgetRadiusPasswords() {
        when(userSessionProvider.getUserSessionsStream(realmModel, userModel))
                .thenAnswer(i -> Stream.empty());
        assertTrue(authRequestInitialization
                .init(inetSocketAddress, USER, authProtocol, session));
//        assertNotNull(radiusUserInfo);
//        assertEquals(radiusUserInfo.getUserModel(), userModel);
//        assertEquals(radiusUserInfo.getRealmModel(), realmModel);
//        assertEquals(radiusUserInfo.getPasswords().size(), 1);
//        assertEquals(radiusUserInfo.getPasswords().get(0), "secret");
    }

    /** H15: RADIUS cannot make the user choose a new password, so it refuses an old one. */
    @Test
    public void expiredKeycloakPasswordIsRefused() {
        PasswordPolicy policy = mock(PasswordPolicy.class);
        when(policy.getDaysToExpirePassword()).thenReturn(30);
        when(realmModel.getPasswordPolicy()).thenReturn(policy);
        CredentialModel old = new CredentialModel();
        old.setCreatedDate(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(31));
        when(subjectCredentialManager
                .getStoredCredentialsByTypeStream(PasswordCredentialModel.TYPE))
                .thenAnswer(i -> Stream.of(old));
        assertFalse(authRequestInitialization
                .init(inetSocketAddress, USER, authProtocol, session));
    }

    @Test
    public void recentKeycloakPasswordIsAccepted() {
        PasswordPolicy policy = mock(PasswordPolicy.class);
        when(policy.getDaysToExpirePassword()).thenReturn(30);
        when(realmModel.getPasswordPolicy()).thenReturn(policy);
        CredentialModel recent = new CredentialModel();
        recent.setCreatedDate(System.currentTimeMillis());
        when(subjectCredentialManager
                .getStoredCredentialsByTypeStream(PasswordCredentialModel.TYPE))
                .thenAnswer(i -> Stream.of(recent));
        assertTrue(authRequestInitialization
                .init(inetSocketAddress, USER, authProtocol, session));
    }

    @Test
    public void testgetRadiusSessionPasswords() {
        when(subjectCredentialManager
                .getStoredCredentialsByTypeStream(
                        RadiusCredentialModel.TYPE))
                .thenReturn(new ArrayList<CredentialModel>().stream());
        assertTrue(authRequestInitialization
                .init(inetSocketAddress, USER, authProtocol, session));

    }

    @Test
    public void testclientEmpty() {
        when(realmModel.getClientsStream()).thenAnswer(i -> Stream.empty());
        assertFalse(authRequestInitialization
                .init(inetSocketAddress, USER, authProtocol, session));

    }

    @Test
    public void testclientWithoutRadius() {
        when(clientModel.getProtocol()).thenReturn("test");
        assertFalse(authRequestInitialization
                .init(inetSocketAddress, USER, authProtocol, session));

    }

    @Test
    public void testgetRadiusPasswordsWithoutPassword() {
        when(userSessionProvider.getUserSessionsStream(realmModel, userModel))
                .thenAnswer(i -> Stream.empty());
        when(subjectCredentialManager
                .getStoredCredentialsByTypeStream(
                        RadiusCredentialModel.TYPE))
                .thenReturn(new ArrayList<CredentialModel>().stream());
        assertTrue(authRequestInitialization
                .init(inetSocketAddress, USER, authProtocol, session));
//        assertNotNull(radiusUserInfo);
//        assertEquals(radiusUserInfo.getUserModel(), userModel);
//        assertEquals(radiusUserInfo.getRealmModel(), realmModel);
//        assertEquals(radiusUserInfo.getPasswords().size(), 0);
    }


    @Test
    public void testgetRadiusPasswordsDisabledUser() {
        when(userModel.isEnabled()).thenReturn(false);
        assertFalse(authRequestInitialization
                .init(inetSocketAddress, USER, authProtocol, session));

    }

    @Test
    public void testgetRadiusPasswordsRealmDoesNotExists() {
        RealmProvider provider = getProvider(RealmProvider.class);
        when(provider.getRealm(REALM_RADIUS_ID)).thenReturn(null);
        when(authProtocol.getRealm()).thenReturn(null);
        assertFalse(authRequestInitialization
                .init(inetSocketAddress, USER, authProtocol, session));
    }

    @Test
    public void testgetRadiusPasswordsUserNameDoesNotExists() {
        when(userProvider.getUserByUsername(realmModel, USER)).thenReturn(null);
        testgetRadiusPasswords();
    }


    @Test
    public void testgetRadiusPasswordsUserDoesNotExists() {
        when(userProvider.getUserByUsername(realmModel, USER)).thenReturn(null);
        when(userProvider.getUserByEmail(realmModel, USER)).thenReturn(null);
        assertFalse(authRequestInitialization
                .init(inetSocketAddress, USER, authProtocol, session));

    }

    @Test
    public void testgetafterAuthSUCCESS() {
        when(userSessionProvider.getUserSessionsStream(realmModel, userModel))
                .thenAnswer(i -> Stream.empty());
        authRequestInitialization
                .afterAuth(AuthOutcome.ACCEPTED, session,
                        new AuthSubject(REALM_RADIUS_ID, USER, CLIENT_ID, clientConnection));
    }

    @Test
    public void testgetafterAuthReject() {
        when(userSessionProvider.getUserSessionsStream(realmModel, userModel))
                .thenAnswer(i -> Stream.empty());
        authRequestInitialization
                .afterAuth(AuthOutcome.WRONG_CREDENTIALS, session,
                        new AuthSubject(REALM_RADIUS_ID, USER, CLIENT_ID, clientConnection));
    }

    @Test
    public void testgetafterAuthEROOR() {
        when(userSessionProvider.getUserSessionsStream(realmModel, userModel))
                .thenAnswer(i -> Stream.empty());
        authRequestInitialization
                .afterAuth(AuthOutcome.REFUSED, session,
                        new AuthSubject(REALM_RADIUS_ID, USER, CLIENT_ID, clientConnection));
    }

    @Test
    public void testgetafterAuthRealmERROR() {
        RealmProvider realmProvider = getProvider(RealmProvider.class);
        when(realmProvider.getRealm(REALM_RADIUS_ID)).thenReturn(null);
        authRequestInitialization
                .afterAuth(AuthOutcome.REFUSED, session,
                        new AuthSubject(REALM_RADIUS_ID, USER, CLIENT_ID, clientConnection));
    }


    @Override
    protected List<? extends Object> resetMock() {
        return Arrays.asList();
    }

    private String secretOfTheRequest() {
        ArgumentCaptor<Object> stored = ArgumentCaptor.forClass(Object.class);
        verify(session, atLeastOnce()).setAttribute(anyString(), stored.capture());
        return stored.getAllValues().stream()
                .filter(IRadiusUserInfoGetter.class::isInstance)
                .map(value -> ((IRadiusUserInfoGetter) value).getRadiusUserInfo()
                        .getRadiusSecret())
                .findFirst().orElseThrow();
    }

    /**
     * The MPPE keys of MSCHAPv2 are encrypted with the secret of the transport the request
     * came over. For a device on TLS that is the secret of its own client entry, not that of
     * a UDP client that happens to have the same address (and not "none" without one).
     */
    @Test
    public void secretIsThatOfTheClientOfTheRequest() {
        when(session.getAttribute(anyString(), eq(NasClient.class)))
                .thenReturn(NasClient.builder("tls-device").secret("radsec").build());
        assertTrue(authRequestInitialization
                .init(inetSocketAddress, USER, authProtocol, session));
        assertEquals(secretOfTheRequest(), "radsec");
        verify(secretProvider, never()).getSharedSecret(any());
    }

    @Test
    public void secretIsLookedUpByAddressWithoutAClientOnTheSession() {
        assertTrue(authRequestInitialization
                .init(inetSocketAddress, USER, authProtocol, session));
        assertEquals(secretOfTheRequest(), "test");
    }
}
