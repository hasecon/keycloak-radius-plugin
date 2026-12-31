package com.github.vzakharchenko.radius.it;

import com.github.vzakharchenko.radius.it.support.RadiusIntegrationEnvironment;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.MessageAuth;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.Reply;
import org.testng.annotations.Test;

import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.*;
import static org.testng.Assert.*;

/**
 * H10: what a RADIUS client may do follows from its entry in radius.config. The test client
 * may use both realms; the FreeRADIUS container (radclient) has its own secret and is bound to
 * realm radius-it.
 */
public class NasClientIT extends AbstractRadiusIT {

    private static final String ZOE = "zoe@" + RadiusIntegrationEnvironment.REALM_2;
    private static final String ZOE_PASSWORD = "zoe-Password-1";

    private Reply login(String user, String password) {
        RadiusTestClient client = env().authClient();
        Reply reply = client.sendAccessRequest(client.papRequest(user, password),
                MessageAuth.VALID);
        assertNotNull(reply, "no reply from the RADIUS server");
        return reply;
    }

    @Test
    public void clientWithBothRealmsReachesTheSecondRealm() {
        assertEquals(login(ZOE, ZOE_PASSWORD).code(), ACCESS_ACCEPT);
    }

    @Test
    public void requestWithoutRealmGoesToTheFirstRealmOfTheClient() {
        // two realms have a RADIUS client; before 2.0 that made every such login fail
        assertEquals(login(ALICE, ALICE_PASSWORD).code(), ACCESS_ACCEPT);
        assertEquals(login("zoe", ZOE_PASSWORD).code(), ACCESS_REJECT);
    }

    @Test
    public void clientBoundToOneRealmCannotReachAnother() {
        String output = env().radclient("User-Name=" + ZOE + ",User-Password=" + ZOE_PASSWORD);
        assertTrue(output.contains("Received Access-Reject"), output);
        String own = env().radclient("User-Name=" + ALICE + ",User-Password=" + ALICE_PASSWORD);
        assertTrue(own.contains("Received Access-Accept"), own);
    }

    @Test
    public void secretOfAnotherClientDoesNotWork() {
        String output = env().radclientAs("auth", RadiusIntegrationEnvironment.SHARED_SECRET,
                "User-Name=" + ALICE + ",User-Password=" + ALICE_PASSWORD);
        assertFalse(output.contains("Received Access-"), output);
    }
}
