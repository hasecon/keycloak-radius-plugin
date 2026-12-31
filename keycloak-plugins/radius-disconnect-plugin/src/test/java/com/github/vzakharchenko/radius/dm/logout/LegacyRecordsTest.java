package com.github.vzakharchenko.radius.dm.logout;

import com.github.vzakharchenko.radius.dm.logout.LegacyRecords.Device;
import com.github.vzakharchenko.radius.dm.models.DisconnectMessageModel;
import com.github.vzakharchenko.radius.dm.test.AbstractJPATest;
import com.github.vzakharchenko.radius.models.CidrRange;
import com.github.vzakharchenko.radius.test.ModelBuilder;
import org.testng.annotations.Test;

import java.net.InetAddress;
import java.net.UnknownHostException;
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

    private static InetAddress[] addresses(String... values) {
        return Arrays.stream(values).map(CidrRange::address).toArray(InetAddress[]::new);
    }

    /** The name is only used when it leads to an address radius.config names for a client. */
    @Test
    public void nameIsMatchedWithTheAddressesOfTheConfiguredClients() {
        Device device = LegacyRecords.lookUp(NAME, name -> {
            assertEquals(name, NAME);
            return addresses("10.9.9.9", ModelBuilder.IP);
        });
        assertEquals(device, new Device(ModelBuilder.IP, "ip-client"));
    }

    /**
     * Whoever controls the DNS answer could otherwise point the name at any host inside a
     * configured range, and that host would get the Disconnect-Request of the session.
     */
    @Test
    public void addressThatOnlyLiesInARangeOfAClientIsNotUsed() {
        assertNotNull(ModelBuilder.createRadiusServerSettings()
                .findNasClient(CidrRange.address("10.9.9.9")), "covered by the range client");
        assertNull(LegacyRecords.lookUp(NAME, name -> addresses("10.9.9.9", "2001:db8::1")));
    }

    @Test
    public void nameThatDnsDoesNotKnowIsNotUsed() {
        assertNull(LegacyRecords.lookUp(NAME, name -> {
            throw new UnknownHostException(name);
        }));
        assertNull(LegacyRecords.lookUp(NAME, name -> new InetAddress[0]));
    }

    /** The whole path, without a name server: the records of an unknown name stay as they are. */
    @Test
    public void recordsOfAnUnknownNameAreLeftAlone() {
        DisconnectMessageModel known = record("known", NAME);
        DisconnectMessageModel unknown = record("unknown", "radius-device.invalid");
        when(typedQuery.getResultList()).thenReturn(Arrays.asList(known, unknown));

        int converted = LegacyRecords.convert(keycloakSessionFactory,
                name -> LegacyRecords.lookUp(name, asked -> {
                    if (NAME.equals(asked)) {
                        return addresses(ModelBuilder.IP);
                    }
                    throw new UnknownHostException(asked);
                }));

        assertEquals(converted, 1);
        assertEquals(known.getAddress(), ModelBuilder.IP);
        assertEquals(known.getNasClient(), "ip-client");
        assertEquals(unknown.getAddress(), "radius-device.invalid");
        assertNull(unknown.getNasClient());
    }
}
