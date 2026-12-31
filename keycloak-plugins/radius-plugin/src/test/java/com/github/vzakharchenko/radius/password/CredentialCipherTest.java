package com.github.vzakharchenko.radius.password;

import com.github.vzakharchenko.radius.test.ModelBuilder;
import org.testng.annotations.Test;

import javax.crypto.SecretKey;
import java.util.Base64;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotEquals;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.expectThrows;

public class CredentialCipherTest {

    private static final String OTHER_KEY = Base64.getEncoder()
            .encodeToString(new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16,
                    17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32});

    private final SecretKey key = CredentialCipher.key(ModelBuilder.CREDENTIAL_KEY, null);

    @Test
    public void sealedPasswordCanBeOpenedWithTheSameKey() {
        String sealed = CredentialCipher.seal("pässword 1", key);
        assertTrue(CredentialCipher.isSealed(sealed));
        assertFalse(sealed.contains("pässword"));
        assertEquals(CredentialCipher.open(sealed, key), "pässword 1");
    }

    @Test
    public void theSamePasswordIsNeverStoredTheSameWayTwice() {
        assertNotEquals(CredentialCipher.seal("password", key),
                CredentialCipher.seal("password", key));
    }

    @Test
    public void passwordIsNotStoredWithoutAKey() {
        IllegalStateException e = expectThrows(IllegalStateException.class,
                () -> CredentialCipher.seal("password", null));
        assertTrue(e.getMessage().contains("credentialEncryptionKey"), e.getMessage());
    }

    @Test
    public void passwordFromBeforeEncryptionIsReadAsItIs() {
        assertFalse(CredentialCipher.isSealed("secret"));
        assertFalse(CredentialCipher.isSealed(null));
        assertEquals(CredentialCipher.open("secret", key), "secret");
        assertEquals(CredentialCipher.open("secret", null), "secret");
    }

    @Test
    public void sealedPasswordCannotBeReadWithoutTheKey() {
        String sealed = CredentialCipher.seal("password", key);
        expectThrows(IllegalStateException.class, () -> CredentialCipher.open(sealed, null));
    }

    @Test
    public void sealedPasswordCannotBeReadWithAnotherKey() {
        String sealed = CredentialCipher.seal("password", key);
        SecretKey other = CredentialCipher.key(OTHER_KEY, null);
        IllegalStateException e = expectThrows(IllegalStateException.class,
                () -> CredentialCipher.open(sealed, other));
        assertTrue(e.getMessage().contains("another key"), e.getMessage());
    }

    @Test
    public void changedCiphertextIsRefused() {
        String sealed = CredentialCipher.seal("password", key);
        byte[] data = Base64.getDecoder().decode(sealed.substring("enc:v1:".length()));
        data[data.length - 1] ^= 1;
        String changed = "enc:v1:" + Base64.getEncoder().encodeToString(data);
        expectThrows(IllegalStateException.class, () -> CredentialCipher.open(changed, key));
        expectThrows(IllegalStateException.class,
                () -> CredentialCipher.open("enc:v1:not base64!", key));
        expectThrows(IllegalStateException.class,
                () -> CredentialCipher.open("enc:v1:AAAA", key));
    }

    @Test
    public void noKeyConfiguredGivesNoKey() {
        assertNull(CredentialCipher.key(null, null));
        assertNull(CredentialCipher.key(" ", ""));
    }

    @Test
    public void environmentWinsOverTheFile() {
        SecretKey fromEnvironment = CredentialCipher.key(ModelBuilder.CREDENTIAL_KEY, OTHER_KEY);
        String sealed = CredentialCipher.seal("password", fromEnvironment);
        assertEquals(CredentialCipher.open(sealed, CredentialCipher.key(OTHER_KEY, null)),
                "password");
        expectThrows(IllegalStateException.class, () -> CredentialCipher.open(sealed, key));
    }

    @Test
    public void keyOfTheWrongLengthIsRefused() {
        String sixteenBytes = Base64.getEncoder().encodeToString(new byte[16]);
        IllegalStateException e = expectThrows(IllegalStateException.class,
                () -> CredentialCipher.key(sixteenBytes, null));
        assertTrue(e.getMessage().contains("openssl rand -base64 32"), e.getMessage());
        assertFalse(e.getMessage().contains(sixteenBytes), "the key must not be in the message");
    }

    @Test
    public void keyThatIsNotBase64IsRefused() {
        expectThrows(IllegalStateException.class,
                () -> CredentialCipher.key("not a key at all !!", null));
    }
}
