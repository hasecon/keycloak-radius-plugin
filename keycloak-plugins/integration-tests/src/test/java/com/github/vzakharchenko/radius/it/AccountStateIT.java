package com.github.vzakharchenko.radius.it;

import com.github.vzakharchenko.radius.it.support.RadiusIntegrationEnvironment;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.MessageAuth;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.Reply;
import org.testng.annotations.Test;

import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.ACCESS_ACCEPT;
import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.ACCESS_REJECT;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotNull;

/**
 * H1 and H6: what Keycloak refuses at a web login, RADIUS refuses too. A disabled realm, a
 * disabled RADIUS client and an account with a pending required action do not get in.
 */
public class AccountStateIT extends AbstractRadiusIT {

    private static final String REALM = RadiusIntegrationEnvironment.REALM;
    private static final String RADIUS_CLIENT = "radius-nas";

    private int login(String user, String password) {
        RadiusTestClient client = env().authClient();
        Reply reply = client.sendAccessRequest(client.papRequest(user, password),
                MessageAuth.VALID);
        assertNotNull(reply, "no reply from the RADIUS server");
        return reply.code();
    }

    @Test
    public void temporaryPasswordIsRejected() {
        assertEquals(login("judy", "judy-Password-1"), ACCESS_REJECT,
                "a temporary password must be changed at a web login first");
    }

    @Test
    public void pendingOtpSetupIsRejected() {
        assertEquals(login("karl", "karl-Password-1"), ACCESS_REJECT,
                "an account that still has to configure OTP must not get in with a password");
    }

    @Test
    public void disabledRadiusClientRejectsEveryone() {
        assertEquals(login(ALICE, ALICE_PASSWORD), ACCESS_ACCEPT);
        env().admin().setClientEnabled(REALM, RADIUS_CLIENT, false);
        try {
            assertEquals(login(ALICE, ALICE_PASSWORD), ACCESS_REJECT);
            assertEquals(login(ALICE + "@" + REALM, ALICE_PASSWORD), ACCESS_REJECT);
        } finally {
            env().admin().setClientEnabled(REALM, RADIUS_CLIENT, true);
        }
        assertEquals(login(ALICE, ALICE_PASSWORD), ACCESS_ACCEPT,
                "enabling the client again must restore access");
    }

    @Test
    public void disabledRealmRejectsEveryone() {
        assertEquals(login(ALICE, ALICE_PASSWORD), ACCESS_ACCEPT);
        env().admin().setRealmEnabled(REALM, false);
        try {
            assertEquals(login(ALICE, ALICE_PASSWORD), ACCESS_REJECT);
            assertEquals(login(ALICE + "@" + REALM, ALICE_PASSWORD), ACCESS_REJECT);
        } finally {
            env().admin().setRealmEnabled(REALM, true);
        }
        assertEquals(login(ALICE, ALICE_PASSWORD), ACCESS_ACCEPT,
                "enabling the realm again must restore access");
    }
}
