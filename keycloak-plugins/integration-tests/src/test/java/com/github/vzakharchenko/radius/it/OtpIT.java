package com.github.vzakharchenko.radius.it;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.vzakharchenko.radius.it.support.KeycloakAdmin;
import com.github.vzakharchenko.radius.it.support.OtpCodes;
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
 * H5: a one-time code works once. The user types the code after the password, the way the
 * plugin has always combined them.
 */
public class OtpIT extends AbstractRadiusIT {

    private static final String REALM = RadiusIntegrationEnvironment.REALM_2;
    private static final String TOTP_USER = "oscar";
    private static final String TOTP_SECRET = "it-totp-secret-0123456789";
    private static final String HOTP_USER = "peggy";
    private static final String HOTP_SECRET = "it-hotp-secret-0123456789";

    private int login(String user, String code) {
        RadiusTestClient client = env().authClient();
        Reply reply = client.sendAccessRequest(client.papRequest(user + "@" + REALM,
                user + "-Password-1" + code), MessageAuth.VALID);
        assertNotNull(reply, "no reply from the RADIUS server");
        return reply.code();
    }

    private void unlock(String user) {
        KeycloakAdmin admin = env().admin();
        admin.delete("/realms/" + REALM + "/attack-detection/brute-force/users/"
                + admin.userId(REALM, user));
    }

    private void setOtpPolicyType(String type) {
        KeycloakAdmin admin = env().admin();
        ObjectNode realm = (ObjectNode) admin.get("/realms/" + REALM);
        realm.put("otpPolicyType", type);
        admin.put("/realms/" + REALM, realm);
    }

    private static void waitForFreshPeriod() {
        // both logins of the test must fall in one period, or the second code would be new
        if (OtpCodes.secondsLeftInPeriod() < 10) {
            try {
                Thread.sleep(OtpCodes.secondsLeftInPeriod() * 1000 + 500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
    }

    @Test
    public void passwordWithoutCodeIsRejectedForAUserWithOtp() {
        try {
            assertEquals(login(TOTP_USER, ""), ACCESS_REJECT);
        } finally {
            unlock(TOTP_USER);
        }
    }

    /**
     * The RADIUS client of a realm can do without OTP: its attribute radius.OTP. Version 1.x
     * had a switch for it in its admin theme; the attribute is what the switch set.
     */
    @Test
    public void clientWithOtpSwitchedOffAsksForNoCode() {
        env().admin().setClientAttribute(REALM, "radius-nas", "radius.OTP", "false");
        try {
            assertEquals(login(TOTP_USER, ""), ACCESS_ACCEPT, "the password alone");
        } finally {
            env().admin().setClientAttribute(REALM, "radius-nas", "radius.OTP", "true");
            unlock(TOTP_USER);
        }
        try {
            assertEquals(login(TOTP_USER, ""), ACCESS_REJECT, "switched on again");
        } finally {
            unlock(TOTP_USER);
        }
    }

    @Test
    public void totpCodeWorksOnlyOnce() {
        waitForFreshPeriod();
        String code = OtpCodes.totp(TOTP_SECRET);
        try {
            assertEquals(login(TOTP_USER, code), ACCESS_ACCEPT);
            assertEquals(login(TOTP_USER, code), ACCESS_REJECT,
                    "a code that was accepted before must not be accepted again");
        } finally {
            unlock(TOTP_USER);
        }
    }

    /**
     * Keycloak accepts the code of one period later with a look ahead window of 1 (the
     * default): the clock of a phone may run ahead. RADIUS must not be stricter than the
     * browser. This user has a token of her own, because a code works once.
     */
    @Test
    public void codeOfATokenWhoseClockRunsAheadIsAccepted() {
        String user = "olga";
        String secret = "it-totp-ahead-secret-01234";
        try {
            assertEquals(login(user, OtpCodes.totp(secret, 1)), ACCESS_ACCEPT,
                    "the code of the next period");
            assertEquals(login(user, OtpCodes.totp(secret, 3)), ACCESS_REJECT,
                    "a code from far ahead is outside the window");
        } finally {
            unlock(user);
        }
    }

    @Test
    public void hotpCounterMovesOn() {
        setOtpPolicyType("hotp");
        try {
            String first = OtpCodes.hotp(HOTP_SECRET, 0);
            assertEquals(login(HOTP_USER, first), ACCESS_ACCEPT);
            assertEquals(login(HOTP_USER, first), ACCESS_REJECT,
                    "the counter must have moved past the code that was used");
            assertEquals(login(HOTP_USER, OtpCodes.hotp(HOTP_SECRET, 1)), ACCESS_ACCEPT,
                    "the next code of the token must work");
        } finally {
            setOtpPolicyType("totp");
            unlock(HOTP_USER);
        }
    }
}
