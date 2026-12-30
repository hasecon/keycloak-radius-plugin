package com.github.vzakharchenko.radius.dm.logout;

import com.github.vzakharchenko.radius.dm.logout.LegacyRecords.Device;
import com.github.vzakharchenko.radius.dm.models.DisconnectMessageModel;
import com.github.vzakharchenko.radius.dm.test.AbstractJPATest;
import com.github.vzakharchenko.radius.test.ModelBuilder;
import org.testng.annotations.Test;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;

public class LegacyRecordsTest extends AbstractJPATest {

    private static final String NAME = "nas1.example.org";

    private DisconnectMessageModel record(String id, String address) {
        DisconnectMessageModel dmm = new DisconnectMessageModel();
        dmm.setId(id);
        dmm.setAddress(address);
        when(entityManager.find(DisconnectMessageModel.class, id)).thenReturn(dmm);
        return dmm;
    }

    /**
     * Version 1.x stored the reverse DNS name of the device. Without the address, the Stop
     * of the device would be taken for one of another device, and the session could not be
     * disconnected.
     */
    @Test
    public void recordWithANameGetsTheAddressAndTheClient() {
        DisconnectMessageModel first = record("first", NAME);
        DisconnectMessageModel second = record("second", NAME);
        DisconnectMessageModel byAddress = record("by-address", "10.0.0.5");
        DisconnectMessageModel gone = record("gone", "gone.example.org");
        DisconnectMessageModel empty = record("empty", null);
        when(typedQuery.getResultList())
                .thenReturn(Arrays.asList(first, second, byAddress, gone, empty));
        AtomicInteger lookups = new AtomicInteger();

        int converted = LegacyRecords.convert(keycloakSessionFactory, name -> {
            lookups.incrementAndGet();
            return NAME.equals(name) ? new Device(ModelBuilder.IP, "ip-client") : null;
        });

        assertEquals(converted, 2);
        assertEquals(first.getAddress(), ModelBuilder.IP);
        assertEquals(first.getNasClient(), "ip-client");
        assertEquals(second.getAddress(), ModelBuilder.IP);
        assertEquals(byAddress.getAddress(), "10.0.0.5");
        assertNull(byAddress.getNasClient());
        assertEquals(gone.getAddress(), "gone.example.org");
        assertNull(gone.getNasClient());
        assertEquals(lookups.get(), 2, "one lookup per name");
    }

    @Test
    public void nothingIsWrittenWhenThereIsNothingToConvert() {
        DisconnectMessageModel byAddress = record("a", "10.0.0.5");
        when(typedQuery.getResultList()).thenReturn(Arrays.asList(byAddress));
        assertEquals(LegacyRecords.convert(keycloakSessionFactory, name -> null), 0);
        verify(entityManager, never()).find(eq(DisconnectMessageModel.class), any());
    }

    /** The name is only used when it leads to a client of radius.config. */
    @Test
    public void nameIsLookedUpAndMatchedWithTheConfiguredClients() {
        DisconnectMessageModel local = record("local", "localhost");
        DisconnectMessageModel unknown = record("unknown", "radius-device.invalid");
        when(typedQuery.getResultList()).thenReturn(Arrays.asList(local, unknown));

        assertEquals(LegacyRecords.convert(keycloakSessionFactory), 1);
        assertNotNull(local.getNasClient());
        assertNotNull(ModelBuilder.createRadiusServerSettings()
                .findNasClient(local.getNasClient()));
        assertEquals(unknown.getAddress(), "radius-device.invalid");
        assertNull(unknown.getNasClient());
    }
}
