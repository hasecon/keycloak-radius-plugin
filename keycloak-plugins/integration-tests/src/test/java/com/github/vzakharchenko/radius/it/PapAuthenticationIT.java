package com.github.vzakharchenko.radius.it;

import com.github.vzakharchenko.radius.it.support.RadiusTestClient;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.MessageAuth;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.Reply;
import com.github.vzakharchenko.radius.it.support.RadiusTestPacket;
import org.testng.annotations.Test;

import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.*;
import static org.testng.Assert.*;

public class PapAuthenticationIT extends AbstractRadiusIT {

    private Reply login(String user, String password) {
        RadiusTestClient client = env().authClient();
        Reply reply = client.sendAccessRequest(client.papRequest(user, password),
                MessageAuth.VALID);
        assertNotNull(reply, "no reply from the RADIUS server");
        assertTrue(reply.authenticatorValid(), "Response Authenticator does not verify");
        return reply;
    }

    @Test
    public void correctPasswordIsAccepted() {
        Reply reply = login(ALICE, ALICE_PASSWORD);
        assertEquals(reply.code(), ACCESS_ACCEPT);
    }

    @Test
    public void acceptCarriesTheGroupAttribute() {
        Reply reply = login(ALICE, ALICE_PASSWORD);
        RadiusTestPacket.Attribute replyMessage = reply.packet().first(REPLY_MESSAGE);
        assertNotNull(replyMessage, "Reply-Message from group 'staff' is missing: "
                + reply.packet());
        assertEquals(replyMessage.text(), "staff member");
    }

    /**
     * A RADIUS password that version 1.x stored readable keeps working after the upgrade:
     * at its first use, and again once that use has stored it encrypted (the test
     * configuration has a key).
     */
    @Test
    public void radiusPasswordStoredBy1xKeepsWorking() {
        String user = "rita";
        assertEquals(login(user, "rita-Radius-Password-1").code(), ACCESS_ACCEPT,
                "first use, read as 1.x stored it");
        assertEquals(login(user, "rita-Radius-Password-1").code(), ACCESS_ACCEPT,
                "second use, read back from its encrypted form");
        assertEquals(login(user, "rita-Radius-Password-2").code(), ACCESS_REJECT);
        assertEquals(login(user, "rita-Password-1").code(), ACCESS_ACCEPT,
                "the Keycloak password of the account");
    }

    @Test
    public void wrongPasswordIsRejected() {
        assertEquals(login(ALICE, "not-the-password").code(), ACCESS_REJECT);
    }

    @Test
    public void unknownUserIsRejected() {
        assertEquals(login("nobody", "whatever-Password-1").code(), ACCESS_REJECT);
    }

    @Test
    public void disabledUserIsRejected() {
        assertEquals(login(BOB_DISABLED, BOB_PASSWORD).code(), ACCESS_REJECT);
    }

    @Test
    public void rejectCarriesNoAuthorizationAttributes() {
        Reply reply = login(ALICE, "not-the-password");
        assertNull(reply.packet().first(REPLY_MESSAGE),
                "a reject must not leak the reply attributes of the account");
    }

    @Test
    public void realmSuffixSelectsTheRealm() {
        assertEquals(login(ALICE + "@radius-it", ALICE_PASSWORD).code(), ACCESS_ACCEPT);
    }
}
