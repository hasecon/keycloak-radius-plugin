package com.github.vzakharchenko.radius.it;

import com.github.vzakharchenko.radius.it.support.RadiusIntegrationEnvironment;
import com.github.vzakharchenko.radius.it.support.RadSecTestClient;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.MessageAuth;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.Reply;
import com.github.vzakharchenko.radius.it.support.RadiusTestPacket;
import org.testng.annotations.Test;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.ACCESS_ACCEPT;
import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.ACCESS_REJECT;
import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.ACCOUNTING_RESPONSE;
import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.MESSAGE_AUTHENTICATOR;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertTrue;

/**
 * RADIUS over TLS (RFC 6614) against the real Keycloak: only a device with a certificate of
 * the configured CA that radius.config lists is served (K5), and the byte stream is cut into
 * packets correctly (H12).
 */
public class RadSecIT extends AbstractRadiusIT {

    private static final int STATUS_SERVER = 12;
    private static final String DEVICE = "device";

    private static byte[] authenticatorOf(byte[] wire) {
        return Arrays.copyOfRange(wire, RadiusTestPacket.AUTHENTICATOR_OFFSET,
                RadiusTestPacket.AUTHENTICATOR_OFFSET + RadiusTestPacket.AUTHENTICATOR_LENGTH);
    }

    private static byte[] login(RadSecTestClient client, String user, String password) {
        return client.codec().encodeAccessRequest(client.codec().papRequest(user, password),
                MessageAuth.VALID);
    }

    private static byte[] statusServer(RadSecTestClient client, int identifier) {
        byte[] authenticator = new byte[RadiusTestPacket.AUTHENTICATOR_LENGTH];
        new SecureRandom().nextBytes(authenticator);
        return client.codec().encodeAccessRequest(
                new RadiusTestPacket(STATUS_SERVER, identifier).authenticator(authenticator),
                MessageAuth.VALID);
    }

    /** @return true if a device with this certificate gets no answer */
    private boolean refused(String identity) {
        try (RadSecTestClient client = env().radSecClient(identity)) {
            client.send(statusServer(client, 1));
            return client.receive() == null;
        } catch (IOException e) {
            // refused during the handshake
            return true;
        }
    }

    /** Connects as the listed device; waits for the connections of earlier tests to go. */
    private RadSecTestClient connect() throws IOException, InterruptedException {
        IOException refusal = null;
        for (int attempt = 0; attempt <= 20; attempt++) {
            RadSecTestClient client = null;
            try {
                client = env().radSecClient(DEVICE);
                byte[] probe = statusServer(client, 255);
                client.send(probe);
                if (client.receive(authenticatorOf(probe)) != null) {
                    return client;
                }
            } catch (IOException e) {
                // over the connection limit the server closes before the handshake; it counts
                // a connection of an earlier test until it has seen that one close
                refusal = e;
            }
            if (client != null) {
                client.close();
            }
            Thread.sleep(250);
        }
        throw new IOException("the listed device is not served over TLS", refusal);
    }

    @Test
    public void listedDeviceLogsInOverTls() throws Exception {
        try (RadSecTestClient client = connect()) {
            byte[] request = login(client, ALICE, ALICE_PASSWORD);
            client.send(request);
            Reply reply = client.receive(authenticatorOf(request));
            assertNotNull(reply, "no answer over TLS");
            assertEquals(reply.code(), ACCESS_ACCEPT);
            assertTrue(reply.authenticatorValid());
            assertEquals(reply.messageAuthenticatorValid(), Boolean.TRUE);
            assertEquals(reply.packet().indexOf(MESSAGE_AUTHENTICATOR), 0);
            assertTrue(Set.of("TLSv1.3", "TLSv1.2").contains(client.protocol()),
                    client.protocol());
            assertTrue(client.cipherSuite().contains("GCM")
                    || client.cipherSuite().contains("CHACHA20"), client.cipherSuite());
        }
    }

    @Test
    public void wrongPasswordIsRejectedOverTls() throws Exception {
        try (RadSecTestClient client = connect()) {
            byte[] request = login(client, ALICE, "not-the-password");
            client.send(request);
            Reply reply = client.receive(authenticatorOf(request));
            assertNotNull(reply);
            assertEquals(reply.code(), ACCESS_REJECT);
            assertEquals(reply.messageAuthenticatorValid(), Boolean.TRUE);
        }
    }

    /** K5: before 2.0 the listener served anybody who could open a TLS connection. */
    @Test
    public void deviceWithoutACertificateIsRefused() {
        assertTrue(refused(null));
    }

    @Test
    public void certificateOfAnUntrustedCaIsRefused() {
        assertTrue(refused("untrusted"));
    }

    /** K5: issued by the trusted CA is not enough; the device must be listed. */
    @Test
    public void certificateThatIsNotListedIsRefused() {
        assertTrue(refused("unlisted"));
    }

    /** H12: TCP is a stream; a packet can arrive in pieces and several can arrive at once. */
    @Test
    public void packetsInPiecesAndTogetherAreAllAnswered() throws Exception {
        try (RadSecTestClient client = connect()) {
            byte[] first = login(client, ALICE, ALICE_PASSWORD);
            client.send(Arrays.copyOfRange(first, 0, 3), Arrays.copyOfRange(first, 3, 30),
                    Arrays.copyOfRange(first, 30, first.length));
            Reply reply = client.receive(authenticatorOf(first));
            assertNotNull(reply, "a packet that arrived in three pieces was not answered");
            assertEquals(reply.code(), ACCESS_ACCEPT);

            byte[] second = login(client, ALICE, ALICE_PASSWORD);
            byte[] third = login(client, ALICE, "not-the-password");
            client.send(RadSecTestClient.together(second, third));
            List<Integer> codes = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                byte[] answer = client.receive();
                assertNotNull(answer, "two packets in one piece: answer " + (i + 1)
                        + " is missing");
                codes.add(answer[0] & 0xff);
            }
            assertEquals(Set.copyOf(codes), Set.of(ACCESS_ACCEPT, ACCESS_REJECT));
        }
    }

    /** The proof of a login over TLS starts a session; the same device ends it again. */
    @Test
    public void accountingOverTls() throws Exception {
        String realm = RadiusIntegrationEnvironment.REALM;
        try (RadSecTestClient client = connect()) {
            byte[] login = login(client, ALICE, ALICE_PASSWORD);
            client.send(login);
            Reply accept = client.receive(authenticatorOf(login));
            assertNotNull(accept, "no answer to the login over TLS");
            assertEquals(accept.code(), ACCESS_ACCEPT);
            String sessionId = "radsec-" + UUID.randomUUID();
            int before = env().admin().sessionCount(realm, ALICE);
            for (int statusType : new int[]{1, 2}) {
                RadiusTestPacket record = client.codec()
                        .accountingRequest(ALICE, statusType, sessionId);
                accept.packet().all(RadiusTestPacket.CLASS)
                        .forEach(proof -> record.add(RadiusTestPacket.CLASS, proof.value()));
                byte[] request = client.codec().encodeAccountingRequest(record);
                client.send(request);
                Reply reply = client.receive(authenticatorOf(request));
                assertNotNull(reply, "no answer to accounting record " + statusType);
                assertEquals(reply.code(), ACCOUNTING_RESPONSE);
                assertTrue(reply.authenticatorValid());
                assertEquals(env().admin().sessionCount(realm, ALICE),
                        statusType == 1 ? before + 1 : before);
            }
        }
    }

    /**
     * A session belongs to the device that started it. Another device, here the one that
     * connects over TLS, cannot end it by naming the user and the Acct-Session-Id.
     */
    @Test
    public void anotherDeviceCannotStopASession() throws Exception {
        String realm = RadiusIntegrationEnvironment.REALM;
        String sessionId = "udp-" + UUID.randomUUID();
        int before = env().admin().sessionCount(realm, ALICE);
        assertNotNull(env().accountingClient().sendAccountingRequest(accountingRecord(ALICE, 1,
                sessionId, classOfALogin(ALICE, ALICE_PASSWORD))));
        assertEquals(env().admin().sessionCount(realm, ALICE), before + 1);
        try (RadSecTestClient other = connect()) {
            byte[] stop = other.codec().encodeAccountingRequest(
                    other.codec().accountingRequest(ALICE, 2, sessionId));
            other.send(stop);
            assertNotNull(other.receive(authenticatorOf(stop)), "no answer to the Stop");
            assertEquals(env().admin().sessionCount(realm, ALICE), before + 1,
                    "a device ended the session of another device");
        } finally {
            env().accountingClient().sendAccountingRequest(
                    accountingRecord(ALICE, 2, sessionId, java.util.List.of()));
        }
        assertEquals(env().admin().sessionCount(realm, ALICE), before,
                "the device that started the session can end it");
    }

    /** The proof is bound to the device: a login over UDP proves nothing over TLS. */
    @Test
    public void loginThroughAnotherDeviceStartsNoSessionOverTls() throws Exception {
        String realm = RadiusIntegrationEnvironment.REALM;
        try (RadSecTestClient client = connect()) {
            int before = env().admin().sessionCount(realm, ALICE);
            byte[] request = client.codec().encodeAccountingRequest(accountingRecord(ALICE, 1,
                    "radsec-" + UUID.randomUUID(), classOfALogin(ALICE, ALICE_PASSWORD)));
            client.send(request);
            assertNotNull(client.receive(authenticatorOf(request)));
            assertEquals(env().admin().sessionCount(realm, ALICE), before);
        }
    }

    @Test
    public void malformedPacketEndsTheConnection() throws Exception {
        try (RadSecTestClient client = connect()) {
            byte[] request = login(client, ALICE, ALICE_PASSWORD);
            request[2] = 0;
            request[3] = 3;
            client.send(request);
            // no answer is not enough: a server that drops the packet and keeps the
            // connection is silent too
            assertTrue(client.closedByServer(4_000),
                    "the connection was still open after a malformed packet");
        }
    }

    @Test
    public void silentConnectionIsClosed() throws Exception {
        try (RadSecTestClient client = connect()) {
            assertTrue(client.closedByServer(12_000),
                    "an idle connection was still open after 12 seconds (limit: 5)");
        }
    }

    @Test
    public void numberOfConnectionsIsLimited() throws Exception {
        List<RadSecTestClient> open = new ArrayList<>();
        int served = 0;
        int refused = 0;
        try {
            open.add(connect());
            served++;
            for (int i = 0; i < 6; i++) {
                try {
                    RadSecTestClient client = env().radSecClient(DEVICE);
                    open.add(client);
                    byte[] probe = statusServer(client, i);
                    client.send(probe);
                    if (client.receive(authenticatorOf(probe)) == null) {
                        refused++;
                    } else {
                        served++;
                    }
                } catch (IOException e) {
                    refused++;
                }
            }
        } finally {
            open.forEach(RadSecTestClient::close);
        }
        assertTrue(served <= 4, served + " connections were served; the limit is 4");
        assertTrue(refused >= 3, "only " + refused + " of 7 connections were refused");
        connect().close();
    }

    /**
     * Devices and proxies put a Message-Authenticator in accounting records too. It is
     * computed over a zero authenticator; taking it for a forgery would close the connection
     * on every record.
     */
    @Test
    public void accountingWithMessageAuthenticatorOverTls() throws Exception {
        String realm = RadiusIntegrationEnvironment.REALM;
        try (RadSecTestClient client = connect()) {
            byte[] login = login(client, ALICE, ALICE_PASSWORD);
            client.send(login);
            Reply accept = client.receive(authenticatorOf(login));
            assertNotNull(accept, "no answer to the login over TLS");
            assertEquals(accept.code(), ACCESS_ACCEPT);
            String sessionId = "radsec-signed-" + UUID.randomUUID();
            int before = env().admin().sessionCount(realm, ALICE);
            for (int statusType : new int[]{1, 2}) {
                RadiusTestPacket record = client.codec()
                        .accountingRequest(ALICE, statusType, sessionId);
                accept.packet().all(RadiusTestPacket.CLASS)
                        .forEach(proof -> record.add(RadiusTestPacket.CLASS, proof.value()));
                byte[] request = client.codec().encodeSignedAccountingRequest(record);
                client.send(request);
                Reply reply = client.receive(authenticatorOf(request));
                assertNotNull(reply, "no answer to signed accounting record " + statusType);
                assertEquals(reply.code(), ACCOUNTING_RESPONSE);
                assertEquals(env().admin().sessionCount(realm, ALICE),
                        statusType == 1 ? before + 1 : before);
            }
        }
    }
}
