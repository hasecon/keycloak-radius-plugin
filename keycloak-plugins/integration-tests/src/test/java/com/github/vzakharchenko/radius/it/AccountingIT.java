package com.github.vzakharchenko.radius.it;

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
        assertEquals(first.getFirst().length, 28);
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
        account(BOB_DISABLED, START, UUID.randomUUID().toString());
        assertEquals(env().admin().sessionCount(realm, BOB_DISABLED), 0,
                "a disabled account must not get a Keycloak session through accounting");
    }

    @Test
    public void startForAnUnknownUserIsHarmless() {
        account("nobody-at-all", START, UUID.randomUUID().toString());
    }
}
