package com.github.vzakharchenko.radius.password;

import com.github.vzakharchenko.radius.models.RadiusServerSettings;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import com.github.vzakharchenko.radius.test.ModelBuilder;
import org.keycloak.credential.CredentialModel;
import org.testng.AssertJUnit;
import org.testng.annotations.Test;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.expectThrows;

public class RadiusCredentialModelTest extends AbstractRadiusTest {
    @Test
    public void testCreateFromCredentialModel() {
        RadiusCredentialModel fromCredentialModel = RadiusCredentialModel
                .createFromCredentialModel(
                        ModelBuilder.createCredentialModel());
        assertNotNull(fromCredentialModel.getSecret());
        assertNotNull(fromCredentialModel.getCredential());
        AssertJUnit.assertEquals(fromCredentialModel.getSecret().getPassword(), "secret");
    }

    @Test
    public void testCreateFromValues() {
        RadiusCredentialModel fromCredentialModel = RadiusCredentialModel
                .createFromValues(
                        "111", "1");
        assertNotNull(fromCredentialModel.getSecret());
        assertNotNull(fromCredentialModel.getCredential());
        AssertJUnit.assertEquals(fromCredentialModel.getSecret().getPassword(), "111");
    }

    @Test(expectedExceptions = IllegalStateException.class)
    public void testCreateFromCredentialModelFail() {
        RadiusCredentialModel fromCredentialModel = RadiusCredentialModel
                .createFromCredentialModel(
                        ModelBuilder.createCredentialModel(null, "{sdfsd"));
        assertNotNull(fromCredentialModel.getSecret());
        assertNotNull(fromCredentialModel.getCredential());
        AssertJUnit.assertEquals(fromCredentialModel.getSecret().getPassword(), "secret");
    }

    @Test
    public void newPasswordIsStoredEncrypted() {
        RadiusCredentialModel created = RadiusCredentialModel.createFromValues("pass-1", "1");
        assertFalse(created.getSecretData().contains("pass-1"), created.getSecretData());
        assertTrue(created.getSecretData().contains("enc:v1:"), created.getSecretData());
        assertNotNull(created.getCreatedDate());
        // what is stored is read back as the password
        CredentialModel stored = ModelBuilder.createCredentialModel(1L,
                created.getSecretData());
        assertEquals(RadiusCredentialModel.createFromCredentialModel(stored)
                .getSecret().getPassword(), "pass-1");
    }

    @Test
    public void encryptedPasswordIsNotReadWithoutTheKey() {
        RadiusCredentialModel created = RadiusCredentialModel.createFromValues("pass-1", "1");
        CredentialModel stored = ModelBuilder.createCredentialModel(1L,
                created.getSecretData());
        RadiusServerSettings noKey = ModelBuilder.createRadiusServerSettings();
        noKey.setCredentialKey(null);
        when(configuration.getRadiusSettings()).thenReturn(noKey);
        expectThrows(IllegalStateException.class,
                () -> RadiusCredentialModel.createFromCredentialModel(stored));
    }

    @Test
    public void passwordIsNotStoredWithoutTheKey() {
        RadiusServerSettings noKey = ModelBuilder.createRadiusServerSettings();
        noKey.setCredentialKey(null);
        when(configuration.getRadiusSettings()).thenReturn(noKey);
        expectThrows(IllegalStateException.class,
                () -> RadiusCredentialModel.createFromValues("pass-1", "1"));
    }

    @Override
    protected List<? extends Object> resetMock() {
        return null;
    }
}
