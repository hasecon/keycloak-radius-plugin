package com.github.vzakharchenko.radius.radius.handlers.otp;

import com.github.vzakharchenko.radius.models.OtpHolder;
import org.keycloak.credential.CredentialModel;
import org.keycloak.models.OTPPolicy;
import org.keycloak.models.credential.dto.OTPCredentialData;
import org.keycloak.models.credential.dto.OTPSecretData;
import org.keycloak.models.utils.TimeBasedOTP;

import java.nio.charset.StandardCharsets;
import java.util.*;

public class TotpPassword implements IOTPPassword {


    /**
     * The codes Keycloak accepts at this moment: the one of the current period and those of
     * as many periods before and after it as the OTP policy of the realm allows, like
     * {@code TimeBasedOTP.validateTOTP}. An authenticator whose clock runs a little fast is
     * then treated over RADIUS as in the browser.
     */
    public List<String> getTOTPs(TimeBasedOTP timeBasedOTP,
                                 OTPCredentialData credentialData,
                                 byte[] secret, int lookAroundWindow) {
        List<String> passwords = new ArrayList<>(2 * lookAroundWindow + 1);
        long currentInterval = new OtpClock(credentialData.getPeriod()).getCurrentInterval();
        for (long delta = -lookAroundWindow; delta <= lookAroundWindow; delta++) {
            StringBuilder steps = new StringBuilder(Long
                    .toHexString(currentInterval + delta).toUpperCase(Locale.US));
            while (steps.length() < 16) {
                steps.insert(0, "0");
            }
            passwords.add(timeBasedOTP.generateOTP(secret, steps.toString(),
                    credentialData.getDigits(), credentialData.getAlgorithm()));
        }
        return passwords;
    }


    @Override
    public Map<String, OtpHolder> getOTPPasswords(OTPCredentialData credentialData,
                                                  OTPPolicy policy,
                                                  OTPSecretData secretData,
                                                  CredentialModel credential) {
        Map<String, OtpHolder> otpHolderMap = new HashMap<>();
        TimeBasedOTP validator = new TimeBasedOTP(credentialData.getAlgorithm(),
                credentialData.getDigits(), credentialData.getPeriod(),
                policy.getLookAheadWindow());
        List<String> totPs = getTOTPs(validator, credentialData,
                secretData.getValue().getBytes(StandardCharsets.UTF_8),
                policy.getLookAheadWindow());
        otpHolderMap.put(credential.getId(),
                new OtpHolder(credentialData.getSubType(), credential, totPs));
        return otpHolderMap;
    }
}
