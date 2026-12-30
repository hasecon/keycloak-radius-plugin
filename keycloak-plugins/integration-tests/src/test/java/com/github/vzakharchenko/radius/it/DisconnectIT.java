package com.github.vzakharchenko.radius.it;

import com.github.vzakharchenko.radius.it.support.KeycloakAdmin;
import com.github.vzakharchenko.radius.it.support.RadiusIntegrationEnvironment;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.testng.annotations.Test;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

/**
 * Disconnect-Message (RFC 5176): when the Keycloak session of a RADIUS session is gone, the
 * device is told to end the session. FreeRADIUS plays the device: it sends the accounting
 * records and listens on port 3799.
 */
public class DisconnectIT extends AbstractRadiusIT {

    private static final String REALM = RadiusIntegrationEnvironment.REALM;

    private static final String FRANK = "frank";

    private String accounting(String statusType, String sessionId) {
        return accounting(ALICE, statusType, sessionId, "");
    }

    private String accounting(String user, String statusType, String sessionId,
                              String classOfALogin) {
        return env().radclientAs("acct", RadiusIntegrationEnvironment.RADCLIENT_SECRET,
                "User-Name=" + user + ",Acct-Status-Type=" + statusType + ",Acct-Session-Id="
                        + sessionId + ",NAS-Identifier=freeradius-as-nas" + classOfALogin);
    }

    /**
     * FreeRADIUS logs in as the device and keeps the Class attribute of the Access-Accept
     * for its accounting records, as a device does.
     *
     * @return the attribute in the notation of radclient, with a leading comma
     */
    private String radclientLoginClass(String user, String password) {
        String output = env().radclient("User-Name=" + user + ",User-Password=" + password);
        assertTrue(output.contains("Received Access-Accept"), output);
        Matcher proof = Pattern.compile("Class = (0x[0-9a-fA-F]+)").matcher(output);
        assertTrue(proof.find(), "the Access-Accept carries no Class attribute: " + output);
        return ",Class=" + proof.group(1);
    }

    private static final String REMOVED = "ended RADIUS sessions from the record";
    private static final String CHECK_FAILED = "the check of RADIUS sessions failed";

    private int inKeycloakLog(String text) {
        String log = env().keycloakLogs();
        int count = 0;
        for (int at = log.indexOf(text); at >= 0; at = log.indexOf(text, at + 1)) {
            count++;
        }
        return count;
    }

    /** @return true once the Keycloak log has the text more often than the given number */
    private boolean awaitMoreInKeycloakLog(String text, int already, int seconds)
            throws InterruptedException {
        for (int i = 0; i < seconds && inKeycloakLog(text) <= already; i++) {
            Thread.sleep(1000);
        }
        return inKeycloakLog(text) > already;
    }

    /** The part of the FreeRADIUS log that belongs to the Disconnect-Request of a session. */
    private String disconnectRequestFor(String sessionId) {
        String log = env().upstreamLogs();
        int session = log.indexOf("Acct-Session-Id = \"" + sessionId + "\"",
                Math.max(0, log.indexOf("Received Disconnect-Request")));
        while (session >= 0) {
            int start = log.lastIndexOf("Received ", session);
            if (log.startsWith("Received Disconnect-Request", start)) {
                int end = log.indexOf("Finished request", session);
                // without that line FreeRADIUS is still writing the block: look again later
                return end < 0 ? null : log.substring(start, end);
            }
            session = log.indexOf("Acct-Session-Id = \"" + sessionId + "\"", session + 1);
        }
        return null;
    }

    private String awaitDisconnectRequest(String sessionId) throws InterruptedException {
        return awaitDisconnectRequest(sessionId, 15);
    }

    private String awaitDisconnectRequest(String sessionId, int seconds)
            throws InterruptedException {
        String request = disconnectRequestFor(sessionId);
        for (int i = 0; i < seconds * 10 && request == null; i++) {
            Thread.sleep(100);
            request = disconnectRequestFor(sessionId);
        }
        return request;
    }

    @Test
    public void deviceIsToldToDisconnectWhenTheKeycloakSessionIsGone() throws Exception {
        String sessionId = "dm-" + UUID.randomUUID();
        String start = accounting(ALICE, "Start", sessionId,
                radclientLoginClass(ALICE, ALICE_PASSWORD));
        assertTrue(start.contains("Received Accounting-Response"), start);

        KeycloakAdmin admin = env().admin();
        admin.post("/realms/" + REALM + "/users/" + admin.userId(REALM, ALICE) + "/logout",
                JsonNodeFactory.instance.objectNode(), 204);

        String interim = accounting("Interim-Update", sessionId);
        assertTrue(interim.contains("Received Accounting-Response"), interim);

        String request = awaitDisconnectRequest(sessionId);
        assertTrue(request != null, "FreeRADIUS never received a Disconnect-Request for "
                + sessionId);
        assertTrue(request.contains("Message-Authenticator"),
                "the Disconnect-Request must be signed with Message-Authenticator: " + request);
        assertTrue(request.contains("Sent Disconnect-ACK"),
                "FreeRADIUS must have accepted the request: " + request);
    }

    /**
     * Without any further word from the device: the check that runs once a minute finds the
     * session whose Keycloak session is gone, and later removes ended sessions from the
     * record ("coa.retention" is one second in this environment).
     */
    @Test
    public void minutelyCheckDisconnectsAndCleansUp() throws Exception {
        String sessionId = "sweep-" + UUID.randomUUID();
        int failuresBefore = inKeycloakLog(CHECK_FAILED);
        String start = accounting(FRANK, "Start", sessionId,
                radclientLoginClass(FRANK, "frank-Password-1"));
        assertTrue(start.contains("Received Accounting-Response"), start);

        KeycloakAdmin admin = env().admin();
        admin.post("/realms/" + REALM + "/users/" + admin.userId(REALM, FRANK) + "/logout",
                JsonNodeFactory.instance.objectNode(), 204);

        String request = awaitDisconnectRequest(sessionId, 90);
        assertTrue(request != null, "the minutely check never sent a Disconnect-Request for "
                + sessionId);
        assertTrue(request.contains("Sent Disconnect-ACK"), request);

        // The check that sent this request also removed what earlier tests left behind, but not
        // this session: it ended less than the retention of one second ago. After a pause the
        // next removal in the log can therefore only be this session.
        Thread.sleep(3_000);
        int removalsBefore = inKeycloakLog(REMOVED);
        assertTrue(awaitMoreInKeycloakLog(REMOVED, removalsBefore, 90),
                "the ended session was never removed from the record");
        assertEquals(inKeycloakLog(CHECK_FAILED), failuresBefore,
                "the minutely check reported a failure; see the Keycloak log");
    }
}
