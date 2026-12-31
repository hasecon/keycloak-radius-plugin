package com.github.vzakharchenko.radius.radius.handlers.otp;

import com.github.vzakharchenko.radius.models.OtpHolder;
import com.github.vzakharchenko.radius.radius.handlers.session.KeycloakSessionUtils;
import com.github.vzakharchenko.radius.radius.handlers.session.PasswordData;
import com.github.vzakharchenko.radius.radius.holder.IRadiusUserInfo;
import org.keycloak.credential.CredentialModel;
import org.keycloak.credential.CredentialProvider;
import org.keycloak.credential.OTPCredentialProvider;
import org.keycloak.credential.OTPCredentialProviderFactory;
import org.keycloak.models.*;
import org.keycloak.models.credential.OTPCredentialModel;
import org.keycloak.models.credential.dto.OTPCredentialData;
import org.keycloak.models.credential.dto.OTPSecretData;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.keycloak.models.credential.OTPCredentialModel.HOTP;
import static org.keycloak.models.credential.OTPCredentialModel.TOTP;

public class OTPPasswordFactory implements IOtpPasswordFactory {

    private static final String REQUEST_CODES = "RADIUS_OTP_CODES";

    private final Map<String, IOTPPassword> otpPasswordFactories;

    public OTPPasswordFactory() {
        this.otpPasswordFactories = new HashMap<>();
        this.otpPasswordFactories.put(HOTP, new HotpPassword());
        this.otpPasswordFactories.put(TOTP, new TotpPassword());
    }

    private SubjectCredentialManager getCredentialStore(UserModel userModel) {
        return userModel.credentialManager();
    }

    private boolean isUserRequireOtp(UserModel userModel) {
        return userModel.getRequiredActionsStream()
            .anyMatch(action -> UserModel.RequiredAction.CONFIGURE_TOTP.name().equals(action));
    }

    private void initOTPPasswords(RealmModel realm,
                                  OtpPasswordInfo otpPasswordInfo,
                                  CredentialModel credential) {
        OTPCredentialModel otpCredentialModel = OTPCredentialModel
                .createFromCredentialModel(credential);
        OTPSecretData secretData = otpCredentialModel.getOTPSecretData();
        OTPCredentialData credentialData = otpCredentialModel.getOTPCredentialData();
        OTPPolicy policy = realm.getOTPPolicy();
        IOTPPassword otpPassword = otpPasswordFactories.get(credentialData.getSubType());
        if (otpPassword != null) {
            otpPasswordInfo.putAll(otpPassword.getOTPPasswords(
                    credentialData, policy, secretData, credential));
        }
    }

    private List<CredentialModel> filterCredentials(RealmModel realmModel,
                                                    UserModel userModel) {
        return getCredentialStore(userModel)
                .getStoredCredentialsByTypeStream(OTPCredentialModel.TYPE)
                .filter(credentialModel -> Objects
                        .equals(OTPCredentialModel.createFromCredentialModel(credentialModel)
                                .getOTPCredentialData().getSubType(), realmModel
                                .getOTPPolicy().getType()))
                .toList();
    }

    /**
     * The codes are worked out once for a request. The code that is consumed after the login
     * is then one of those the password was checked with, also when a new period starts in
     * between.
     */
    @Override
    public OtpPasswordInfo getOTPs(KeycloakSession session) {
        OtpPasswordInfo known = session.getAttribute(REQUEST_CODES, OtpPasswordInfo.class);
        if (known != null) {
            return known;
        }
        IRadiusUserInfo radiusSessionInfo = KeycloakSessionUtils
                .getRadiusSessionInfo(session);
        UserModel userModel = radiusSessionInfo.getUserModel();
        RealmModel realm = radiusSessionInfo.getRealmModel();
        List<CredentialModel> credentials = filterCredentials(realm, userModel);
        OtpPasswordInfo otpPasswordInfo = new OtpPassword(isUserRequireOtp(userModel),
                radiusSessionInfo.getClientModel());
        for (CredentialModel credential : credentials) {
            initOTPPasswords(realm, otpPasswordInfo, credential);
        }
        session.setAttribute(REQUEST_CODES, otpPasswordInfo);
        return otpPasswordInfo;
    }

    @Override
    public boolean validOTP(KeycloakSession session, String password, String credId) {
        IRadiusUserInfo radiusSessionInfo = KeycloakSessionUtils
                .getRadiusSessionInfo(session);
        UserModel userModel = radiusSessionInfo.getUserModel();
        RealmModel realm = radiusSessionInfo.getRealmModel();
        OTPCredentialProvider provider = (OTPCredentialProvider) session
                .getProvider(CredentialProvider.class,
                        OTPCredentialProviderFactory.PROVIDER_ID);
        return provider.isValid(realm, userModel,
                new UserCredentialModel(credId, OTPCredentialModel.TYPE, password));
    }

    /**
     * Has Keycloak validate the code that was part of the accepted password, which also marks
     * it as used. A login that needed a code and whose code cannot be consumed is refused: the
     * code could otherwise be used again.
     */
    @Override
    public boolean consumeUsedOtp(KeycloakSession session) {
        IRadiusUserInfo info = KeycloakSessionUtils.getRadiusSessionInfo(session);
        String accepted = info.getActivePassword();
        if (accepted == null || accepted.isEmpty()) {
            return true;
        }
        OtpPasswordInfo codes = getOTPs(session);
        for (OtpHolder holder : codes.getOtpHolderMap().values()) {
            for (String code : holder.getPasswords()) {
                if (accepted.endsWith(code)) {
                    return validOTP(session, code, holder.getCredentialModel().getId());
                }
            }
        }
        return !codes.isUseOtp() || isSessionPassword(info, accepted);
    }

    /** A password for one session comes from a login in the browser and carries no code. */
    private static boolean isSessionPassword(IRadiusUserInfo info, String accepted) {
        List<PasswordData> passwords = info.getPasswords();
        return passwords != null && passwords.stream().anyMatch(password ->
                password.isSessionPassword() && accepted.equals(password.getPassword()));
    }
}
