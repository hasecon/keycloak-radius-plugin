package com.github.vzakharchenko.radius.radius.handlers.session;

import com.github.vzakharchenko.radius.mappers.IRadiusSessionPasswordManager;
import com.github.vzakharchenko.radius.mappers.RadiusSessionPasswordManager;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import org.testng.annotations.Test;

import static com.github.vzakharchenko.radius.mappers.RadiusSessionPasswordManager.RADIUS_SESSION_EXPIRATION;
import static com.github.vzakharchenko.radius.mappers.RadiusSessionPasswordManager.RADIUS_SESSION_PASSWORD;
import static com.github.vzakharchenko.radius.mappers.RadiusSessionPasswordManager.RADIUS_SESSION_PASSWORD_TYPE;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

public class RadiusSessionPasswordManagerTest extends AbstractRadiusTest {
    IRadiusSessionPasswordManager radiusSessionPasswordManager =
            RadiusSessionPasswordManager.getInstance();

    @Test
    public void testGetPassword() {
        String currentPassword = radiusSessionPasswordManager
                .getCurrentPassword(userSessionModel);
        assertEquals(currentPassword, "123");
    }

    @Test
    public void testGetExpirationPassword() {
        String currentPassword = radiusSessionPasswordManager
                .getCurrentPassword(userSessionModel);
        assertEquals(currentPassword, "123");
        when(userSessionModel.getNote(RADIUS_SESSION_EXPIRATION))
                .thenReturn("0");
        assertNull(radiusSessionPasswordManager.
                getCurrentPassword(userSessionModel));
    }

    @Test
    public void testGetExpirationPasswordNull() {
        String currentPassword = radiusSessionPasswordManager
                .getCurrentPassword(userSessionModel);
        assertEquals(currentPassword, "123");
        when(userSessionModel
                .getNote(RADIUS_SESSION_EXPIRATION)).thenReturn(null);
        assertNull(radiusSessionPasswordManager
                .getCurrentPassword(userSessionModel));
    }

    /** H9: the password does not outlive five minutes, however long the token lives. */
    @Test
    public void lifetimeIsCappedAtFiveMinutes() {
        when(userSessionModel.getNote(RADIUS_SESSION_PASSWORD)).thenReturn(null);
        org.keycloak.representations.IDToken token = new org.keycloak.representations.IDToken();
        token.exp(org.keycloak.common.util.Time.currentTimeSeconds() + 36_000);
        radiusSessionPasswordManager.password(userSessionModel, token, true);
        org.mockito.ArgumentCaptor<String> expiration =
                org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.verify(userSessionModel)
                .setNote(org.mockito.ArgumentMatchers.eq(RADIUS_SESSION_EXPIRATION),
                        expiration.capture());
        long left = Long.parseLong(expiration.getValue())
                - org.keycloak.common.util.Time.currentTimeSeconds();
        assertTrue(left > 0 && left <= 300, "lifetime in seconds: " + left);
    }

    @Test
    public void tokenWithoutExpirationStillGivesAShortLivedPassword() {
        when(userSessionModel.getNote(RADIUS_SESSION_PASSWORD)).thenReturn(null);
        radiusSessionPasswordManager.password(userSessionModel,
                new org.keycloak.representations.IDToken(), null);
        org.mockito.Mockito.verify(userSessionModel).setNote(
                org.mockito.ArgumentMatchers.eq(RADIUS_SESSION_PASSWORD_TYPE),
                org.mockito.ArgumentMatchers.eq("true"));
        org.mockito.Mockito.verify(userSessionModel).setNote(
                org.mockito.ArgumentMatchers.eq(RADIUS_SESSION_EXPIRATION),
                org.mockito.ArgumentMatchers.matches("\\d+"));
    }
}
