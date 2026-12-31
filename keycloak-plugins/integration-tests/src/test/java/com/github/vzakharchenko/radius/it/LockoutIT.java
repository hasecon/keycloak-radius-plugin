package com.github.vzakharchenko.radius.it;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.vzakharchenko.radius.it.support.KeycloakAdmin;
import com.github.vzakharchenko.radius.it.support.RadiusIntegrationEnvironment;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.MessageAuth;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.Reply;
import org.testng.annotations.Test;

import java.net.http.HttpResponse;

import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.ACCESS_ACCEPT;
import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.ACCESS_REJECT;
import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.NAS_IP_ADDRESS;
import static org.testng.Assert.*;

/**
 * K3: RADIUS logins take part in the brute force detection of the realm. Realm radius-it-2
 * locks an account for ten minutes after three failures.
 */
public class LockoutIT extends AbstractRadiusIT {

    private static final String REALM = RadiusIntegrationEnvironment.REALM_2;
    private static final int FAILURE_FACTOR = 3;
    /** What a NAS could claim to be; it must not end up as the client address. */
    private static final byte[] CLAIMED_NAS_ADDRESS = {(byte) 203, 0, 113, 77};

    private static String password(String user) {
        return user + "-Password-1";
    }

    private int login(String user, String password) {
        RadiusTestClient client = env().authClient();
        Reply reply = client.sendAccessRequest(client.papRequest(user + "@" + REALM, password)
                .add(NAS_IP_ADDRESS, CLAIMED_NAS_ADDRESS), MessageAuth.VALID);
        assertNotNull(reply, "no reply from the RADIUS server");
        return reply.code();
    }

    private JsonNode bruteForceStatus(String user) {
        KeycloakAdmin admin = env().admin();
        return admin.get("/realms/" + REALM + "/attack-detection/brute-force/users/"
                + admin.userId(REALM, user));
    }

    /** Keycloak counts failures on a queue of its own, so the count arrives a moment later. */
    private JsonNode awaitFailures(String user, int expected) {
        JsonNode status = bruteForceStatus(user);
        for (int i = 0; i < 100 && status.get("numFailures").asInt() != expected; i++) {
            sleep(100);
            status = bruteForceStatus(user);
        }
        assertEquals(status.get("numFailures").asInt(), expected, status.toString());
        return status;
    }

    private void unlock(String user) {
        KeycloakAdmin admin = env().admin();
        admin.delete("/realms/" + REALM + "/attack-detection/brute-force/users/"
                + admin.userId(REALM, user));
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    /**
     * A realm without brute force detection is not served over RADIUS: Keycloak would
     * neither count the failed logins nor lock the account, so a password could be guessed
     * without limit. The right password is refused too, and the log says what to do.
     */
    @Test
    public void realmWithoutBruteForceDetectionIsNotServed() {
        String user = "ruth";
        KeycloakAdmin admin = env().admin();
        assertEquals(login(user, password(user)), ACCESS_ACCEPT);
        admin.setBruteForceProtected(REALM, false);
        try {
            assertEquals(login(user, password(user)), ACCESS_REJECT,
                    "a login in a realm without brute force detection was accepted");
        } finally {
            admin.setBruteForceProtected(REALM, true);
        }
        assertEquals(login(user, password(user)), ACCESS_ACCEPT);
    }

    @Test
    public void accountIsLockedAfterRepeatedRadiusFailures() {
        String user = "lena";
        try {
            for (int attempt = 1; attempt <= FAILURE_FACTOR; attempt++) {
                assertEquals(login(user, "wrong-password-" + attempt), ACCESS_REJECT);
                awaitFailures(user, attempt);
            }
            JsonNode status = bruteForceStatus(user);
            assertTrue(status.get("disabled").asBoolean(), status.toString());
            assertEquals(login(user, password(user)), ACCESS_REJECT,
                    "a locked account must not get in with the right password");
            assertEquals(bruteForceStatus(user).get("numFailures").asInt(), FAILURE_FACTOR,
                    "a refused attempt on a locked account is not another failure");
        } finally {
            unlock(user);
        }
        assertEquals(login(user, password(user)), ACCESS_ACCEPT,
                "after the administrator lifts the lock the account works again");
    }

    @Test
    public void failureIsRecordedWithTheSocketAddressOfTheSender() {
        String user = "lena";
        try {
            assertEquals(login(user, "wrong-password"), ACCESS_REJECT);
            String address = awaitFailures(user, 1).get("lastIPFailure").asText();
            assertFalse(address.isBlank());
            assertNotEquals(address, "203.0.113.77",
                    "NAS-IP-Address is a claim of the sender, not its address");
        } finally {
            unlock(user);
        }
    }

    @Test
    public void accountLockedByWebLoginsIsLockedForRadius() {
        String user = "mike";
        KeycloakAdmin admin = env().admin();
        try {
            assertEquals(login(user, password(user)), ACCESS_ACCEPT);
            for (int attempt = 1; attempt <= FAILURE_FACTOR; attempt++) {
                HttpResponse<String> response = admin.passwordGrant(REALM, "it-web", user,
                        "wrong-password");
                assertTrue(response.body().contains("Invalid user credentials"),
                        response.statusCode() + " " + response.body());
                awaitFailures(user, attempt);
            }
            assertEquals(login(user, password(user)), ACCESS_REJECT,
                    "an account that the web login locked must be locked for RADIUS too");
        } finally {
            unlock(user);
        }
    }

    @Test
    public void successfulLoginClearsTheFailureCount() {
        String user = "nina";
        try {
            assertEquals(login(user, "wrong-password-1"), ACCESS_REJECT);
            assertEquals(login(user, "wrong-password-2"), ACCESS_REJECT);
            awaitFailures(user, 2);
            assertEquals(login(user, password(user)), ACCESS_ACCEPT);
            awaitFailures(user, 0);
            assertEquals(login(user, "wrong-password-3"), ACCESS_REJECT);
            awaitFailures(user, 1);
            assertEquals(login(user, password(user)), ACCESS_ACCEPT,
                    "three failures with a success in between do not lock the account");
        } finally {
            unlock(user);
        }
    }

    /** The audit event shows the answer the NAS got, with the real address of the sender. */
    @Test
    public void rejectIsVisibleAsLoginErrorEvent() {
        String user = "nina";
        KeycloakAdmin admin = env().admin();
        try {
            assertEquals(login(user, "wrong-for-the-event"), ACCESS_REJECT);
            awaitFailures(user, 1);
            JsonNode events = admin.get("/realms/" + REALM + "/events?type=LOGIN_ERROR&user="
                    + admin.userId(REALM, user));
            assertFalse(events.isEmpty(), "no LOGIN_ERROR event for the rejected login");
            JsonNode event = events.get(0);
            assertEquals(event.get("error").asText(), "invalid_user_credentials");
            assertNotEquals(event.get("ipAddress").asText(), "203.0.113.77");
        } finally {
            unlock(user);
        }
    }
}
