package com.github.vzakharchenko.radius;

import com.github.vzakharchenko.radius.radius.handlers.protocols.mschapv2.MSCHAPHelper;
import org.testng.annotations.Test;

import java.security.Provider;
import java.security.Security;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.expectThrows;

/** H7: the legacy crypto must fail closed, compare in constant time and use unbiased randoms. */
public class CryptoHardeningTest {

    private static final byte[] USER = "user".getBytes(UTF_8);
    private static final byte[] PASSWORD = "the-real-password".getBytes(UTF_8);

    /**
     * Where DES is not available (a FIPS-only JVM, for one) the computed NT-Response used to
     * stay all zeros, so a client that sent zeros was accepted without knowing the password.
     */
    @Test
    public void msChapV2DoesNotAcceptAZeroResponseWhenDesIsUnavailable() {
        byte[] challenge = new byte[16];
        byte[] forgedResponse = new byte[50]; // NT-Response (bytes 26..49) all zero
        List<Provider> removed = new ArrayList<>();
        List<Integer> positions = new ArrayList<>();
        Provider[] all = Security.getProviders();
        for (int i = 0; i < all.length; i++) {
            if (all[i].getService("Cipher", "DES") != null) {
                removed.add(all[i]);
                positions.add(i + 1);
            }
        }
        assertFalse(removed.isEmpty(), "this JVM has no DES provider to take away");
        removed.forEach(provider -> Security.removeProvider(provider.getName()));
        try {
            expectThrows(IllegalStateException.class, () ->
                    MSCHAPHelper.verifyMSCHAPv2(USER, PASSWORD, challenge, forgedResponse));
        } finally {
            for (int i = 0; i < removed.size(); i++) {
                Security.insertProviderAt(removed.get(i), positions.get(i));
            }
        }
    }

    @Test
    public void msChapV2StillRejectsAZeroResponseWithDes() throws Exception {
        assertFalse(MSCHAPHelper.verifyMSCHAPv2(USER, PASSWORD, new byte[16], new byte[50]));
    }

    @Test
    public void generatedPasswordsUseEveryCharacterEquallyOften() {
        Map<Character, Integer> counts = new HashMap<>();
        for (int i = 0; i < 50_000; i++) {
            for (char c : RadiusHelper.generatePassword().toCharArray()) {
                counts.merge(c, 1, Integer::sum);
            }
        }
        int min = counts.values().stream().mapToInt(Integer::intValue).min().orElseThrow();
        int max = counts.values().stream().mapToInt(Integer::intValue).max().orElseThrow();
        // 700 000 draws over 59 characters: a fair generator stays within a few percent,
        // "byte modulo 59" is off by 25 percent and more
        assertTrue(max < min * 1.15, "biased alphabet: least used " + min + ", most used " + max);
    }

    @Test
    public void generatedPasswordHasTheDocumentedLength() {
        assertEquals(RadiusHelper.generatePassword().length(), RadiusHelper.MAX_PASSWORD_SIZE);
    }

    /** RFC 2548: the salt has its top bit set and must not repeat within a packet. */
    @Test
    public void mppeKeySaltIsWideEnoughNotToRepeat() {
        Set<Integer> salts = new HashSet<>();
        byte[] key = new byte[16];
        byte[] secret = "shared-secret".getBytes(UTF_8);
        for (int i = 0; i < 20_000; i++) {
            byte[] encoded = MSCHAPHelper.generateEncryptedMPPEPassword(key, 1024, secret,
                    new byte[16]);
            assertTrue((encoded[0] & 0x80) != 0, "salt without the top bit");
            salts.add(((encoded[0] & 0xff) << 8) | (encoded[1] & 0xff));
        }
        // 11 random bits can give 2048 different salts at most; 15 bits give 32768
        assertTrue(salts.size() > 8_000, "only " + salts.size() + " different salts");
    }

    @Test
    public void constantTimeEqualsComparesContent() {
        assertTrue(RadiusHelper.constantTimeEquals("abc", "abc"));
        assertFalse(RadiusHelper.constantTimeEquals("abc", "abd"));
        assertFalse(RadiusHelper.constantTimeEquals("abc", "abcd"));
        assertFalse(RadiusHelper.constantTimeEquals(null, "abc"));
        assertFalse(RadiusHelper.constantTimeEquals("abc", null));
        assertFalse(RadiusHelper.constantTimeEquals(null, null));
    }
}
