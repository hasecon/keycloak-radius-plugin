package com.github.vzakharchenko.radius.password;

import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import org.keycloak.common.util.Time;
import org.keycloak.credential.CredentialModel;
import org.keycloak.models.PasswordPolicy;
import org.keycloak.models.credential.PasswordCredentialModel;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class PasswordExpiryTest extends AbstractRadiusTest {

    private PasswordPolicy policy;

    @BeforeMethod
    public void beforeMethod() {
        policy = mock(PasswordPolicy.class);
        when(policy.getDaysToExpirePassword()).thenReturn(30);
        when(realmModel.getPasswordPolicy()).thenReturn(policy);
    }

    private static CredentialModel createdDaysAgo(Integer days) {
        CredentialModel credential = new CredentialModel();
        credential.setCreatedDate(days == null ? null
                : Time.currentTimeMillis() - TimeUnit.DAYS.toMillis(days));
        return credential;
    }

    @Test
    public void passwordWithinTheLimitIsNotExpired() {
        assertFalse(PasswordExpiry.isExpired(realmModel, createdDaysAgo(29)));
    }

    @Test
    public void passwordOlderThanTheLimitIsExpired() {
        assertTrue(PasswordExpiry.isExpired(realmModel, createdDaysAgo(31)));
    }

    @Test
    public void passwordOfUnknownAgeIsExpired() {
        assertTrue(PasswordExpiry.isExpired(realmModel, createdDaysAgo(null)));
    }

    @Test
    public void realmWithoutALimitNeverExpiresAPassword() {
        when(policy.getDaysToExpirePassword()).thenReturn(-1);
        assertFalse(PasswordExpiry.isExpired(realmModel, createdDaysAgo(4000)));
        assertFalse(PasswordExpiry.isExpired(realmModel, createdDaysAgo(null)));
    }

    @Test
    public void realmWithoutAPolicyNeverExpiresAPassword() {
        when(realmModel.getPasswordPolicy()).thenReturn(null);
        assertFalse(PasswordExpiry.isExpired(realmModel, createdDaysAgo(4000)));
        assertFalse(PasswordExpiry.isExpired(null, createdDaysAgo(4000)));
    }

    @Test
    public void noCredentialIsNotExpired() {
        assertFalse(PasswordExpiry.isExpired(realmModel, null));
    }

    @Test
    public void oldKeycloakPasswordIsExpired() {
        when(subjectCredentialManager
                .getStoredCredentialsByTypeStream(PasswordCredentialModel.TYPE))
                .thenAnswer(i -> Stream.of(createdDaysAgo(31)));
        assertTrue(PasswordExpiry.keycloakPasswordExpired(realmModel, userModel));
    }

    @Test
    public void recentKeycloakPasswordIsNotExpired() {
        when(subjectCredentialManager
                .getStoredCredentialsByTypeStream(PasswordCredentialModel.TYPE))
                .thenAnswer(i -> Stream.of(createdDaysAgo(1)));
        assertFalse(PasswordExpiry.keycloakPasswordExpired(realmModel, userModel));
    }

    @Test
    public void userWithoutAKeycloakPasswordIsNotExpired() {
        when(subjectCredentialManager
                .getStoredCredentialsByTypeStream(PasswordCredentialModel.TYPE))
                .thenAnswer(i -> Stream.empty());
        assertFalse(PasswordExpiry.keycloakPasswordExpired(realmModel, userModel));
    }
}
