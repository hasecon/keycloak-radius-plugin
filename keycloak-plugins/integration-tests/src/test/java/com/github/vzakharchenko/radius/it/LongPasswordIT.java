package com.github.vzakharchenko.radius.it;

import com.github.vzakharchenko.radius.it.support.RadiusTestClient;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.MessageAuth;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.Reply;
import org.testng.annotations.Test;

import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.ACCESS_ACCEPT;
import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.ACCESS_REJECT;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertTrue;

/**
 * PAP hides a password in blocks of 16 bytes, at most eight of them (RFC 2865 section 5.2).
 * The library reads the first two blocks only and fails on a third: a password of more than
 * 32 bytes, or a shorter one with an OTP code behind it, got no answer at all.
 */
public class LongPasswordIT extends AbstractRadiusIT {

    private static final String NORA = "nora";
    /** 48 bytes: three blocks. */
    private static final String NORA_PASSWORD = "nora-Passphrase-that-is-longer-than-two-blocks-1";

    private Reply login(String user, String password) {
        RadiusTestClient client = env().authClient();
        Reply reply = client.sendAccessRequest(client.papRequest(user, password),
                MessageAuth.VALID);
        assertNotNull(reply, "no reply from the RADIUS server");
        assertTrue(reply.authenticatorValid(), "Response Authenticator does not verify");
        return reply;
    }

    @Test
    public void passwordOfThreeBlocksIsAccepted() {
        assertEquals(NORA_PASSWORD.length(), 48);
        assertEquals(login(NORA, NORA_PASSWORD).code(), ACCESS_ACCEPT);
    }

    /** The same login through FreeRADIUS' radclient: an implementation we did not write. */
    @Test
    public void radclientLogsInWithAPasswordOfThreeBlocks() {
        String output = env().radclient("User-Name=" + NORA + ",User-Password=" + NORA_PASSWORD);
        assertTrue(output.contains("Received Access-Accept"), output);
    }

    @Test
    public void wrongPasswordOfThreeBlocksIsRejected() {
        String wrong = NORA_PASSWORD.substring(0, 47) + "2";
        assertEquals(login(NORA, wrong).code(), ACCESS_REJECT);
    }

    /** One byte more than two blocks: the shortest password that needs a third. */
    @Test
    public void wrongPasswordOf33BytesIsRejected() {
        assertEquals(login(NORA, "x".repeat(33)).code(), ACCESS_REJECT);
    }

    /** 128 bytes is the longest password the attribute can hold. */
    @Test
    public void wrongPasswordOfTheLongestLengthIsRejected() {
        assertEquals(login(ALICE, "long-wrong-password-".repeat(7).substring(0, 128)).code(),
                ACCESS_REJECT);
    }
}
