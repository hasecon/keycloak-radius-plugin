package com.github.vzakharchenko.radius.radius.handlers.otp;

import com.github.vzakharchenko.radius.models.OtpHolder;
import com.github.vzakharchenko.radius.radius.handlers.session.PasswordData;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import org.keycloak.credential.CredentialModel;
import org.keycloak.credential.CredentialProvider;
import org.keycloak.credential.OTPCredentialProvider;
import org.keycloak.credential.OTPCredentialProviderFactory;
import org.keycloak.models.OTPPolicy;
import org.keycloak.models.UserModel;
import org.keycloak.models.credential.OTPCredentialModel;
import org.keycloak.models.utils.HmacOTP;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.keycloak.models.credential.OTPCredentialModel.HOTP;
import static org.keycloak.models.credential.OTPCredentialModel.TOTP;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotNull;
import org.keycloak.credential.CredentialInput;
import org.mockito.ArgumentCaptor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertSame;
import static org.testng.Assert.assertTrue;

public class OTPPasswordFactoryTest extends AbstractRadiusTest {
    public static final String CRED_ID = "credId";
    private static final String REQUEST_CODES = "RADIUS_OTP_CODES";
    private final OTPPasswordFactory otpPasswordFactory = new OTPPasswordFactory();
    private final OTPPolicy otpPolicy = new OTPPolicy();

    @BeforeMethod
    public void beforeMethods() {
        OTPCredentialModel credentialModelOtp = OTPCredentialModel
                .createTOTP("secret", 6, 1,
                        HmacOTP.DEFAULT_ALGORITHM);
        credentialModelOtp.setId(CRED_ID);
        OTPCredentialModel credentialModelHotp = OTPCredentialModel
                .createHOTP("secret", 6, 1, HmacOTP.DEFAULT_ALGORITHM);
        credentialModelHotp.setId(CRED_ID);
        otpPolicy.setType(TOTP);
        otpPolicy.setAlgorithm(HmacOTP.DEFAULT_ALGORITHM);
        otpPolicy.setDigits(6);
        otpPolicy.setInitialCounter(1);
        otpPolicy.setPeriod(1);
        when(subjectCredentialManager
                .getStoredCredentialsByTypeStream(OTPCredentialModel.TYPE))
                .thenAnswer(i -> Stream.of(credentialModelOtp, credentialModelHotp));
        when(subjectCredentialManager.getStoredCredentialById(CRED_ID))
                .thenReturn(credentialModelOtp);
        when(realmModel.getOTPPolicy()).thenReturn(otpPolicy);
        when(session
                .getProvider(CredentialProvider.class,
                        OTPCredentialProviderFactory.PROVIDER_ID))
                .thenReturn(new OTPCredentialProvider(session));
    }

    @Test
    public void testGetOTPs() {
        OtpPasswordInfo otpPasswordInfo = otpPasswordFactory.getOTPs(session);
        Map<String, OtpHolder> otPs = otpPasswordInfo.getOtpHolderMap();
        assertEquals(otPs.size(), 1);
        OtpHolder otpHolder = otPs.get(CRED_ID);
        assertNotNull(otpHolder);
        assertEquals(otpHolder.getSubType(), TOTP);
        assertEquals(otpHolder.getPasswords().size(), 1);
        assertNotNull(otpHolder.getPasswords().getFirst());
        assertEquals(otpHolder.getPasswords().getFirst().length(), 6);
    }

    @Test
    public void testGetOTPsRequiredAction() {
        when(userModel.getRequiredActionsStream())
                .thenAnswer(i -> Stream.of(UserModel.RequiredAction.CONFIGURE_TOTP.name()));
        when(subjectCredentialManager
                .getStoredCredentialsByTypeStream(OTPCredentialModel.TYPE))
                .thenReturn(new ArrayList<CredentialModel>().stream());
        OtpPasswordInfo otpPasswordInfo = otpPasswordFactory.getOTPs(session);
        Map<String, OtpHolder> otPs = otpPasswordInfo.getOtpHolderMap();
        assertEquals(otPs.size(), 0);
    }

    @Test
    public void testGetHOTPs() {
        otpPolicy.setType(HOTP);
        OtpPasswordInfo otpPasswordInfo = otpPasswordFactory.getOTPs(session);
        Map<String, OtpHolder> otPs = otpPasswordInfo.getOtpHolderMap();
        assertEquals(otPs.size(), 1);
        OtpHolder otpHolder = otPs.get(CRED_ID);
        assertNotNull(otpHolder);
        assertEquals(otpHolder.getSubType(), HOTP);
        assertEquals(otpHolder.getPasswords().size(), 1);
        assertNotNull(otpHolder.getPasswords().getFirst());
        assertEquals(otpHolder.getPasswords().getFirst().length(), 6);
    }

    @Test
    public void testValidOTP() {
        assertFalse(otpPasswordFactory.validOTP(session, "1234", CRED_ID));
    }

    private OTPCredentialProvider keycloakOtpProvider(boolean accepts) {
        OTPCredentialProvider provider = mock(OTPCredentialProvider.class);
        when(provider.isValid(any(), any(), any())).thenReturn(accepts);
        when(session.getProvider(CredentialProvider.class,
                OTPCredentialProviderFactory.PROVIDER_ID)).thenReturn(provider);
        return provider;
    }

    /**
     * A code of this moment. The codes of a request are worked out once and kept in the
     * session; the mocked session is told to keep them too. Otherwise the test works them out
     * again a little later, and fails whenever a new period (one second here) has started.
     */
    private String currentCode() {
        OtpPasswordInfo codes = otpPasswordFactory.getOTPs(session);
        when(session.getAttribute(REQUEST_CODES, OtpPasswordInfo.class)).thenReturn(codes);
        return codes.getOtpHolderMap().get(CRED_ID).getPasswords().getFirst();
    }

    /** H5: Keycloak gets to use up the code, so a TOTP code works once and HOTP moves on. */
    @Test
    public void acceptedPasswordEndingWithACodeUsesUpThatCode() {
        String code = currentCode();
        OTPCredentialProvider provider = keycloakOtpProvider(true);
        when(radiusUserInfo.getActivePassword()).thenReturn("the-password" + code);

        assertTrue(otpPasswordFactory.consumeUsedOtp(session));

        ArgumentCaptor<CredentialInput> input = ArgumentCaptor.forClass(CredentialInput.class);
        verify(provider).isValid(eq(realmModel), eq(userModel), input.capture());
        assertEquals(input.getValue().getChallengeResponse(), code);
        assertEquals(input.getValue().getCredentialId(), CRED_ID);
        assertEquals(input.getValue().getType(), OTPCredentialModel.TYPE);
    }

    @Test
    public void codeThatKeycloakRefusesFailsTheLogin() {
        String code = currentCode();
        keycloakOtpProvider(false);
        when(radiusUserInfo.getActivePassword()).thenReturn(code);
        assertFalse(otpPasswordFactory.consumeUsedOtp(session), "a used code must not work");
    }

    @Test
    public void passwordWithoutACodeUsesUpNothing() {
        OTPCredentialProvider provider = keycloakOtpProvider(false);
        when(radiusUserInfo.getActivePassword()).thenReturn(null);
        assertTrue(otpPasswordFactory.consumeUsedOtp(session));
        when(radiusUserInfo.getActivePassword()).thenReturn("");
        assertTrue(otpPasswordFactory.consumeUsedOtp(session));
        verify(provider, never()).isValid(any(), any(), any());
    }

    /**
     * A password for one session comes from a login in the browser, where the second factor
     * was asked. It is accepted without a code, also for a user who has OTP.
     */
    @Test
    public void sessionPasswordOfAUserWithOtpNeedsNoCode() {
        OTPCredentialProvider provider = keycloakOtpProvider(false);
        when(radiusUserInfo.getPasswords()).thenReturn(List.of(
                PasswordData.create("permanent"),
                PasswordData.create("one-time-session-password", true)));
        when(radiusUserInfo.getActivePassword()).thenReturn("one-time-session-password");
        assertTrue(otpPasswordFactory.consumeUsedOtp(session));
        verify(provider, never()).isValid(any(), any(), any());
    }

    /** Fail closed: a user with OTP whose accepted password carries no known code. */
    @Test
    public void userWithOtpWhoseCodeIsNotFoundIsRefused() {
        OTPCredentialProvider provider = keycloakOtpProvider(true);
        when(radiusUserInfo.getPasswords()).thenReturn(List.of(
                PasswordData.create("permanent"),
                PasswordData.create("one-time-session-password", true)));
        when(radiusUserInfo.getActivePassword()).thenReturn("permanent");
        assertFalse(otpPasswordFactory.consumeUsedOtp(session),
                "a login that needed a code may not pass without using one up");
        when(radiusUserInfo.getActivePassword()).thenReturn("permanent000000x");
        assertFalse(otpPasswordFactory.consumeUsedOtp(session));
        verify(provider, never()).isValid(any(), any(), any());
    }

    @Test
    public void userWithoutOtpNeedsNoCode() {
        when(subjectCredentialManager
                .getStoredCredentialsByTypeStream(OTPCredentialModel.TYPE))
                .thenAnswer(i -> Stream.empty());
        when(radiusUserInfo.getActivePassword()).thenReturn("permanent");
        assertTrue(otpPasswordFactory.consumeUsedOtp(session));
    }

    @Test
    public void codesAreWorkedOutOncePerRequest() {
        OtpPasswordInfo first = otpPasswordFactory.getOTPs(session);
        verify(session).setAttribute(REQUEST_CODES, first);
        when(session.getAttribute(REQUEST_CODES, OtpPasswordInfo.class)).thenReturn(first);
        assertSame(otpPasswordFactory.getOTPs(session), first);
    }

    /**
     * The password was checked with the code of the period that has just ended. The code that
     * is used up is that one, not the code of the period that started in the meantime.
     */
    @Test
    public void codeOfThePeriodThatEndedDuringTheRequestIsUsedUp() {
        String current = currentCode();
        String earlier = "000000".equals(current) ? "111111" : "000000";
        CredentialModel credential = new CredentialModel();
        credential.setId(CRED_ID);
        OtpPassword checkedWith = new OtpPassword(false, clientModel);
        checkedWith.putAll(Map.of(CRED_ID, new OtpHolder(TOTP, credential, List.of(earlier))));
        when(session.getAttribute(REQUEST_CODES, OtpPasswordInfo.class))
                .thenReturn(checkedWith);
        OTPCredentialProvider provider = keycloakOtpProvider(true);
        when(radiusUserInfo.getActivePassword()).thenReturn("the-password" + earlier);

        assertTrue(otpPasswordFactory.consumeUsedOtp(session));

        ArgumentCaptor<CredentialInput> input = ArgumentCaptor.forClass(CredentialInput.class);
        verify(provider).isValid(eq(realmModel), eq(userModel), input.capture());
        assertEquals(input.getValue().getChallengeResponse(), earlier);
    }
}
