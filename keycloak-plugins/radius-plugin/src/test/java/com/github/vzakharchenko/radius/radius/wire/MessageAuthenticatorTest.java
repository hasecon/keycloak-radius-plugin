package com.github.vzakharchenko.radius.radius.wire;

import com.github.vzakharchenko.radius.radius.wire.MessageAuthenticator.Verdict;
import org.testng.annotations.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;

import static com.github.vzakharchenko.radius.radius.wire.RadiusWire.HEADER_LENGTH;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.expectThrows;

public class MessageAuthenticatorTest {

    private static final byte[] SECRET = "wire-test-secret-0123456789".getBytes(
            StandardCharsets.UTF_8);
    private static final byte[] REQUEST_AUTH = HexFormat.of()
            .parseHex("000102030405060708090a0b0c0d0e0f");

    /** Builds a packet by hand, independent of the code under test. */
    static byte[] packet(int code, int id, byte[] authenticator, byte[]... attributes) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int length = HEADER_LENGTH + Arrays.stream(attributes).mapToInt(a -> a.length).sum();
        out.write(code);
        out.write(id);
        out.write(length >>> 8);
        out.write(length);
        out.writeBytes(authenticator);
        for (byte[] attribute : attributes) {
            out.writeBytes(attribute);
        }
        return out.toByteArray();
    }

    static byte[] attribute(int type, byte[] value) {
        byte[] attribute = new byte[value.length + 2];
        attribute[0] = (byte) type;
        attribute[1] = (byte) attribute.length;
        System.arraycopy(value, 0, attribute, 2, value.length);
        return attribute;
    }

    static byte[] attribute(int type, String value) {
        return attribute(type, value.getBytes(StandardCharsets.UTF_8));
    }

    /** Reference HMAC-MD5 over a packet whose Message-Authenticator value starts at offset. */
    private static byte[] referenceMac(byte[] packetWithZeroedValue) throws Exception {
        Mac mac = Mac.getInstance("HmacMD5");
        mac.init(new SecretKeySpec(SECRET, "HmacMD5"));
        return mac.doFinal(packetWithZeroedValue);
    }

    @Test
    public void signFirstPutsTheAttributeInFront() throws Exception {
        byte[] reply = packet(2, 7, new byte[16], attribute(18, "hello"), attribute(25, "cls"));
        byte[] signed = MessageAuthenticator.signFirst(reply, SECRET, REQUEST_AUTH);

        assertEquals(signed.length, reply.length + 18);
        assertEquals(signed[HEADER_LENGTH] & 0xff, 80);
        assertEquals(signed[HEADER_LENGTH + 1], 18);
        assertTrue(RadiusWire.isWellFormed(signed), "length field and framing must be right");
        // the other attributes follow unchanged and in order
        assertEquals(Arrays.copyOfRange(signed, HEADER_LENGTH + 18, signed.length),
                Arrays.copyOfRange(reply, HEADER_LENGTH, reply.length));

        byte[] expectedInput = signed.clone();
        Arrays.fill(expectedInput, HEADER_LENGTH + 2, HEADER_LENGTH + 18, (byte) 0);
        assertEquals(Arrays.copyOfRange(signed, HEADER_LENGTH + 2, HEADER_LENGTH + 18),
                referenceMac(expectedInput));
        assertEquals(MessageAuthenticator.verify(signed, SECRET, REQUEST_AUTH), Verdict.VALID);
    }

    @Test
    public void signResponseAlsoSetsTheResponseAuthenticator() throws Exception {
        byte[] reply = packet(3, 9, new byte[16], attribute(18, "no"));
        byte[] signed = MessageAuthenticator.signResponse(reply, REQUEST_AUTH, SECRET);

        MessageDigest md5 = MessageDigest.getInstance("MD5");
        md5.update(RadiusWire.withAuthenticator(signed, REQUEST_AUTH));
        md5.update(SECRET);
        assertEquals(RadiusWire.authenticator(signed), md5.digest());
        // a client checks the HMAC with the Request Authenticator in place
        assertEquals(MessageAuthenticator.verify(signed, SECRET, REQUEST_AUTH), Verdict.VALID);
    }

    @Test
    public void existingMessageAuthenticatorIsReplacedNotDuplicated() {
        byte[] reply = packet(2, 7, new byte[16], attribute(18, "a"),
                attribute(80, new byte[16]), attribute(25, "b"));
        byte[] signed = MessageAuthenticator.signFirst(reply, SECRET, REQUEST_AUTH);
        assertEquals(signed.length, reply.length);
        assertEquals(RadiusWire.indexOf(signed, 80, HEADER_LENGTH), HEADER_LENGTH);
        assertEquals(RadiusWire.indexOf(signed, 80, HEADER_LENGTH + 18), -1);
        assertEquals(MessageAuthenticator.verify(signed, SECRET, REQUEST_AUTH), Verdict.VALID);
    }

    @Test
    public void verifyTellsAbsentFromInvalid() {
        byte[] request = packet(1, 1, REQUEST_AUTH, attribute(1, "alice"));
        assertEquals(MessageAuthenticator.verify(request, SECRET, REQUEST_AUTH), Verdict.ABSENT);

        byte[] signed = MessageAuthenticator.signFirst(request, SECRET, REQUEST_AUTH);
        assertEquals(MessageAuthenticator.verify(signed, SECRET, REQUEST_AUTH), Verdict.VALID);

        byte[] otherSecret = "another-secret-0123456789".getBytes(StandardCharsets.UTF_8);
        assertEquals(MessageAuthenticator.verify(signed, otherSecret, REQUEST_AUTH),
                Verdict.INVALID);

        byte[] tampered = signed.clone();
        tampered[tampered.length - 1] ^= 1;
        assertEquals(MessageAuthenticator.verify(tampered, SECRET, REQUEST_AUTH),
                Verdict.INVALID);

        byte[] otherAuthenticator = new byte[16];
        assertEquals(MessageAuthenticator.verify(signed, SECRET, otherAuthenticator),
                Verdict.INVALID);
    }

    @Test
    public void twoOrMisSizedMessageAuthenticatorsAreInvalid() {
        byte[] twice = packet(1, 1, REQUEST_AUTH, attribute(80, new byte[16]),
                attribute(80, new byte[16]));
        assertEquals(MessageAuthenticator.verify(twice, SECRET, REQUEST_AUTH), Verdict.INVALID);
        byte[] tooShort = packet(1, 1, REQUEST_AUTH, attribute(80, new byte[8]));
        assertEquals(MessageAuthenticator.verify(tooShort, SECRET, REQUEST_AUTH),
                Verdict.INVALID);
    }

    @Test
    public void hashedRequestIsSignedOverAZeroAuthenticator() throws Exception {
        byte[] disconnect = packet(40, 3, new byte[16], attribute(1, "alice"));
        byte[] signed = MessageAuthenticator.signHashedRequest(disconnect, SECRET);

        assertEquals(MessageAuthenticator.verify(signed, SECRET, new byte[16]), Verdict.VALID);
        MessageDigest md5 = MessageDigest.getInstance("MD5");
        md5.update(RadiusWire.withAuthenticator(signed, new byte[16]));
        md5.update(SECRET);
        assertEquals(RadiusWire.authenticator(signed), md5.digest());
    }

    @Test
    public void noRoomForTheAttributeIsAnError() {
        byte[][] attributes = new byte[17][];
        Arrays.fill(attributes, attribute(18, new byte[250]));
        attributes[16] = attribute(18, new byte[28]);
        // 4082 bytes: a valid packet, but 18 more would pass the 4096 byte maximum
        byte[] full = packet(2, 1, new byte[16], attributes);
        assertTrue(RadiusWire.isWellFormed(full));
        assertTrue(full.length + 18 > RadiusWire.MAX_LENGTH);
        expectThrows(IllegalArgumentException.class,
                () -> MessageAuthenticator.signFirst(full, SECRET, REQUEST_AUTH));
    }

    @Test
    public void framingIsChecked() {
        byte[] good = packet(1, 1, REQUEST_AUTH, attribute(1, "alice"));
        assertTrue(RadiusWire.isWellFormed(good));
        assertEquals(RadiusWire.trim(good), good);
        // padding after the length field is cut off (RFC 2865 section 3)
        byte[] padded = Arrays.copyOf(good, good.length + 5);
        assertTrue(RadiusWire.isWellFormed(padded));
        assertEquals(RadiusWire.trim(padded), good);

        assertFalse(RadiusWire.isWellFormed(null));
        assertFalse(RadiusWire.isWellFormed(new byte[19]));
        assertFalse(RadiusWire.isWellFormed(Arrays.copyOf(good, good.length - 1)),
                "shorter than its length field");
        byte[] zeroLengthAttribute = good.clone();
        zeroLengthAttribute[HEADER_LENGTH + 1] = 0;
        assertFalse(RadiusWire.isWellFormed(zeroLengthAttribute));
        byte[] overrun = good.clone();
        overrun[HEADER_LENGTH + 1] = (byte) 200;
        assertFalse(RadiusWire.isWellFormed(overrun));
        byte[] lengthBelowHeader = good.clone();
        lengthBelowHeader[2] = 0;
        lengthBelowHeader[3] = 10;
        assertFalse(RadiusWire.isWellFormed(lengthBelowHeader));
        assertFalse(RadiusWire.isWellFormed(packet(1, 1, REQUEST_AUTH, new byte[]{1})));
        assertFalse(RadiusWire.hasAttribute(good, 80));
        assertTrue(RadiusWire.hasAttribute(good, 1));
    }
}
