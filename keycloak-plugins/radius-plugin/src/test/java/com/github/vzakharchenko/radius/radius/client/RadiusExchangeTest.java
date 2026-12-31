package com.github.vzakharchenko.radius.radius.client;

import com.github.vzakharchenko.radius.radius.wire.MessageAuthenticator;
import com.github.vzakharchenko.radius.radius.wire.RadiusDigests;
import com.github.vzakharchenko.radius.radius.wire.RadiusWire;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotEquals;
import static org.testng.Assert.assertTrue;

/**
 * The client side of the BlastRADIUS protection (K4): requests leave signed, and an answer is
 * only believed when it proves knowledge of the shared secret.
 */
public class RadiusExchangeTest {

    private static final byte[] SECRET = "exchange-secret-0123456789".getBytes(
            StandardCharsets.UTF_8);
    private static final byte[] OTHER_SECRET = "another-secret-0123456789".getBytes(
            StandardCharsets.UTF_8);
    private static final int ID = 42;

    private DatagramSocket server;
    private Thread serverThread;
    private final List<byte[]> received = new CopyOnWriteArrayList<>();
    private volatile Function<byte[], byte[]> responder;

    @BeforeMethod
    public void startServer() throws IOException {
        received.clear();
        responder = request -> null;
        server = new DatagramSocket(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
        serverThread = new Thread(() -> {
            byte[] buffer = new byte[4096];
            while (!server.isClosed()) {
                try {
                    DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                    server.receive(packet);
                    byte[] request = Arrays.copyOf(buffer, packet.getLength());
                    received.add(request);
                    byte[] answer = responder.apply(request);
                    if (answer != null) {
                        server.send(new DatagramPacket(answer, answer.length,
                                packet.getSocketAddress()));
                    }
                } catch (IOException e) {
                    return;
                }
            }
        }, "fake-radius-server");
        serverThread.setDaemon(true);
        serverThread.start();
    }

    @AfterMethod(alwaysRun = true)
    public void stopServer() throws InterruptedException {
        server.close();
        serverThread.join(2000);
    }

    private InetSocketAddress target() {
        return new InetSocketAddress(InetAddress.getLoopbackAddress(), server.getLocalPort());
    }

    private static byte[] packet(int code, byte[] authenticator, byte[]... attributes) {
        int length = RadiusWire.HEADER_LENGTH;
        for (byte[] attribute : attributes) {
            length += attribute.length;
        }
        byte[] packet = new byte[length];
        packet[0] = (byte) code;
        packet[1] = (byte) ID;
        System.arraycopy(authenticator, 0, packet, RadiusWire.AUTHENTICATOR_OFFSET, 16);
        int pos = RadiusWire.HEADER_LENGTH;
        for (byte[] attribute : attributes) {
            System.arraycopy(attribute, 0, packet, pos, attribute.length);
            pos += attribute.length;
        }
        RadiusWire.setLength(packet);
        return packet;
    }

    private static byte[] userName() {
        byte[] name = "alice".getBytes(StandardCharsets.UTF_8);
        byte[] attribute = new byte[name.length + 2];
        attribute[0] = 1;
        attribute[1] = (byte) attribute.length;
        System.arraycopy(name, 0, attribute, 2, name.length);
        return attribute;
    }

    private static byte[] accessRequest() {
        byte[] authenticator = new byte[16];
        Arrays.fill(authenticator, (byte) 7);
        return packet(RadiusWire.ACCESS_REQUEST, authenticator, userName());
    }

    /** A correct answer of a server that knows the secret, with Message-Authenticator. */
    private static byte[] signedAnswer(byte[] request, int code, byte[] secret) {
        return MessageAuthenticator.signResponse(packet(code, new byte[16]),
                RadiusWire.authenticator(request), secret);
    }

    /** An answer in the style of RFC 2865: Response Authenticator only. */
    private static byte[] plainAnswer(byte[] request, int code, byte[] secret) {
        byte[] answer = packet(code, new byte[16]);
        return RadiusWire.withAuthenticator(answer, RadiusDigests.responseAuthenticator(answer,
                RadiusWire.authenticator(request), secret));
    }

    private byte[] exchange(byte[] request, boolean requireMessageAuthenticator) {
        return new RadiusExchange(2, 300).exchange(target(), request, SECRET,
                requireMessageAuthenticator);
    }

    @Test
    public void accessRequestLeavesWithMessageAuthenticatorFirst() {
        responder = request -> signedAnswer(request, RadiusWire.ACCESS_ACCEPT, SECRET);
        byte[] answer = exchange(accessRequest(), true);
        assertEquals(RadiusWire.code(answer), RadiusWire.ACCESS_ACCEPT);
        byte[] sent = received.get(0);
        assertEquals(sent[RadiusWire.HEADER_LENGTH] & 0xff, RadiusWire.MESSAGE_AUTHENTICATOR,
                "Message-Authenticator must be the first attribute");
        assertEquals(MessageAuthenticator.verify(sent, SECRET, RadiusWire.authenticator(sent)),
                MessageAuthenticator.Verdict.VALID);
    }

    @Test
    public void answerWithoutMessageAuthenticatorIsIgnoredWhenRequired() {
        responder = request -> plainAnswer(request, RadiusWire.ACCESS_ACCEPT, SECRET);
        assertEquals(exchange(accessRequest(), true).length, 0);
        assertEquals(received.size(), 2, "the request is repeated when no answer is accepted");
    }

    @Test
    public void answerWithoutMessageAuthenticatorIsTakenWhenNotRequired() {
        responder = request -> plainAnswer(request, RadiusWire.ACCESS_REJECT, SECRET);
        assertEquals(RadiusWire.code(exchange(accessRequest(), false)), RadiusWire.ACCESS_REJECT);
    }

    @Test
    public void answerSignedWithAnotherSecretIsIgnored() {
        responder = request -> signedAnswer(request, RadiusWire.ACCESS_ACCEPT, OTHER_SECRET);
        assertEquals(exchange(accessRequest(), true).length, 0);
    }

    /** BlastRADIUS: a forged Accept with a right Response Authenticator but a wrong HMAC. */
    @Test
    public void answerWithForgedMessageAuthenticatorIsIgnoredEvenWhenNotRequired() {
        responder = request -> {
            byte[] answer = MessageAuthenticator.signFirst(
                    packet(RadiusWire.ACCESS_ACCEPT, new byte[16]), OTHER_SECRET,
                    RadiusWire.authenticator(request));
            return RadiusWire.withAuthenticator(answer, RadiusDigests.responseAuthenticator(
                    answer, RadiusWire.authenticator(request), SECRET));
        };
        assertEquals(exchange(accessRequest(), false).length, 0);
    }

    @Test
    public void answerWithAnotherIdentifierIsIgnored() {
        responder = request -> {
            byte[] answer = packet(RadiusWire.ACCESS_ACCEPT, new byte[16]);
            answer[1] = (byte) (ID + 1);
            return MessageAuthenticator.signResponse(answer, RadiusWire.authenticator(request),
                    SECRET);
        };
        assertEquals(exchange(accessRequest(), true).length, 0);
    }

    @Test
    public void answerOfTheWrongKindIsIgnored() {
        responder = request -> signedAnswer(request, RadiusWire.ACCOUNTING_RESPONSE, SECRET);
        assertEquals(exchange(accessRequest(), true).length, 0);
    }

    @Test
    public void malformedAnswerIsIgnored() {
        responder = request -> new byte[]{2, ID, 0, 3};
        assertEquals(exchange(accessRequest(), true).length, 0);
    }

    @Test
    public void silentServerGivesNoAnswerAfterAllAttempts() {
        assertEquals(exchange(accessRequest(), true).length, 0);
        assertEquals(received.size(), 2);
    }

    @Test
    public void accountingRequestGetsItsRequestAuthenticator() {
        responder = request -> plainAnswer(request, RadiusWire.ACCOUNTING_RESPONSE, SECRET);
        byte[] answer = exchange(packet(RadiusWire.ACCOUNTING_REQUEST, new byte[16],
                userName()), true);
        assertEquals(RadiusWire.code(answer), RadiusWire.ACCOUNTING_RESPONSE);
        byte[] sent = received.get(0);
        assertTrue(Arrays.equals(RadiusWire.authenticator(sent),
                RadiusDigests.hashedRequestAuthenticator(sent, SECRET)));
    }

    /** RFC 5176: Disconnect-Request with Message-Authenticator over a zero authenticator. */
    @Test
    public void disconnectRequestIsSigned() {
        responder = request -> plainAnswer(request, 41, SECRET);
        byte[] answer = exchange(packet(RadiusWire.DISCONNECT_REQUEST, new byte[16],
                userName()), true);
        assertEquals(RadiusWire.code(answer), 41);
        byte[] sent = received.get(0);
        assertEquals(MessageAuthenticator.verify(sent, SECRET, new byte[16]),
                MessageAuthenticator.Verdict.VALID);
        assertTrue(Arrays.equals(RadiusWire.authenticator(sent),
                RadiusDigests.hashedRequestAuthenticator(sent, SECRET)));
        assertNotEquals(RadiusWire.authenticator(sent), new byte[16]);
    }

    private static byte[] disconnectRequest() {
        return packet(RadiusWire.DISCONNECT_REQUEST, new byte[16], userName());
    }

    /**
     * RFC 5176 leaves Message-Authenticator optional in a Disconnect-ACK and NAK, and many
     * devices do not send it. Such an answer is taken, whatever the caller asked for: it is
     * authenticated by its Response Authenticator, and the attack that Message-Authenticator
     * stops (CVE-2024-3596) concerns the answers to an Access-Request.
     */
    @Test
    public void disconnectAnswerWithoutMessageAuthenticatorIsTaken() {
        responder = request -> plainAnswer(request, 41, SECRET);
        assertEquals(RadiusWire.code(exchange(disconnectRequest(), true)), 41);
        responder = request -> plainAnswer(request, 42, SECRET);
        assertEquals(RadiusWire.code(exchange(disconnectRequest(), false)), 42);
    }

    /** Without the secret of the device nobody can acknowledge a Disconnect-Request. */
    @Test
    public void disconnectAnswerWithAWrongResponseAuthenticatorIsIgnored() {
        responder = request -> plainAnswer(request, 41,
                "another-secret".getBytes(StandardCharsets.UTF_8));
        assertEquals(exchange(disconnectRequest(), false).length, 0);
        responder = request -> packet(41, new byte[16]);
        assertEquals(exchange(disconnectRequest(), false).length, 0);
    }

    /** A Message-Authenticator that is present must be right, also in a Disconnect-ACK. */
    @Test
    public void disconnectAnswerWithAForgedMessageAuthenticatorIsIgnored() {
        byte[] other = "another-secret".getBytes(StandardCharsets.UTF_8);
        responder = request -> {
            byte[] forged = MessageAuthenticator.signResponse(packet(41, new byte[16]),
                    RadiusWire.authenticator(request), other);
            return RadiusWire.withAuthenticator(forged, RadiusDigests.responseAuthenticator(
                    forged, RadiusWire.authenticator(request), SECRET));
        };
        assertEquals(exchange(disconnectRequest(), false).length, 0);
        responder = request -> signedAnswer(request, 41, SECRET);
        assertEquals(RadiusWire.code(exchange(disconnectRequest(), true)), 41);
    }

    @Test(expectedExceptions = IllegalArgumentException.class)
    public void aReplyCannotBeSentAsARequest() {
        RadiusExchange.sign(packet(RadiusWire.ACCESS_ACCEPT, new byte[16]), SECRET);
    }

    @Test
    public void unreachableServerGivesNoAnswer() {
        InetSocketAddress target = target();
        server.close();
        assertEquals(new RadiusExchange(1, 200).exchange(target, accessRequest(), SECRET,
                true).length, 0);
    }
}
