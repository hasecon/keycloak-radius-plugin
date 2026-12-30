package com.github.vzakharchenko.radius.it;

import com.github.vzakharchenko.radius.it.support.RadiusTestClient;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.MessageAuth;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.Reply;
import org.testng.annotations.Test;

import java.util.UUID;

import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.*;
import static org.testng.Assert.*;

/**
 * Users with the role "proxied" must be accepted by Keycloak and by the upstream RADIUS server
 * (a real FreeRADIUS).
 */
public class ProxyIT extends AbstractRadiusIT {

    private Reply login(String user) {
        // the upstream client retries three times, three seconds apart
        RadiusTestClient client = env().authClient().timeoutMillis(30_000);
        Reply reply = client.sendAccessRequest(
                client.papRequest(user, user + "-Password-1"), MessageAuth.VALID);
        assertNotNull(reply, "no reply from the RADIUS server");
        assertTrue(reply.authenticatorValid(), "Response Authenticator does not verify");
        return reply;
    }

    @Test
    public void acceptedByBothIsAccepted() {
        Reply reply = login("carol");
        assertEquals(reply.code(), ACCESS_ACCEPT);
        assertNotNull(reply.packet().first(REPLY_MESSAGE), "attributes of the upstream answer");
        assertEquals(reply.packet().first(REPLY_MESSAGE).text(), "from upstream");
    }

    @Test
    public void rejectedByTheUpstreamServerIsRejected() {
        // Keycloak knows dave and his password, the upstream server does not
        assertEquals(login("dave").code(), ACCESS_REJECT);
    }

    @Test
    public void unreachableUpstreamServerIsRejected() {
        assertEquals(login("erin").code(), ACCESS_REJECT);
    }

    /** 4.10: a role may name an upstream of radius.config, it cannot bring its own. */
    @Test
    public void addressAndSecretInARoleAreNoLongerUsed() {
        assertEquals(login("liam").code(), ACCESS_REJECT,
                "a role that still holds an address must not be skipped silently");
    }

    @Test
    public void upstreamThatRadiusConfigDoesNotKnowIsRejected() {
        assertEquals(login("mona").code(), ACCESS_REJECT);
    }

    @Test
    public void accountingOfAProxiedUserIsConfirmedByTheUpstreamServer() {
        RadiusTestClient client = env().accountingClient().timeoutMillis(30_000);
        Reply reply = client.sendAccountingRequest(client.accountingRequest("carol", 1,
                UUID.randomUUID().toString()));
        assertNotNull(reply, "the upstream server confirmed, so the device gets its answer");
        assertEquals(reply.code(), ACCOUNTING_RESPONSE);
    }

    @Test
    public void accountingIsNotAcknowledgedWhenTheUpstreamServerIsSilent() {
        RadiusTestClient client = env().accountingClient().timeoutMillis(12_000);
        assertNull(client.sendAccountingRequest(client.accountingRequest("erin", 1,
                UUID.randomUUID().toString())),
                "without the confirmation of the upstream server the device must keep trying");
    }
}
