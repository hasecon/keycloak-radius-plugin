package com.github.vzakharchenko.radius.it;

import com.github.vzakharchenko.radius.it.support.RadiusTestPacket;
import java.util.Arrays;
import com.github.vzakharchenko.radius.it.support.KeycloakAdmin;
import com.github.vzakharchenko.radius.it.support.RadiusIntegrationEnvironment;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.Reply;
import org.testng.annotations.Test;

import java.util.List;
import java.util.UUID;

import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.ACCOUNTING_RESPONSE;
import static org.testng.Assert.*;

public class AccountingIT extends AbstractRadiusIT {

    private static final int START = 1;
    private static final int STOP = 2;

    private Reply account(int statusType, String sessionId) {
        return account(ALICE, statusType, sessionId);
    }

    private Reply account(String user, int statusType, String sessionId) {
        return account(user, statusType, sessionId, List.of());
    }

    private Reply account(String user, int statusType, String sessionId,
                          List<byte[]> classOfALogin) {
        Reply reply = env().accountingClient().sendAccountingRequest(
                accountingRecord(user, statusType, sessionId, classOfALogin));
        assertNotNull(reply, "no Accounting-Response");
        assertEquals(reply.code(), ACCOUNTING_RESPONSE);
        assertTrue(reply.authenticatorValid(), "Response Authenticator does not verify");
        return reply;
    }

    @Test
    public void startCreatesAndStopRemovesTheKeycloakSession() {
        String realm = RadiusIntegrationEnvironment.REALM;
        String sessionId = UUID.randomUUID().toString();
        int before = env().admin().sessionCount(realm, ALICE);

        account(ALICE, START, sessionId, classOfALogin(ALICE, ALICE_PASSWORD));
        assertEquals(env().admin().sessionCount(realm, ALICE), before + 1,
                "Accounting Start should create one Keycloak user session");

        account(STOP, sessionId);
        assertEquals(env().admin().sessionCount(realm, ALICE), before,
                "Accounting Stop should remove the session again");
    }

    /** The Access-Accept carries exactly one Class attribute: the proof of the login. */
    @Test
    public void accessAcceptCarriesTheProofOfTheLogin() {
        List<byte[]> first = classOfALogin(ALICE, ALICE_PASSWORD);
        assertEquals(first.size(), 1);
        assertEquals(first.getFirst().length, 36);
        assertFalse(Arrays.equals(first.getFirst(),
                classOfALogin(ALICE, ALICE_PASSWORD).getFirst()), "every login has its own");
    }

    /**
     * One login, one session. A device that keeps the Class attribute of one Access-Accept
     * cannot start a second session with it, under another Acct-Session-Id.
     */
    @Test
    public void proofOfOneLoginStartsOneSession() {
        String realm = RadiusIntegrationEnvironment.REALM;
        String first = UUID.randomUUID().toString();
        String second = UUID.randomUUID().toString();
        int before = env().admin().sessionCount(realm, ALICE);
        List<byte[]> proof = classOfALogin(ALICE, ALICE_PASSWORD);
        try {
            account(ALICE, START, first, proof);
            assertEquals(env().admin().sessionCount(realm, ALICE), before + 1);

            account(ALICE, START, second, proof);
            assertEquals(env().admin().sessionCount(realm, ALICE), before + 1,
                    "the proof of one login started a second session");

            // the device repeats the Start of the session it has: nothing changes
            account(ALICE, START, first, proof);
            assertEquals(env().admin().sessionCount(realm, ALICE), before + 1);
        } finally {
            account(STOP, first);
            account(STOP, second);
        }
        assertEquals(env().admin().sessionCount(realm, ALICE), before);
    }

    /** A device cannot create a session for a user who did not log in through it. */
    @Test
    public void startWithoutALoginCreatesNoSession() {
        String realm = RadiusIntegrationEnvironment.REALM;
        int before = env().admin().sessionCount(realm, ALICE);
        account(START, UUID.randomUUID().toString());
        assertEquals(env().admin().sessionCount(realm, ALICE), before,
                "an Accounting Start without the Class of an Access-Accept made a session");
    }

    @Test
    public void startWithTheLoginOfAnotherUserCreatesNoSession() {
        String realm = RadiusIntegrationEnvironment.REALM;
        int before = env().admin().sessionCount(realm, ALICE);
        account(ALICE, START, UUID.randomUUID().toString(),
                classOfALogin("frank", "frank-Password-1"));
        assertEquals(env().admin().sessionCount(realm, ALICE), before,
                "the login of frank made a session for alice");
    }

    @Test
    public void startWithAChangedProofCreatesNoSession() {
        String realm = RadiusIntegrationEnvironment.REALM;
        int before = env().admin().sessionCount(realm, ALICE);
        byte[] proof = classOfALogin(ALICE, ALICE_PASSWORD).getFirst().clone();
        proof[proof.length - 1] ^= 1;
        account(ALICE, START, UUID.randomUUID().toString(), List.of(proof));
        assertEquals(env().admin().sessionCount(realm, ALICE), before);
    }

    /** H16: a session id longer than a UUID (many devices send more) must be accounted. */
    @Test
    public void longAcctSessionIdIsAccounted() {
        String realm = RadiusIntegrationEnvironment.REALM;
        String sessionId = "wlan0-" + UUID.randomUUID() + "-" + UUID.randomUUID() + "-ssid-"
                + "guest-network-of-the-main-building";
        int before = env().admin().sessionCount(realm, ALICE);
        account(ALICE, START, sessionId, classOfALogin(ALICE, ALICE_PASSWORD));
        assertEquals(env().admin().sessionCount(realm, ALICE), before + 1);
        account(STOP, sessionId);
        assertEquals(env().admin().sessionCount(realm, ALICE), before);
    }

    @Test
    public void startForADisabledUserCreatesNoSession() {
        String realm = RadiusIntegrationEnvironment.REALM;
        KeycloakAdmin admin = env().admin();
        // The Start must be one that would otherwise create a session: it carries the proof
        // of a login that the account made while it was still enabled.
        admin.setUserEnabled(realm, BOB_DISABLED, true);
        try {
            List<byte[]> proof = classOfALogin(BOB_DISABLED, BOB_PASSWORD);
            admin.setUserEnabled(realm, BOB_DISABLED, false);
            env().accountingClient().sendAccountingRequest(accountingRecord(BOB_DISABLED, START,
                    UUID.randomUUID().toString(), proof));
            assertEquals(admin.sessionCount(realm, BOB_DISABLED), 0,
                    "a disabled account must not get a Keycloak session through accounting");
        } finally {
            admin.setUserEnabled(realm, BOB_DISABLED, false);
        }
    }

    /** The counterpart: without the proof of a login nobody gets a session. */
    @Test
    public void startForADisabledUserWithoutALoginCreatesNoSession() {
        String realm = RadiusIntegrationEnvironment.REALM;
        account(BOB_DISABLED, START, UUID.randomUUID().toString());
        assertEquals(env().admin().sessionCount(realm, BOB_DISABLED), 0);
    }

    @Test
    public void startForAnUnknownUserIsHarmless() {
        account("nobody-at-all", START, UUID.randomUUID().toString());
    }

    /** A Message-Authenticator in an accounting record is no reason to drop it. */
    @Test
    public void recordWithMessageAuthenticatorIsAccounted() {
        String realm = RadiusIntegrationEnvironment.REALM;
        String sessionId = "signed-" + UUID.randomUUID();
        int before = env().admin().sessionCount(realm, ALICE);
        for (int statusType : new int[]{START, STOP}) {
            byte[] wire = env().accountingClient().encodeSignedAccountingRequest(
                    accountingRecord(ALICE, statusType, sessionId,
                            classOfALogin(ALICE, ALICE_PASSWORD)));
            Reply reply = env().accountingClient().sendRaw(wire, Arrays.copyOfRange(wire,
                    RadiusTestPacket.AUTHENTICATOR_OFFSET, RadiusTestPacket.AUTHENTICATOR_OFFSET
                            + RadiusTestPacket.AUTHENTICATOR_LENGTH));
            assertNotNull(reply, "no Accounting-Response to a signed record");
            assertEquals(reply.code(), ACCOUNTING_RESPONSE);
            assertEquals(env().admin().sessionCount(realm, ALICE),
                    statusType == START ? before + 1 : before);
        }
    }
}
