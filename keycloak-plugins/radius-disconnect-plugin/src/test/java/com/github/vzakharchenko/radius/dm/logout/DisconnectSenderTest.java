package com.github.vzakharchenko.radius.dm.logout;

import com.github.vzakharchenko.radius.dm.models.DMKeycloakEndModel;
import com.github.vzakharchenko.radius.dm.models.DisconnectMessageModel;
import com.github.vzakharchenko.radius.dm.test.AbstractJPATest;
import com.github.vzakharchenko.radius.models.CidrRange;
import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.radius.dictionary.DictionaryLoader;
import com.github.vzakharchenko.radius.test.ModelBuilder;
import org.mockito.ArgumentCaptor;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.tinyradius.packet.RadiusPacket;
import org.tinyradius.packet.RadiusPackets;

import java.net.InetSocketAddress;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;
import static org.tinyradius.packet.PacketType.DISCONNECT_ACK;
import static org.tinyradius.packet.PacketType.DISCONNECT_NAK;
import static org.tinyradius.packet.PacketType.DISCONNECT_REQUEST;

public class DisconnectSenderTest extends AbstractJPATest {

    private DisconnectSender sender;
    private final AtomicReference<RadiusPacket> sent = new AtomicReference<>();
    private final AtomicReference<InetSocketAddress> sentTo = new AtomicReference<>();
    private final AtomicReference<String> sentWith = new AtomicReference<>();
    private RadiusPacket answer;

    @BeforeMethod
    public void beforeMethods() {
        sender = new DisconnectSender(keycloakSessionFactory);
        DictionaryLoader.getInstance().setWritableDictionary(realDictionary);
        sent.set(null);
        sentTo.set(null);
        sentWith.set(null);
        answer = RadiusPackets.create(realDictionary, DISCONNECT_ACK, 1);
        sender.setClient((request, target, secret) -> {
            sent.set(request);
            sentTo.set(target);
            sentWith.set(secret);
            return answer;
        });
    }

    private static DisconnectMessageModel record() {
        DisconnectMessageModel dmm = new DisconnectMessageModel();
        dmm.setId("id");
        dmm.setRadiusSessionId("acct-session");
        dmm.setUserName(USER);
        dmm.setUserId(USER);
        dmm.setRealmId(REALM_RADIUS_ID);
        dmm.setClientId(CLIENT_ID);
        dmm.setAddress(ModelBuilder.IP);
        dmm.setNasClient("ip-client");
        dmm.setNasIp("203.0.113.9");
        dmm.setCallingStationId("aa-bb-cc-dd-ee-ff");
        dmm.setFramedIp("10.1.2.3");
        return dmm;
    }

    private DMKeycloakEndModel persistedEnd() {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(entityManager).persist(captor.capture());
        return (DMKeycloakEndModel) captor.getValue();
    }

    @Test
    public void requestGoesToTheSourceAddressWithTheSecretOfRadiusConfig() {
        DisconnectJob job = sender.prepare(session, record());
        assertNotNull(job);
        verify(entityManager, never()).persist(any());
        sender.execute(job);
        assertEquals(sentTo.get().getAddress().getHostAddress(), ModelBuilder.IP);
        assertEquals(sentTo.get().getPort(), 1700);
        assertEquals(sentWith.get(), ModelBuilder.IP_SECRET);
        assertEquals(sent.get().getType(), DISCONNECT_REQUEST);
        assertEquals(sent.get().getAttributeValue("Acct-Session-Id"), "acct-session");
        assertEquals(sent.get().getAttributeValue("Calling-Station-Id"), "aa-bb-cc-dd-ee-ff");
    }

    /** H16: what the device says about itself is an attribute, never the destination. */
    @Test
    public void nasIpAddressIsNeverTheDestination() {
        sender.execute(sender.prepare(session, record()));
        assertEquals(sentTo.get().getAddress().getHostAddress(), ModelBuilder.IP);
        assertEquals(sent.get().getAttributeValue("NAS-IP-Address"), "203.0.113.9");
    }

    @Test
    public void configuredCoaAddressWins() {
        NasClient nas = NasClient.builder("ip-client")
                .addresses(List.of(CidrRange.parse(ModelBuilder.IP)))
                .secret(ModelBuilder.IP_SECRET).coaAddress("198.51.100.4").build();
        assertEquals(DisconnectSender.target(record(), nas).getAddress().getHostAddress(),
                "198.51.100.4");
    }

    @Test
    public void sessionFromBefore20IsMatchedByItsAddress() {
        DisconnectMessageModel dmm = record();
        dmm.setNasClient(null);
        assertEquals(DisconnectSender.nasClient(dmm).getName(), "ip-client");
    }

    @Test
    public void deviceThatIsNoLongerConfiguredIsNotContacted() {
        DisconnectMessageModel dmm = record();
        dmm.setNasClient("removed-from-the-configuration");
        assertNull(sender.prepare(session, dmm));
        assertEquals(persistedEnd().getAttempts().intValue(), 1);
        assertNull(sent.get());
    }

    @Test
    public void recordWithoutAUsableAddressIsNotContacted() {
        DisconnectMessageModel dmm = record();
        dmm.setAddress("not-an-address");
        assertNull(sender.prepare(session, dmm));
        dmm.setNasClient(null);
        assertNull(DisconnectSender.nasClient(dmm));
    }

    @Test
    public void acknowledgedDisconnectEndsTheSession() {
        sender.execute(sender.prepare(session, record()));
        DMKeycloakEndModel end = persistedEnd();
        assertEquals(end.getEndStatus(), "ACK");
        assertNotNull(end.getEndDate());
    }

    @Test
    public void refusedDisconnectIsRecordedWithItsCause() {
        answer = RadiusPackets.create(realDictionary, DISCONNECT_NAK, 1);
        answer.addAttribute("Error-Cause", "503");
        sender.execute(sender.prepare(session, record()));
        DMKeycloakEndModel end = persistedEnd();
        assertEquals(end.getEndStatus(), "NAK");
        assertNotNull(end.getEndMessage());
    }

    @Test
    public void silentDeviceCountsAsAnAttempt() {
        answer = null;
        sender.execute(sender.prepare(session, record()));
        DMKeycloakEndModel end = persistedEnd();
        assertEquals(end.getAttempts().intValue(), 1);
        assertNull(end.getEndDate());
    }

    @Test
    public void failingNetworkCountsAsAnAttempt() {
        sender.setClient((request, target, secret) -> {
            throw new IllegalStateException("network is down");
        });
        sender.execute(sender.prepare(session, record()));
        assertEquals(persistedEnd().getAttempts().intValue(), 1);
    }
}
