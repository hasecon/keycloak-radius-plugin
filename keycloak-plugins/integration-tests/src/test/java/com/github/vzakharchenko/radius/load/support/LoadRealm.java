package com.github.vzakharchenko.radius.load.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.vzakharchenko.radius.it.support.LogSecrets;

/**
 * The realm of the load tests, written out at the start of a run: a RADIUS client and as many
 * users as the run asks for. Every user has the same password; a device that plays an intruder
 * sends another one.
 */
public final class LoadRealm {

    public static final String NAME = "radius-load";
    public static final String PASSWORD = "load-Password-0123456789";
    public static final String WRONG_PASSWORD = "load-wrong-Password-9876543210";

    /** One user in this many is only ever used with a wrong password. */
    private static final int INTRUDER_SHARE = 6;
    private static final ObjectMapper JSON = new ObjectMapper();

    private LoadRealm() {
    }

    public static String user(int number) {
        return "load-user-" + number;
    }

    /**
     * The users who log in with the right password are the first of the realm. The others are
     * kept apart for the intruders: failed logins may lock a user out for a moment, and that
     * must not hit a login that is expected to succeed.
     *
     * @return the number of users who log in with the right password
     */
    public static int rightUsers(int users) {
        return users - intruderUsers(users);
    }

    /** @return the number of users whose logins all carry a wrong password */
    public static int intruderUsers(int users) {
        return Math.max(1, users / INTRUDER_SHARE);
    }

    /**
     * @param users the number of users, named by {@link #user(int)} from 0
     * @return the realm as Keycloak imports it
     */
    public static String json(int users) {
        LogSecrets.sent("password of the users of the load realm", PASSWORD);
        ObjectNode realm = JSON.createObjectNode()
                .put("realm", NAME)
                .put("enabled", true)
                .put("sslRequired", "none")
                // required by the plugin; the limits are out of reach of the intruders of a run
                .put("bruteForceProtected", true)
                .put("permanentLockout", false)
                .put("failureFactor", 1_000_000)
                .put("waitIncrementSeconds", 1)
                .put("maxFailureWaitSeconds", 1)
                .put("quickLoginCheckMilliSeconds", 1)
                .put("minimumQuickLoginWaitSeconds", 1);
        realm.putArray("clients").addObject()
                .put("clientId", "radius-nas")
                .put("name", "RADIUS network access servers")
                .put("enabled", true)
                .put("protocol", "radius-protocol")
                .put("publicClient", false)
                .put("standardFlowEnabled", false)
                .put("directAccessGrantsEnabled", false)
                .put("serviceAccountsEnabled", false);
        ArrayNode list = realm.putArray("users");
        for (int number = 0; number < users; number++) {
            ObjectNode user = list.addObject()
                    .put("username", user(number))
                    .put("enabled", true)
                    .put("firstName", "Load")
                    .put("lastName", "User " + number)
                    .put("email", user(number) + "@example.test")
                    .put("emailVerified", true);
            user.putArray("credentials").addObject()
                    .put("type", "password")
                    .put("value", PASSWORD)
                    .put("temporary", false);
        }
        return realm.toString();
    }
}
