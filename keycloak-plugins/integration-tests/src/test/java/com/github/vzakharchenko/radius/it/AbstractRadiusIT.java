package com.github.vzakharchenko.radius.it;

import com.github.vzakharchenko.radius.it.support.RadiusIntegrationEnvironment;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.MessageAuth;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.Reply;
import com.github.vzakharchenko.radius.it.support.RadiusTestPacket;
import org.testng.annotations.AfterSuite;
import org.testng.annotations.BeforeSuite;

import java.util.List;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotNull;

public abstract class AbstractRadiusIT {

    protected static final String ALICE = "alice";
    protected static final String ALICE_PASSWORD = "alice-Password-1";
    protected static final String BOB_DISABLED = "bob";
    protected static final String BOB_PASSWORD = "bob-Password-1";

    @BeforeSuite(alwaysRun = true)
    public void startEnvironment() {
        RadiusIntegrationEnvironment.get();
    }

    @AfterSuite(alwaysRun = true)
    public void stopEnvironment() {
        RadiusIntegrationEnvironment.shutdown();
    }

    protected RadiusIntegrationEnvironment env() {
        return RadiusIntegrationEnvironment.get();
    }

    /**
     * Logs in over RADIUS as the test device and returns the Class attributes of the
     * Access-Accept. A device sends them back, unchanged, in its accounting records
     * (RFC 2865, 5.25); the server only starts a session for an Accounting Start with them.
     */
    protected List<byte[]> classOfALogin(String user, String password) {
        RadiusTestClient client = env().authClient();
        Reply reply = client.sendAccessRequest(client.papRequest(user, password),
                MessageAuth.VALID);
        assertNotNull(reply, "no answer to the login of " + user);
        assertEquals(reply.code(), RadiusTestPacket.ACCESS_ACCEPT, "login of " + user);
        return reply.packet().all(RadiusTestPacket.CLASS).stream()
                .map(RadiusTestPacket.Attribute::value).toList();
    }

    /** An Accounting-Request of the test device, with the Class attributes of a login. */
    protected RadiusTestPacket accountingRecord(String user, int statusType, String sessionId,
                                                List<byte[]> classOfALogin) {
        RadiusTestPacket record = env().accountingClient()
                .accountingRequest(user, statusType, sessionId);
        classOfALogin.forEach(value -> record.add(RadiusTestPacket.CLASS, value));
        return record;
    }
}
