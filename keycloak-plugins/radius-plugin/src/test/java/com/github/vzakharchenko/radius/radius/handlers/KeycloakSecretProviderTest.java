package com.github.vzakharchenko.radius.radius.handlers;

import com.github.vzakharchenko.radius.models.RadiusServerSettings;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import com.github.vzakharchenko.radius.test.ModelBuilder;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.net.InetSocketAddress;
import java.util.Arrays;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNull;

public class KeycloakSecretProviderTest extends AbstractRadiusTest {

    private KeycloakSecretProvider keycloakSecretProvider;

    @BeforeMethod
    public void beforeMethod() {
        keycloakSecretProvider = new KeycloakSecretProvider();
    }

    @Test
    public void theMostSpecificClientWins() {
        assertEquals(keycloakSecretProvider.getSharedSecret(
                new InetSocketAddress(ModelBuilder.IP, 0)), ModelBuilder.IP_SECRET);
    }

    @Test
    public void otherAddressesFallBackToTheWiderRange() {
        assertEquals(keycloakSecretProvider.getSharedSecret(
                new InetSocketAddress("111.111.111.111", 0)), ModelBuilder.SHARED);
    }

    /** H10: a peer that is not configured has no secret at all. */
    @Test
    public void unknownPeerHasNoSecret() {
        RadiusServerSettings settings = ModelBuilder.createRadiusServerSettings();
        settings.setNasClients(List.of(ModelBuilder.ipClient()));
        when(configuration.getRadiusSettings()).thenReturn(settings);
        assertNull(keycloakSecretProvider.getSharedSecret(
                new InetSocketAddress("111.111.111.111", 0)));
        assertNull(KeycloakSecretProvider.findClient(
                new InetSocketAddress("111.111.111.111", 0)));
    }

    @Test
    public void unresolvedAddressHasNoSecret() {
        assertNull(keycloakSecretProvider.getSharedSecret(
                InetSocketAddress.createUnresolved("not-existing-hostname.", 0)));
        assertNull(keycloakSecretProvider.getSharedSecret(null));
    }

    @Override
    protected List<? extends Object> resetMock() {
        return Arrays.asList();
    }
}
