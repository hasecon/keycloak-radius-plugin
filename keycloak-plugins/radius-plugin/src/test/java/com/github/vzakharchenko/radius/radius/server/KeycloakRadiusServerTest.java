package com.github.vzakharchenko.radius.radius.server;

import com.github.vzakharchenko.radius.models.CidrRange;
import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.models.RadiusServerSettings;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import com.github.vzakharchenko.radius.test.ModelBuilder;
import org.testng.annotations.Test;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;

public class KeycloakRadiusServerTest extends AbstractRadiusTest {

    /** A server whose own threads are done with the mocks, see RadiusServerTestSupport. */
    private KeycloakRadiusServer started() {
        KeycloakRadiusServer server = new KeycloakRadiusServer(session);
        RadiusServerTestSupport.awaitStarted(server);
        return server;
    }

    @Test
    public void testServer() {
        KeycloakRadiusServer keycloakRadiusServer = started();
        try {
            keycloakRadiusServer.init(realmModel);
            assertNotNull(keycloakRadiusServer.getServer());
            keycloakRadiusServer.close();
        } finally {
            RadiusServerTestSupport.stop(keycloakRadiusServer);
        }
    }

    @Test
    public void testServerSkipStart() {
        RadiusServerSettings serverSettings = new RadiusServerSettings();
        serverSettings.setUseUdpRadius(false);
        when(configuration.getRadiusSettings()).thenReturn(serverSettings);
        KeycloakRadiusServer keycloakRadiusServer = new KeycloakRadiusServer(session);
        assertNull(keycloakRadiusServer.getServer());
    }

    @Test
    public void radiusPasswordActionIsOfferedWhenALegacyProtocolIsAllowed() {
        KeycloakRadiusServer keycloakRadiusServer = started();
        try {
            assertTrue(keycloakRadiusServer.init(realmModel));
            verify(realmModel).addRequiredActionProvider(any());
        } finally {
            RadiusServerTestSupport.stop(keycloakRadiusServer);
        }
    }

    @Test
    public void radiusPasswordActionIsNotOfferedForPapOnly() {
        KeycloakRadiusServer keycloakRadiusServer = started();
        try {
            RadiusServerSettings papOnly = ModelBuilder.createRadiusServerSettings();
            papOnly.setNasClients(List.of(NasClient.builder("pap-only")
                    .addresses(List.of(CidrRange.parse("192.0.2.9")))
                    .secret("pap-only-Secret-2345").build()));
            when(configuration.getRadiusSettings()).thenReturn(papOnly);
            assertFalse(keycloakRadiusServer.init(realmModel));
            verify(realmModel, never()).addRequiredActionProvider(any());
        } finally {
            RadiusServerTestSupport.stop(keycloakRadiusServer);
        }
    }

    @Override
    protected List<? extends Object> resetMock() {
        return null;
    }
}
