package com.github.vzakharchenko.radius.password;

import org.keycloak.common.util.Time;
import org.keycloak.credential.CredentialModel;
import org.keycloak.models.PasswordPolicy;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.models.credential.PasswordCredentialModel;

import java.util.concurrent.TimeUnit;

/**
 * The "expire password" rule of the realm's password policy. A web login makes the user
 * choose a new password when the old one is too old; RADIUS cannot do that, so it does not
 * accept a password that is too old.
 */
public final class PasswordExpiry {

    private PasswordExpiry() {
    }

    private static int maxDays(RealmModel realm) {
        PasswordPolicy policy = realm == null ? null : realm.getPasswordPolicy();
        return policy == null ? -1 : policy.getDaysToExpirePassword();
    }

    /**
     * @return true if the realm limits the age of passwords
     */
    public static boolean limitsAge(RealmModel realm) {
        return maxDays(realm) >= 0;
    }

    /**
     * @return true if the realm limits the age of passwords and this one is older, or has no
     * known age
     */
    public static boolean isExpired(RealmModel realm, CredentialModel credential) {
        int days = maxDays(realm);
        if (days < 0 || credential == null) {
            return false;
        }
        Long created = credential.getCreatedDate();
        return created == null
                || Time.currentTimeMillis() - created > TimeUnit.DAYS.toMillis(days);
    }

    /**
     * @return true if the Keycloak password of the user is too old; false for a user without
     * a password in Keycloak (LDAP, Kerberos)
     */
    public static boolean keycloakPasswordExpired(RealmModel realm, UserModel user) {
        return user.credentialManager()
                .getStoredCredentialsByTypeStream(PasswordCredentialModel.TYPE)
                .limit(1).anyMatch(credential -> isExpired(realm, credential));
    }
}
