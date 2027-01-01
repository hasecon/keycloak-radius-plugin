package com.github.vzakharchenko.radius;

import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import org.testng.annotations.Test;
import org.tinyradius.packet.AccessRequest;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNull;

public class RadiusRealmResolverTest extends AbstractRadiusTest {

    private AccessRequest request(String userName) {
        AccessRequest request = new AccessRequest(realDictionary, 1, new byte[16]);
        request.setUserName(userName);
        return request;
    }

    private void clientWithRealms(String... realms) {
        when(session.getAttribute(anyString(), eq(NasClient.class)))
                .thenReturn(NasClient.builder("device").secret("secret-0123456789")
                        .realms(List.of(realms)).build());
    }

    @Test
    public void firstRealmOfTheClientIsItsDefault() {
        clientWithRealms(REALM_RADIUS_NAME, "other");
        assertEquals(RadiusRealmResolver.resolve(session, request(USER), List.of()),
                realmModel);
    }

    /**
     * Realm names are compared as Keycloak compares them. A name that only differs in case is
     * another realm: it is not allowed by the list, and it is not found as the default.
     */
    @Test
    public void realmNamesAreCaseSensitive() {
        clientWithRealms(REALM_RADIUS_NAME.toUpperCase());
        assertNull(RadiusRealmResolver.resolve(session, request(USER), List.of()),
                "the default realm does not exist in that spelling");
        assertNull(RadiusRealmResolver.resolve(session,
                request(USER + '@' + REALM_RADIUS_NAME), List.of()),
                "the realm exists, but the client is not bound to it");
    }

    @Test
    public void realmOfTheUserNameMustBeAllowedForTheClient() {
        clientWithRealms("other");
        assertNull(RadiusRealmResolver.resolve(session,
                request(USER + '@' + REALM_RADIUS_NAME), List.of()));
        clientWithRealms("other", REALM_RADIUS_NAME);
        assertEquals(RadiusRealmResolver.resolve(session,
                request(USER + '@' + REALM_RADIUS_NAME), List.of()), realmModel);
    }

    /**
     * A database refuses a value with a NUL character, with an error. A realm name that holds
     * one is no realm: the request goes to the default realm of the client, as with any
     * other realm that does not exist.
     */
    @Test
    public void aRealmNameWithANulCharacterIsNotLookedUp() {
        clientWithRealms(REALM_RADIUS_NAME);
        assertEquals(RadiusRealmResolver.resolve(session, request(USER + "@rea\0lm"),
                List.of()), realmModel);
        verify(realmProvider, never()).getRealmByName("rea\0lm");
    }
}
