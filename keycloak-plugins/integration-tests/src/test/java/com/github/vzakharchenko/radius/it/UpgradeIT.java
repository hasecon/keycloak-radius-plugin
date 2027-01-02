package com.github.vzakharchenko.radius.it;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.vzakharchenko.radius.it.support.FreeRadiusLog;
import com.github.vzakharchenko.radius.it.support.KeycloakAdmin;
import com.github.vzakharchenko.radius.it.support.UpgradeEnvironment;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertTrue;

/**
 * The upgrade from 1.x: this build is started on a database that 1.x has used (see
 * resources/upgrade/README.txt), and the operator then does what UPGRADING.md tells. The
 * tests run in the order of their priority: they follow one database through the upgrade.
 *
 * <p>What a user and a device could do with 1.x is named in each test; the README of the
 * database lists what they did.
 */
public class UpgradeIT {

    private static final String REALM = UpgradeEnvironment.REALM;
    private static final String TEST_USER = "testUser";
    private static final String RADIUS_PASSWORD = "testUser-Radius-Password-1";
    private static final String ACCEPT = "Received Access-Accept";
    private static final String REJECT = "Received Access-Reject";
    private static final String ACCOUNTING_RESPONSE = "Received Accounting-Response";
    /** The sessions 1.x recorded: two that were still open and one the device had stopped. */
    private static final String TO_DISCONNECT = "1x-disconnect";
    private static final String TO_STOP = "1x-stop";
    private static final String ENDED = "1x-ended";
    /** The role of acceptUser and rejectUser names this address in its rule. */
    private static final String NAS_OF_THE_RULE = "192.168.88.1";
    /** The check of all sessions runs once a minute, the first time a minute after the start. */
    private static final int MINUTELY_CHECK_SECONDS = 150;

    private UpgradeEnvironment env;

    @BeforeClass
    public void startThisBuildOnTheDatabaseOf1x() {
        env = new UpgradeEnvironment();
    }

    @AfterClass(alwaysRun = true)
    public void stopAndCheckTheLog() {
        if (env != null) {
            env.close();
        }
    }

    private String login(String user, String password, String nasAddress) {
        return env.radclient("auth", "User-Name=" + user + ",User-Password=" + password
                + ",NAS-IP-Address=" + nasAddress);
    }

    private String login(String user, String password) {
        return login(user, password, "10.1.2.3");
    }

    private String accounting(String statusType, String sessionId, String more) {
        return env.radclient("acct", "User-Name=" + TEST_USER + ",Acct-Status-Type="
                + statusType + ",Acct-Session-Id=" + sessionId + more);
    }

    private static void assertAnswer(String output, String expected, String what) {
        assertTrue(output.contains(expected), what + ": expected \"" + expected
                + "\", radclient said: " + output);
    }

    /** @return true once the query gives the expected answer */
    private boolean await(String query, String expected, int seconds)
            throws InterruptedException {
        long end = System.nanoTime() + seconds * 1_000_000_000L;
        while (!expected.equals(env.sql(query)) && System.nanoTime() < end) {
            Thread.sleep(500);
        }
        return expected.equals(env.sql(query));
    }

    private static String ofSession(String columns, String table, String sessionId) {
        return "select " + columns + " from " + table + " t join radius_dm_session s"
                + " on s.session_id = t.session_id where s.radius_session_id = '" + sessionId
                + "'";
    }

    /**
     * Keycloak started, so the changes of 2.0 to the table of the disconnect plugin went
     * through on a table that 1.x made: no secret, wider columns, no foreign keys into the
     * tables of Keycloak, the indexes.
     */
    @Test(priority = 1)
    public void tableOfTheDisconnectPluginIsMigrated() {
        String columns = "from information_schema.columns where table_name = "
                + "'radius_dm_session' and column_name ";
        assertEquals(env.sql("select count(*) " + columns + "= 'secret'"), "0",
                "the shared secret of 1.x must be gone from the table");
        assertEquals(env.sql("select string_agg(column_name || '=' || character_maximum_length,"
                        + " ',' order by column_name) " + columns + "in ('radius_session_id',"
                        + " 'calling_station_id', 'called_station_id', 'nas_port',"
                        + " 'nas_port_type', 'framed_ip_address', 'user_id', 'nas_client')"),
                "called_station_id=255,calling_station_id=255,framed_ip_address=64,"
                        + "nas_client=255,nas_port=64,nas_port_type=64,radius_session_id=255,"
                        + "user_id=255");
        assertEquals(env.sql("select is_nullable " + columns + "= 'user_id'"), "NO");
        assertEquals(env.sql("select count(*) from information_schema.table_constraints where"
                + " table_name = 'radius_dm_session' and constraint_type = 'FOREIGN KEY'"), "0");
        assertEquals(env.sql("select string_agg(indexname, ',' order by indexname) from"
                        + " pg_indexes where tablename = 'radius_dm_session' and indexname"
                        + " like 'idx_radius_dm_%'"),
                "idx_radius_dm_created,idx_radius_dm_realm_station,idx_radius_dm_realm_user");
    }

    /** The changes of 1.x are not made again, and Keycloak has upgraded its own tables. */
    @Test(priority = 1)
    public void changeLogOf1xIsContinued() {
        String log = "from databasechangelog_radius_dm ";
        assertEquals(env.sql("select string_agg(id, ',' order by orderexecuted) " + log),
                "dm-1.0.1,dm-1.0.1_2,dm-1.0.1_3,dm-1.0.1_4,dm-1.0.1_5,dm-1.0.1_6,dm-1.0.1_7,"
                        + "dm-1.3.3,dm-2.0.0,dm-2.0.0-user-id");
        assertEquals(env.sql("select count(*) " + log + "where id like 'dm-1.%' and"
                        + " dateexecuted < (select min(dateexecuted) - interval '1 minute' "
                        + log + "where id like 'dm-2.%')"), "8",
                "a change of 1.x was run a second time");
        assertEquals(env.sql("select count(distinct version) from migration_model"), "3",
                "Keycloak 25.0.6, 26.5.4 and the Keycloak of this build");
    }

    /** What 1.x knew of its sessions is still there, but for the secret. */
    @Test(priority = 2)
    public void sessionsOf1xAreKept() {
        String row = "|testUser|7|Wireless-802.11|10.1.2.3|10.77.0.9|AA-BB-CC-DD-EE-01|"
                + "11-22-33-44-55-66:office";
        assertEquals(env.sql("select radius_session_id, user_name, nas_port, nas_port_type,"
                        + " nas_ip_address, framed_ip_address, calling_station_id,"
                        + " called_station_id from radius_dm_session order by 1"),
                TO_DISCONNECT + row + "\n" + ENDED + row + "\n" + TO_STOP + row);
        assertEquals(env.sql(ofSession("end_cause", "radius_dm_client_end_session", ENDED)),
                "User-Request");
    }

    /**
     * The example realm of 1.x has no brute force detection. Such a realm is not served until
     * the operator switches it on (UPGRADING.md, "Logins that are now rejected").
     */
    @Test(priority = 3)
    public void realmIsServedOnceBruteForceDetectionIsOn() {
        assertAnswer(login(TEST_USER, RADIUS_PASSWORD), REJECT,
                "realm without brute force detection");
        env.admin().setBruteForceProtected(REALM, true);
        assertAnswer(login(TEST_USER, RADIUS_PASSWORD), ACCEPT, "the same login afterwards");
    }

    /**
     * testUser set a RADIUS password with 1.x, which stored it readable. It keeps working,
     * and so does the Keycloak password. No device allows CHAP or MSCHAPv2 here and there
     * is no key, so the stored value is left as it is.
     */
    @Test(priority = 4)
    public void passwordsOf1xKeepWorking() {
        assertAnswer(login(TEST_USER, RADIUS_PASSWORD), ACCEPT, "RADIUS password of 1.x");
        assertAnswer(login(TEST_USER, "testUser-Password-1"), ACCEPT, "Keycloak password");
        assertAnswer(login(TEST_USER, "testUser-Radius-Password-2"), REJECT, "wrong password");
        assertEquals(env.sql("select secret_data from credential where type ="
                        + " 'radius-password'"),
                "{\"password\":\"" + RADIUS_PASSWORD + "\"}",
                "without a key nothing is rewritten (UPGRADING.md)");
    }

    private void removeRequiredActions(String user) {
        KeycloakAdmin admin = env.admin();
        String path = "/realms/" + REALM + "/users/" + admin.userId(REALM, user);
        ObjectNode body = (ObjectNode) admin.get(path);
        body.putArray("requiredActions");
        admin.put(path, body);
    }

    /**
     * The example realm gave every user the required action "Update Radius Password". With
     * 1.x a user who never did it could log in over RADIUS; now a pending action blocks the
     * login until the operator removes it (UPGRADING.md). After that the rules on the roles
     * of 1.x decide as they did: ACCEPT_ only from the address it names, REJECT_ not from it.
     */
    @Test(priority = 5)
    public void usersWithThePendingActionOf1xLogInOnceItIsRemoved() {
        assertAnswer(login("acceptUser", "acceptUser-Password-1", NAS_OF_THE_RULE), REJECT,
                "pending required action");
        removeRequiredActions("acceptUser");
        removeRequiredActions("rejectUser");

        assertAnswer(login("acceptUser", "acceptUser-Password-1", NAS_OF_THE_RULE), ACCEPT,
                "ACCEPT_NAS-IP-Address, from that address");
        assertAnswer(login("acceptUser", "acceptUser-Password-1"), REJECT,
                "ACCEPT_NAS-IP-Address, from another address");
        assertAnswer(login("rejectUser", "rejectUser-Password-1", NAS_OF_THE_RULE), REJECT,
                "REJECT_NAS-IP-Address, from that address");
        assertAnswer(login("rejectUser", "rejectUser-Password-1"), ACCEPT,
                "REJECT_NAS-IP-Address, from another address");
    }

    /**
     * A session that starts now is recorded in the migrated table, with the client and the
     * address of its device, and with values that did not fit the columns of 1.x.
     */
    @Test(priority = 6)
    public void newSessionIsRecordedInTheMigratedTable() {
        String output = login(TEST_USER, RADIUS_PASSWORD);
        assertAnswer(output, ACCEPT, "login before the session");
        Matcher proof = Pattern.compile("Class = (0x[0-9a-fA-F]+)").matcher(output);
        assertTrue(proof.find(), "the Access-Accept carries no Class attribute: " + output);
        String station = "AA-BB-CC-DD-EE-02:a-name-of-a-network-that-is-longer-than-1x-took";
        String sessionId = "2x-0123456789-0123456789-0123456789-0123456789";

        assertAnswer(accounting("Start", sessionId, ",Calling-Station-Id=" + station
                + ",Class=" + proof.group(1)), ACCOUNTING_RESPONSE, "Start");
        assertEquals(env.sql("select nas_client, remote_address, calling_station_id from"
                        + " radius_dm_session where radius_session_id = '" + sessionId + "'"),
                UpgradeEnvironment.DEVICE + "|" + env.deviceAddress() + "|" + station);
        assertAnswer(accounting("Stop", sessionId, ""), ACCOUNTING_RESPONSE, "Stop");
        assertEquals(env.sql(ofSession("count(*)", "radius_dm_client_end_session", sessionId)),
                "1", "the Stop of the device closes the session");
    }

    /**
     * 1.x recorded the device under its DNS name. The first check after the upgrade finds
     * that the name is the client of radius.config, and since the Keycloak session of 1.x is
     * gone, the device is told to end the session: signed with the secret radius.config has
     * for it now, not with the secret 1.x stored.
     */
    @Test(priority = 7)
    public void sessionThatBeganUnder1xIsDisconnected() throws InterruptedException {
        String request = FreeRadiusLog.awaitDisconnectRequest(env::deviceLogs, TO_DISCONNECT,
                MINUTELY_CHECK_SECONDS);
        assertNotNull(request, "the device never received a Disconnect-Request for "
                + TO_DISCONNECT);
        assertTrue(request.contains("Message-Authenticator"), request);
        assertTrue(request.contains("Sent Disconnect-ACK"),
                "the device must have accepted the request: " + request);

        assertEquals(env.sql("select remote_address, nas_client from radius_dm_session where"
                        + " radius_session_id = '" + TO_DISCONNECT + "'"),
                env.deviceAddress() + "|" + UpgradeEnvironment.DEVICE);
        assertTrue(await(ofSession("end_status", "radius_dm_keycloak_end_session",
                TO_DISCONNECT), "ACK", 30), "the answer of the device was not recorded");
    }

    /**
     * The device reports the end of the other session of 1.x, as a device does after a
     * Disconnect-Request. The record now has the address of the device, so the Stop is taken
     * for what it is and not for a report of another device.
     */
    @Test(priority = 8)
    public void deviceStopsASessionThatBeganUnder1x() throws InterruptedException {
        assertNotNull(FreeRadiusLog.awaitDisconnectRequest(env::deviceLogs, TO_STOP, 30),
                "the device never received a Disconnect-Request for " + TO_STOP);
        assertAnswer(accounting("Stop", TO_STOP, ",Acct-Terminate-Cause=Admin-Reset"),
                ACCOUNTING_RESPONSE, "Stop of a session of 1.x");
        assertTrue(await(ofSession("end_cause", "radius_dm_client_end_session", TO_STOP),
                "Admin-Reset", 10), "the Stop of the device was not recorded");
    }

    /** The session that ended under 1.x is past the retention: the check removes it. */
    @Test(priority = 9)
    public void sessionThatEndedUnder1xIsRemoved() throws InterruptedException {
        assertTrue(await("select count(*) from radius_dm_session where radius_session_id = '"
                + ENDED + "'", "0", 30), "the ended session of 1.x is still recorded");
        assertEquals(env.sql("select count(*) from radius_dm_client_end_session e where not"
                        + " exists (select 1 from radius_dm_session s where s.session_id ="
                        + " e.session_id)"), "0",
                "the end of a removed session must be removed with it");
    }
}
