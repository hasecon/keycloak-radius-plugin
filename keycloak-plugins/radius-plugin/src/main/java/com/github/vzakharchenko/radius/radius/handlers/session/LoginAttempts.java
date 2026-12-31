package com.github.vzakharchenko.radius.radius.handlers.session;

import com.github.vzakharchenko.radius.configuration.RadiusConfigHelper;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.models.credential.OTPCredentialModel;
import org.keycloak.models.credential.PasswordCredentialModel;
import org.keycloak.models.credential.WebAuthnCredentialModel;
import org.keycloak.services.managers.BruteForceProtector;

import java.util.Set;

/**
 * Connects RADIUS logins to the brute force detection of the realm: a locked account cannot
 * log in through RADIUS either, and failed RADIUS logins count towards the lock.
 */
public final class LoginAttempts {

    private static final Set<String> PASSWORD = Set.of(PasswordCredentialModel.TYPE);
    private static final Set<String> PASSWORD_AND_OTP = Set.of(PasswordCredentialModel.TYPE,
            OTPCredentialModel.TYPE);

    private LoginAttempts() {
    }

    private static BruteForceProtector protector(KeycloakSession session, RealmModel realm) {
        return realm.isBruteForceProtected()
                ? session.getProvider(BruteForceProtector.class) : null;
    }

    /**
     * Without brute force detection nothing limits the number of guesses: Keycloak neither
     * counts the failed RADIUS logins nor locks the account. Such a realm is not served,
     * unless radius.config says otherwise.
     *
     * @return why no RADIUS login is possible in this realm, or null
     */
    public static String detectionGap(RealmModel realm) {
        boolean required = RadiusConfigHelper.getConfig().getRadiusSettings()
                .isRequireBruteForceDetection();
        return required && !realm.isBruteForceProtected()
                ? "brute force detection is off for realm " + realm.getName() + "; switch it "
                + "on in Keycloak (Realm settings, Security defenses), or set "
                + "\"requireBruteForceDetection\": false in radius.config" : null;
    }

    /**
     * @return why the user may not try to log in right now, or null
     */
    public static String lockoutReason(KeycloakSession session, RealmModel realm,
                                       UserModel user) {
        BruteForceProtector protector = protector(session, realm);
        if (protector == null) {
            return null;
        }
        if (protector.isPermanentlyLockedOut(session, realm, user)) {
            return "user is locked out permanently";
        }
        return protector.isTemporarilyDisabled(session, realm, user)
                ? "user is locked out temporarily" : null;
    }

    /**
     * @return why RADIUS cannot give this user the protection the account is set up for, or
     * null: a user whose only second factor is a security key would otherwise get in with the
     * password alone
     */
    public static String secondFactorGap(UserModel user) {
        boolean securityKey = user.credentialManager()
                .getStoredCredentialsByTypeStream(WebAuthnCredentialModel.TYPE_TWOFACTOR)
                .findAny().isPresent();
        boolean otp = user.credentialManager()
                .getStoredCredentialsByTypeStream(OTPCredentialModel.TYPE).findAny().isPresent();
        return securityKey && !otp
                ? "user has a second factor that RADIUS cannot check" : null;
    }

    /**
     * Tells the brute force detection how a login with checked credentials ended.
     */
    public static void record(KeycloakSession session, UserModel user, AuthSubject subject,
                              boolean success) {
        RealmModel realm = session.realms().getRealm(subject.realmId());
        BruteForceProtector protector = protector(session, realm);
        if (protector == null) {
            return;
        }
        boolean hasOtp = user.credentialManager()
                .getStoredCredentialsByTypeStream(OTPCredentialModel.TYPE).findAny().isPresent();
        if (success) {
            protector.successfulLogin(realm, user, subject.connection(),
                    null, hasOtp ? PASSWORD_AND_OTP : PASSWORD);
        } else {
            protector.failedLogin(realm, user, subject.connection(), null, PASSWORD);
        }
    }
}
