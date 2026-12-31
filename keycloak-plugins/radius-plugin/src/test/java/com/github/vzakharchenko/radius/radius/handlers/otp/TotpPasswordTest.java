package com.github.vzakharchenko.radius.radius.handlers.otp;

import com.github.vzakharchenko.radius.models.OtpHolder;
import org.keycloak.credential.CredentialModel;
import org.keycloak.models.OTPPolicy;
import org.keycloak.models.credential.dto.OTPCredentialData;
import org.keycloak.models.credential.dto.OTPSecretData;
import org.keycloak.models.utils.HmacOTP;
import org.keycloak.models.utils.TimeBasedOTP;
import org.testng.annotations.Test;

import java.nio.charset.StandardCharsets;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

import static org.keycloak.models.credential.OTPCredentialModel.TOTP;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertTrue;

public class TotpPasswordTest {
    private static final String ALGORITHM = "sha1";
    private static final String TOTP_ID = "myTotpId";
    private static final String SECRET = "a-secret-for-the-test";
    private static final int PERIOD = 30;
    private final TotpPassword totpPassword = new TotpPassword();

    @Test
    public void testTotpPassword() {
        testTotpPasswordInternal(TOTP_ID);
    }

    @Test
    public void testTotpPasswordWithNullId() {
        testTotpPasswordInternal(null);
    }

    private void testTotpPasswordInternal(String credentialId) {
        OTPCredentialData credentialData =
                new OTPCredentialData(TOTP, 6, 1, 1, HmacOTP.HMAC_SHA1, null);
        OTPPolicy policy = new OTPPolicy(TOTP, ALGORITHM, 1, 6, 1, 1);
        CredentialModel credential = new CredentialModel();
        if (credentialId != null) {
            credential.setId(credentialId);
        }
        Map<String, OtpHolder> otpPasswords = totpPassword
                .getOTPPasswords(credentialData, policy, new OTPSecretData("1"), credential);
        assertNotNull(otpPasswords);
        OtpHolder otpHolder = otpPasswords.get(credentialId);
        assertNotNull(otpHolder);
        assertEquals(otpHolder.getCredentialModel(), credential);
        assertEquals(otpHolder.getSubType(), TOTP);
        List<String> passwords = otpHolder.getPasswords();
        assertEquals(passwords.size(), 3);
        passwords.forEach(code -> assertEquals(code.length(), 6));
    }

    private static String codeOfAClock(int secondsAhead) {
        TimeBasedOTP phone = new TimeBasedOTP(HmacOTP.HMAC_SHA1, 6, PERIOD, 0);
        Calendar clock = GregorianCalendar.getInstance(TimeZone.getTimeZone("UTC"));
        clock.add(Calendar.SECOND, secondsAhead);
        phone.setCalendar(clock);
        return phone.generateTOTP(SECRET);
    }

    /**
     * Keycloak accepts a code of one period earlier and of one period later with a look around
     * window of 1. A phone whose clock runs ahead must not be refused over RADIUS only.
     */
    @Test
    public void codeOfAClockThatRunsAheadOrBehindIsKnown() {
        OTPCredentialData data = new OTPCredentialData(TOTP, 6, 0, PERIOD,
                HmacOTP.HMAC_SHA1, null);
        TimeBasedOTP validator = new TimeBasedOTP(HmacOTP.HMAC_SHA1, 6, PERIOD, 1);
        byte[] secret = SECRET.getBytes(StandardCharsets.UTF_8);
        List<String> expected;
        List<String> codes;
        boolean accepted;
        int attempts = 0;
        do { // repeated once when a new period started between the calculations
            expected = List.of(codeOfAClock(-PERIOD), codeOfAClock(0), codeOfAClock(PERIOD));
            codes = totpPassword.getTOTPs(validator, data, secret, 1);
            accepted = codes.stream().allMatch(code -> validator.validateTOTP(code, secret));
        } while (!(expected.equals(codes) && accepted) && ++attempts < 2);
        assertEquals(codes, expected);
        assertTrue(accepted, "Keycloak accepts each of the codes");
    }

    @Test
    public void windowOfZeroKnowsOnlyTheCurrentCode() {
        OTPCredentialData data = new OTPCredentialData(TOTP, 6, 0, PERIOD,
                HmacOTP.HMAC_SHA1, null);
        TimeBasedOTP validator = new TimeBasedOTP(HmacOTP.HMAC_SHA1, 6, PERIOD, 0);
        assertEquals(totpPassword.getTOTPs(validator, data,
                SECRET.getBytes(StandardCharsets.UTF_8), 0).size(), 1);
    }
}