package com.github.vzakharchenko.radius.it;

import com.github.vzakharchenko.radius.it.support.RadiusIntegrationEnvironment;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.MessageAuth;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.Reply;
import com.github.vzakharchenko.radius.it.support.RadiusTestPacket;
import org.testng.annotations.Test;

import java.util.Arrays;
import java.util.List;

import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.*;
import static org.testng.Assert.*;

/**
 * K4, BlastRADIUS (CVE-2024-3596): Message-Authenticator is required on Access-Requests and is
 * the first attribute of every reply. Also the duplicate detection of RFC 5080.
 */
public class MessageAuthenticatorIT extends AbstractRadiusIT {

    private RadiusTestClient impatientClient() {
        return env().authClient().timeoutMillis(2_000);
    }

    @Test
    public void requestWithoutMessageAuthenticatorGetsNoAnswer() {
        RadiusTestClient client = impatientClient();
        assertNull(client.sendAccessRequest(client.papRequest(ALICE, ALICE_PASSWORD),
                MessageAuth.ABSENT), "an unsigned Access-Request must be dropped silently");
    }

    @Test
    public void requestWithWrongMessageAuthenticatorGetsNoAnswer() {
        RadiusTestClient client = impatientClient();
        assertNull(client.sendAccessRequest(client.papRequest(ALICE, ALICE_PASSWORD),
                MessageAuth.INVALID));
    }

    @Test
    public void requestSignedWithAnotherSecretGetsNoAnswer() {
        RadiusTestClient client = impatientClient().withSecret("another-secret-0123456789");
        assertNull(client.sendAccessRequest(client.papRequest(ALICE, ALICE_PASSWORD),
                MessageAuth.VALID));
    }

    private void assertSignedFirst(Reply reply) {
        assertNotNull(reply, "no reply from the RADIUS server");
        assertTrue(reply.authenticatorValid(), "Response Authenticator does not verify");
        assertEquals(reply.packet().indexOf(MESSAGE_AUTHENTICATOR), 0,
                "Message-Authenticator must be the first attribute: " + reply.packet());
        assertEquals(reply.messageAuthenticatorValid(), Boolean.TRUE,
                "Message-Authenticator of the reply does not verify");
    }

    @Test
    public void acceptCarriesMessageAuthenticatorFirst() {
        RadiusTestClient client = env().authClient();
        Reply reply = client.sendAccessRequest(client.papRequest(ALICE, ALICE_PASSWORD),
                MessageAuth.VALID);
        assertSignedFirst(reply);
        assertEquals(reply.code(), ACCESS_ACCEPT);
        assertNotNull(reply.packet().first(REPLY_MESSAGE), "other attributes must survive");
    }

    @Test
    public void rejectCarriesMessageAuthenticatorFirst() {
        RadiusTestClient client = env().authClient();
        Reply reply = client.sendAccessRequest(client.papRequest(ALICE, "wrong-password"),
                MessageAuth.VALID);
        assertSignedFirst(reply);
        assertEquals(reply.code(), ACCESS_REJECT);
    }

    /** radclient -b refuses a reply that does not pass its BlastRADIUS checks. */
    @Test
    public void radclientBlastRadiusCheckPasses() {
        String output = env().radclient(
                "User-Name=" + ALICE + ",User-Password=" + ALICE_PASSWORD, "-b");
        assertTrue(output.contains("Received Access-Accept"), output);
    }

    @Test
    public void statusServerIsAnswered() {
        String output = env().radclientAs("status", RadiusIntegrationEnvironment.RADCLIENT_SECRET,
                "Message-Authenticator=0x00", "-b");
        assertTrue(output.contains("Received Access-Accept"), output);
    }

    /** Long enough for the issue time in the Class attribute of a new login to differ. */
    private static final long PAUSE_MILLIS = 2_100;

    /**
     * RFC 5080 section 2.2.2: a retransmission gets the same reply and is not handled twice.
     * The copy leaves from the same socket two seconds later. A login that is handled again
     * gets a Class attribute with a later time (see the next test), so only the reply from the
     * duplicate cache is the same byte for byte.
     */
    @Test
    public void retransmissionGetsTheSameReply() {
        RadiusTestClient client = env().authClient();
        RadiusTestPacket request = client.papRequest(ALICE, ALICE_PASSWORD);
        byte[] wire = client.encodeAccessRequest(request, MessageAuth.VALID);
        List<Reply> replies = client.retransmit(wire, request.authenticator(), PAUSE_MILLIS);
        Reply first = replies.get(0);
        Reply second = replies.get(1);
        assertNotNull(first, "no reply to the request");
        assertNotNull(second, "no reply to the retransmission");
        assertEquals(first.code(), ACCESS_ACCEPT);
        assertEquals(second.packet().encode(), first.packet().encode(),
                "the retransmission was handled as a new request");
    }

    /**
     * The premise of the test above: the same bytes from another socket are a new request,
     * and a new login does not get the same reply.
     */
    @Test
    public void sameBytesFromAnotherPortAreANewRequest() throws InterruptedException {
        RadiusTestClient client = env().authClient();
        RadiusTestPacket request = client.papRequest(ALICE, ALICE_PASSWORD);
        byte[] wire = client.encodeAccessRequest(request, MessageAuth.VALID);
        Reply first = client.sendRaw(wire, request.authenticator());
        Thread.sleep(PAUSE_MILLIS);
        Reply second = client.sendRaw(wire, request.authenticator());
        assertNotNull(first);
        assertNotNull(second);
        assertEquals(second.code(), ACCESS_ACCEPT);
        assertFalse(Arrays.equals(second.packet().encode(), first.packet().encode()),
                "two separate logins got identical replies, so the retransmission test "
                        + "can no longer tell a cached reply from a new one");
    }
}
