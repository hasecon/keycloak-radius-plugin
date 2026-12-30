package com.github.vzakharchenko.radius.radius.client;

import com.github.vzakharchenko.radius.radius.wire.MessageAuthenticator;
import com.github.vzakharchenko.radius.radius.wire.RadiusWire;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import org.testng.annotations.Test;
import org.tinyradius.packet.AccessRequest;
import org.tinyradius.packet.RadiusPacket;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNull;

public class RadiusRequesterTest extends AbstractRadiusTest {

    private static final String SECRET = "requester-secret-0123456789";

    private AccessRequest request() {
        return new AccessRequest(realDictionary, 9, new byte[16], "alice", "alice-password");
    }

    @Test
    public void requestIsEncodedSentAndTheAnswerDecoded() throws Exception {
        try (DatagramSocket server = new DatagramSocket(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0))) {
            Thread thread = new Thread(() -> answerOnce(server));
            thread.start();
            RadiusPacket answer = RadiusRequester.request(new RadiusExchange(1, 2000), request(),
                    new RadiusRequester.Target(new InetSocketAddress(
                            InetAddress.getLoopbackAddress(), server.getLocalPort()), SECRET,
                            true));
            thread.join(3000);
            assertEquals(answer.getType(), RadiusWire.ACCESS_ACCEPT);
            assertEquals(answer.getIdentifier(), 9);
        }
    }

    private static void answerOnce(DatagramSocket server) {
        try {
            byte[] buffer = new byte[4096];
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
            server.receive(packet);
            byte[] request = Arrays.copyOf(buffer, packet.getLength());
            byte[] accept = new byte[RadiusWire.HEADER_LENGTH];
            accept[0] = RadiusWire.ACCESS_ACCEPT;
            accept[1] = request[1];
            RadiusWire.setLength(accept);
            byte[] signed = MessageAuthenticator.signResponse(accept,
                    RadiusWire.authenticator(request), SECRET.getBytes(StandardCharsets.UTF_8));
            server.send(new DatagramPacket(signed, signed.length, packet.getSocketAddress()));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    public void noAnswerIsNull() throws Exception {
        try (DatagramSocket server = new DatagramSocket(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0))) {
            assertNull(RadiusRequester.request(new RadiusExchange(1, 200), request(),
                    new RadiusRequester.Target(new InetSocketAddress(
                            InetAddress.getLoopbackAddress(), server.getLocalPort()), SECRET,
                            true)));
        }
    }

    @Override
    protected List<? extends Object> resetMock() {
        return List.of();
    }
}
