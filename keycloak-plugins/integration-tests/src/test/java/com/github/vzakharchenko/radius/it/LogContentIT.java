package com.github.vzakharchenko.radius.it;

import com.github.vzakharchenko.radius.it.support.ContainerLogCheck;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.MessageAuth;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.Reply;
import com.github.vzakharchenko.radius.it.support.RadiusTestPacket;
import org.testng.annotations.Test;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertTrue;

/**
 * What a device sends ends up in the log: user names, session ids, station ids. Whoever sends
 * the packet chooses them, so a line break in one of them must not become a line of the log.
 * The check of the whole log after the run ({@link ContainerLogCheck}) looks for the same
 * records again, and for passwords and secrets.
 */
public class LogContentIT extends AbstractRadiusIT {

    private static final String TIME_OF_THE_FORGERY = "2026-01-01 00:00:00,000";
    /** A complete record in the format of Keycloak, as an attacker would write it. */
    private static final String FORGED_RECORD = TIME_OF_THE_FORGERY + " ERROR ["
            + ContainerLogCheck.FORGED_LOGGER + "] (main) forged by a test";
    private static final int ACCT_START = 1;
    private static final long LOG_WAIT_MILLIS = 15_000;

    @Test
    public void lineBreakInAUserNameForgesNoRecord() throws InterruptedException {
        RadiusTestClient client = env().authClient();
        Reply reply = client.sendAccessRequest(client.papRequest(
                "mallory-login\r\n" + FORGED_RECORD, "mallory-Password-1"), MessageAuth.VALID);

        assertNotNull(reply, "no answer");
        assertEquals(reply.code(), RadiusTestPacket.ACCESS_REJECT);
        assertNoForgedRecord(logWith("mallory-login"));
    }

    @Test
    public void lineBreaksInTheAttributesOfALoginForgeNoRecord() throws InterruptedException {
        RadiusTestClient client = env().authClient();
        RadiusTestPacket request = client.papRequest("mallory-attributes", "mallory-Password-1")
                .add(RadiusTestPacket.CALLED_STATION_ID, "station\n" + FORGED_RECORD)
                .add(RadiusTestPacket.NAS_IDENTIFIER, "nas\r\n" + FORGED_RECORD);

        assertNotNull(client.sendAccessRequest(request, MessageAuth.VALID), "no answer");
        assertNoForgedRecord(logWith("mallory-attributes"));
    }

    @Test
    public void lineBreaksInAnAccountingRecordForgeNoRecord() throws InterruptedException {
        RadiusTestClient client = env().accountingClient().timeoutMillis(1000);
        RadiusTestPacket record = client.accountingRequest("mallory-accounting\n"
                + FORGED_RECORD, ACCT_START, "session\n" + FORGED_RECORD);

        // an unknown user: the record is not acknowledged, but it is logged
        client.sendAccountingRequest(record);
        assertNoForgedRecord(logWith("mallory-accounting"));
    }

    /** Waits until Keycloak wrote about the request: it writes its log in the background. */
    private String logWith(String marker) throws InterruptedException {
        long end = System.currentTimeMillis() + LOG_WAIT_MILLIS;
        String log = env().keycloakLogs();
        while (!log.contains(marker) && System.currentTimeMillis() < end) {
            Thread.sleep(200);
            log = env().keycloakLogs();
        }
        assertTrue(log.contains(marker), "the log says nothing about " + marker);
        return log;
    }

    private static void assertNoForgedRecord(String log) {
        // lines(): a carriage return alone starts a new line on many terminals too
        assertFalse(log.lines().anyMatch(line -> line.startsWith(TIME_OF_THE_FORGERY)),
                "a line of the log starts with what the packet brought");
    }
}
