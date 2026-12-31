package com.github.vzakharchenko.radius.radius.handlers.session;

import com.github.vzakharchenko.radius.radius.handlers.KeycloakSecretProvider;
import com.github.vzakharchenko.radius.models.RadiusServerSettings;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import com.github.vzakharchenko.radius.test.ModelBuilder;
import org.keycloak.credential.CredentialModel;
import org.keycloak.models.credential.OTPCredentialModel;
import org.keycloak.models.credential.WebAuthnCredentialModel;
import org.keycloak.services.managers.BruteForceProtector;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.net.InetSocketAddress;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

/**
 * K3: RADIUS logins take part in the brute force detection of the realm.
 */
public class LoginLockoutTest extends AbstractRadiusTest {

    private static final InetSocketAddress NAS = new InetSocketAddress("192.0.2.10", 40000);

    private AuthRequestInitialization initialization;
    private BruteForceProtector protector;

    @BeforeMethod
    public void beforeMethod() {
        initialization = new AuthRequestInitialization(new KeycloakSecretProvider());
        protector = getProvider(BruteForceProtector.class);
        when(userSessionProvider.getUserSessionsStream(realmModel, userModel))
                .thenAnswer(i -> Stream.empty());
    }

    private AuthSubject subject() {
        return new AuthSubject(REALM_RADIUS_ID, USER, CLIENT_ID, clientConnection);
    }

    private boolean init() {
        return initialization.init(NAS, USER, authProtocol, session);
    }

    @Test
    public void userThatIsNotLockedMayTry() {
        assertTrue(init());
    }

    @Test
    public void temporarilyLockedUserIsRefused() {
        when(protector.isTemporarilyDisabled(session, realmModel, userModel)).thenReturn(true);
        assertFalse(init());
    }

    @Test
    public void permanentlyLockedUserIsRefused() {
        when(protector.isPermanentlyLockedOut(session, realmModel, userModel)).thenReturn(true);
        assertFalse(init());
    }

    /**
     * Without brute force detection Keycloak neither counts failed RADIUS logins nor locks
     * the account, so a password could be guessed without limit. Such a realm is not served.
     */
    @Test
    public void realmWithoutBruteForceDetectionIsRefused() {
        when(realmModel.isBruteForceProtected()).thenReturn(false);
        assertFalse(init());
        assertNotNull(LoginAttempts.detectionGap(realmModel));
        assertTrue(LoginAttempts.detectionGap(realmModel)
                .contains("requireBruteForceDetection"));
        verifyNoInteractions(protector);
    }

    /** The administrator can take the risk, with "requireBruteForceDetection": false. */
    @Test
    public void realmWithoutBruteForceDetectionIsServedWhenTheConfigurationSaysSo() {
        RadiusServerSettings settings = ModelBuilder.createRadiusServerSettings();
        settings.setRequireBruteForceDetection(false);
        when(configuration.getRadiusSettings()).thenReturn(settings);
        when(realmModel.isBruteForceProtected()).thenReturn(false);
        when(protector.isTemporarilyDisabled(session, realmModel, userModel)).thenReturn(true);
        assertNull(LoginAttempts.detectionGap(realmModel));
        assertTrue(init());
        initialization.afterAuth(AuthOutcome.WRONG_CREDENTIALS, session, subject());
        verifyNoInteractions(protector);
    }

    @Test
    public void realmWithBruteForceDetectionHasNoGap() {
        assertNull(LoginAttempts.detectionGap(realmModel));
        assertTrue(ModelBuilder.createRadiusServerSettings().isRequireBruteForceDetection());
    }

    @Test
    public void wrongCredentialsCountAsAFailedLogin() {
        initialization.afterAuth(AuthOutcome.WRONG_CREDENTIALS, session, subject());
        verify(protector).failedLogin(eq(realmModel), eq(userModel), any(), isNull(),
                eq(Set.of("password")));
        verify(protector, never()).successfulLogin(any(), any(), any(), any(), any());
    }

    @Test
    public void acceptedLoginResetsTheCount() {
        initialization.afterAuth(AuthOutcome.ACCEPTED, session, subject());
        verify(protector).successfulLogin(eq(realmModel), eq(userModel), any(), isNull(),
                eq(Set.of("password")));
        verify(protector, never()).failedLogin(any(), any(), any(), any(), any());
    }

    /** A right password that a rule or the upstream server refuses is no guessing attempt. */
    @Test
    public void refusalWithRightCredentialsIsNotCounted() {
        initialization.afterAuth(AuthOutcome.REFUSED, session, subject());
        verify(protector, never()).failedLogin(any(), any(), any(), any(), any());
        verify(protector, never()).successfulLogin(any(), any(), any(), any(), any());
    }

    private void credentials(String type, boolean present) {
        when(subjectCredentialManager.getStoredCredentialsByTypeStream(type))
                .thenAnswer(i -> present ? Stream.of(new CredentialModel()) : Stream.empty());
    }

    /** RADIUS cannot ask for a security key; without OTP the password alone would do. */
    @Test
    public void securityKeyAsOnlySecondFactorIsRefused() {
        credentials(WebAuthnCredentialModel.TYPE_TWOFACTOR, true);
        credentials(OTPCredentialModel.TYPE, false);
        assertFalse(init());
    }

    @Test
    public void securityKeyNextToOtpIsFine() {
        credentials(WebAuthnCredentialModel.TYPE_TWOFACTOR, true);
        credentials(OTPCredentialModel.TYPE, true);
        assertTrue(init());
    }

    /** The outcome is recorded in a transaction of its own after an upstream answer. */
    @Test
    public void outcomeCanBeRecordedInAnotherSession() {
        // nothing but the identifiers of the subject connects this call to the login
        initialization.afterAuth(AuthOutcome.WRONG_CREDENTIALS, session,
                new AuthSubject(REALM_RADIUS_ID, USER, CLIENT_ID, clientConnection));
        verify(protector).failedLogin(eq(realmModel), eq(userModel), eq(clientConnection),
                isNull(), eq(Set.of("password")));
    }

    @Test
    public void requestWithoutAKnownUserRecordsNothing() {
        initialization.afterAuth(AuthOutcome.WRONG_CREDENTIALS, session, null);
        verifyNoInteractions(protector);
    }

    @Override
    protected List<? extends Object> resetMock() {
        return List.of();
    }
}
