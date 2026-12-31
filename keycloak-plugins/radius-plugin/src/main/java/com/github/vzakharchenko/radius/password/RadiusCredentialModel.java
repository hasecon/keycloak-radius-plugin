package com.github.vzakharchenko.radius.password;

import com.github.vzakharchenko.radius.configuration.RadiusConfigHelper;
import com.github.vzakharchenko.radius.models.RadiusCredentialData;
import com.github.vzakharchenko.radius.models.RadiusSecretData;
import com.github.vzakharchenko.radius.radius.RadiusLibraryUtils;
import org.keycloak.common.util.Time;
import org.keycloak.credential.CredentialModel;
import org.keycloak.util.JsonSerialization;

import javax.crypto.SecretKey;
import java.io.IOException;

public final class RadiusCredentialModel extends CredentialModel {
    public static final String TYPE = "radius-password";
    private final RadiusCredentialData credentialData;
    private final RadiusSecretData secretData;

    private RadiusCredentialModel(RadiusCredentialData credentialData,
                                  RadiusSecretData secretData) {
        super();
        this.credentialData = credentialData;
        this.secretData = secretData;
    }


    public static RadiusCredentialModel createFromCredentialModel(
            CredentialModel credentialModel) {
        try {
            RadiusCredentialData credentialData = JsonSerialization
                    .readValue(credentialModel.getCredentialData(), RadiusCredentialData.class);
            RadiusSecretData secretData = readable(JsonSerialization
                    .readValue(credentialModel.getSecretData(), RadiusSecretData.class));

            RadiusCredentialModel radiusCredentialModel = new RadiusCredentialModel(
                    credentialData, secretData);
            radiusCredentialModel.setUserLabel(credentialModel.getUserLabel());
            radiusCredentialModel.setCreatedDate(credentialModel.getCreatedDate());
            radiusCredentialModel.setType(TYPE);
            radiusCredentialModel.setId(credentialModel.getId());
            radiusCredentialModel.setSecretData(credentialModel.getSecretData());
            radiusCredentialModel.setCredentialData(credentialModel.getCredentialData());
            return radiusCredentialModel;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }

    }

    public static RadiusCredentialModel createFromValues(String password, String id) {
        RadiusCredentialData credentialData = new RadiusCredentialData();
        RadiusSecretData secretData = new RadiusSecretData(password);

        RadiusCredentialModel passwordCredentialModel = new RadiusCredentialModel(
                credentialData, secretData);
        passwordCredentialModel.setCredentialData(RadiusLibraryUtils
                .writeValueAsString(credentialData));
        passwordCredentialModel.setSecretData(RadiusLibraryUtils.writeValueAsString(
                new RadiusSecretData(CredentialCipher.seal(password, key()))));
        passwordCredentialModel.setType(TYPE);
        passwordCredentialModel.setId(id);
        // the age of the password counts from now; without a date it would count as expired
        passwordCredentialModel.setCreatedDate(Time.currentTimeMillis());
        return passwordCredentialModel;
    }

    /**
     * In memory the password itself; getSecretData() keeps what the database holds. The key
     * is only looked up for a password that is encrypted.
     */
    private static RadiusSecretData readable(RadiusSecretData stored) {
        return CredentialCipher.isSealed(stored.getPassword())
                ? new RadiusSecretData(CredentialCipher.open(stored.getPassword(), key()))
                : stored;
    }

    /**
     * Encrypts the password of a credential that version 1.x stored readable. The caller
     * writes the credential back.
     *
     * @return true if the credential was changed; false if it is encrypted already, or no key
     * is configured to encrypt it with
     */
    public static boolean sealStored(CredentialModel stored) {
        try {
            RadiusSecretData secret = JsonSerialization
                    .readValue(stored.getSecretData(), RadiusSecretData.class);
            String password = secret.getPassword();
            SecretKey key = key();
            if (password == null || CredentialCipher.isSealed(password) || key == null) {
                return false;
            }
            stored.setSecretData(RadiusLibraryUtils.writeValueAsString(
                    new RadiusSecretData(CredentialCipher.seal(password, key))));
            return true;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * @return true if a RADIUS password can be stored: the key that encrypts it is configured
     */
    public static boolean canStore() {
        return key() != null;
    }

    private static SecretKey key() {
        return RadiusConfigHelper.getConfig().getRadiusSettings().getCredentialKey();
    }

    public RadiusCredentialData getCredential() {
        return credentialData;
    }

    public RadiusSecretData getSecret() {
        return secretData;
    }
}
