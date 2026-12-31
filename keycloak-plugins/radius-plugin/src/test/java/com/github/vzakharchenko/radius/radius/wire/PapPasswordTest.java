package com.github.vzakharchenko.radius.radius.wire;

import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import org.tinyradius.packet.AccessRequest;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.expectThrows;

/**
 * The passwords are hidden by the library, whose encoder is right for every length; its
 * decoder is the one that fails. That FreeRADIUS agrees is checked in the integration tests.
 */
public class PapPasswordTest extends AbstractRadiusTest {

    private static final String SECRET = "pap-client-secret-0123456789";
    private static final byte[] SECRET_BYTES = SECRET.getBytes(StandardCharsets.UTF_8);

    private static String ofLength(int length) {
        StringBuilder password = new StringBuilder();
        for (int i = 0; i < length; i++) {
            password.append((char) ('a' + i % 26));
        }
        return password.toString();
    }

    private String hiddenAndRevealed(String password) {
        AccessRequest request = new AccessRequest(realDictionary, 7, null, "alice", password)
                .encodeRequest(SECRET);
        return PapPassword.reveal(request.getAttribute(PapPassword.USER_PASSWORD).getValue(),
                request.getAuthenticator(), SECRET_BYTES);
    }

    @DataProvider
    public Object[][] lengths() {
        return new Object[][]{{1}, {15}, {16}, {17}, {31}, {32}, {33}, {47}, {48}, {49}, {64},
                {100}, {127}, {128}};
    }

    @Test(dataProvider = "lengths")
    public void passwordOfEveryLengthIsRead(int length) {
        assertEquals(hiddenAndRevealed(ofLength(length)), ofLength(length));
    }

    @Test
    public void passwordWithCharactersOfSeveralBytesIsRead() {
        String password = "wachtwoord-met-één-€-teken-en-nog-wat-tekst";
        assertEquals(hiddenAndRevealed(password), password);
    }

    @Test
    public void otherSecretGivesAnotherPassword() {
        AccessRequest request = new AccessRequest(realDictionary, 7, null, "alice",
                ofLength(40)).encodeRequest(SECRET);
        String revealed = PapPassword.reveal(
                request.getAttribute(PapPassword.USER_PASSWORD).getValue(),
                request.getAuthenticator(), "another-secret-0123456789".getBytes(
                        StandardCharsets.UTF_8));
        assertEquals(revealed.equals(ofLength(40)), false);
    }

    @DataProvider
    public Object[][] malformed() {
        return new Object[][]{{0}, {5}, {15}, {17}, {40}, {144}};
    }

    @Test(dataProvider = "malformed")
    public void valueThatIsNotOneToEightBlocksIsRefused(int length) {
        IllegalArgumentException refused = expectThrows(IllegalArgumentException.class,
                () -> PapPassword.reveal(new byte[length], new byte[16], SECRET_BYTES));
        assertEquals(refused.getMessage(), "Malformed User-Password attribute");
    }

    /** A password of zero bytes only cannot be told from padding; it must not become empty. */
    @Test
    public void passwordOfZeroBytesMatchesNothing() {
        byte[] authenticator = new byte[16];
        Arrays.fill(authenticator, (byte) 3);
        // hiding 16 zero bytes gives the mask itself
        byte[] hidden = RadiusDigests.md5(SECRET_BYTES, authenticator);
        String revealed = PapPassword.reveal(hidden, authenticator, SECRET_BYTES);
        assertEquals(revealed.length(), 16);
        assertEquals(revealed.chars().allMatch(c -> c == 0), true);
    }
}
