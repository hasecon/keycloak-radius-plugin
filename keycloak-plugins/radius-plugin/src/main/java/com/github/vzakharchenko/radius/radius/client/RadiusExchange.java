package com.github.vzakharchenko.radius.radius.client;

import com.github.vzakharchenko.radius.radius.wire.MessageAuthenticator;
import com.github.vzakharchenko.radius.radius.wire.RadiusDigests;
import com.github.vzakharchenko.radius.radius.wire.RadiusWire;
import org.jboss.logging.Logger;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.security.MessageDigest;
import java.util.Arrays;

/**
 * Sends one RADIUS request over UDP and waits for an answer that proves it comes from the
 * holder of the shared secret. Requests are signed here, on the bytes that go out, and answers
 * are checked here, on the bytes that came in:
 * <ul>
 * <li>Access-Request: Message-Authenticator as the first attribute (RFC 3579);</li>
 * <li>Disconnect- and CoA-Request: Message-Authenticator and Request Authenticator
 * (RFC 5176);</li>
 * <li>Accounting-Request: Request Authenticator (RFC 2866);</li>
 * <li>every answer: Response Authenticator, the identifier, a code that fits the request, and
 * Message-Authenticator when present or required.</li>
 * </ul>
 * An answer that fails a check is ignored, as if it never arrived.
 */
public final class RadiusExchange {

    private static final Logger LOGGER = Logger.getLogger(RadiusExchange.class);
    private static final int DEFAULT_ATTEMPTS = 3;
    private static final int DEFAULT_TIMEOUT_MILLIS = 3000;
    private static final int DISCONNECT_ACK = 41;
    private static final int DISCONNECT_NAK = 42;
    private static final int COA_ACK = 44;
    private static final int COA_NAK = 45;
    private static final long NANOS_PER_MILLI = 1_000_000L;

    private final int attempts;
    private final int timeoutMillis;

    public RadiusExchange(int attempts, int timeoutMillis) {
        this.attempts = attempts;
        this.timeoutMillis = timeoutMillis;
    }

    /** Three attempts of three seconds each. */
    public static RadiusExchange standard() {
        return new RadiusExchange(DEFAULT_ATTEMPTS, DEFAULT_TIMEOUT_MILLIS);
    }

    /**
     * Signs the request for the given secret.
     *
     * @param request an encoded request; an Access-Request carries its Request Authenticator
     * @throws IllegalArgumentException for a packet that is not a request this class knows
     */
    public static byte[] sign(byte[] request, byte[] secret) {
        int code = RadiusWire.code(request);
        if (code == RadiusWire.ACCESS_REQUEST || code == RadiusWire.STATUS_SERVER) {
            return MessageAuthenticator.signFirst(request, secret,
                    RadiusWire.authenticator(request));
        }
        if (code == RadiusWire.DISCONNECT_REQUEST || code == RadiusWire.COA_REQUEST) {
            return MessageAuthenticator.signHashedRequest(request, secret);
        }
        if (code == RadiusWire.ACCOUNTING_REQUEST) {
            return RadiusWire.withAuthenticator(request,
                    RadiusDigests.hashedRequestAuthenticator(request, secret));
        }
        throw new IllegalArgumentException("RADIUS code " + code + " is not a request");
    }

    /**
     * @param signedRequest                 the request as it was sent
     * @param datagram                      what came back
     * @param requireMessageAuthenticator true if an answer to an Access-Request must carry
     *                                      Message-Authenticator
     * @return the answer, or an empty array if it must be ignored
     */
    public static byte[] verifiedAnswer(byte[] signedRequest, byte[] datagram, byte[] secret,
                                        boolean requireMessageAuthenticator) {
        if (!RadiusWire.isWellFormed(datagram)) {
            return new byte[0];
        }
        byte[] answer = RadiusWire.trim(datagram);
        byte[] requestAuthenticator = RadiusWire.authenticator(signedRequest);
        boolean expected = RadiusWire.identifier(answer) == RadiusWire.identifier(signedRequest)
                && answers(RadiusWire.code(signedRequest), RadiusWire.code(answer))
                && MessageDigest.isEqual(RadiusWire.authenticator(answer),
                RadiusDigests.responseAuthenticator(answer, requestAuthenticator, secret));
        if (!expected) {
            return new byte[0];
        }
        MessageAuthenticator.Verdict verdict = MessageAuthenticator.verify(answer, secret,
                requestAuthenticator);
        boolean missing = verdict == MessageAuthenticator.Verdict.ABSENT
                && requireMessageAuthenticator
                && RadiusWire.code(signedRequest) == RadiusWire.ACCESS_REQUEST;
        return verdict == MessageAuthenticator.Verdict.INVALID || missing ? new byte[0] : answer;
    }

    private static boolean answers(int requestCode, int answerCode) {
        switch (requestCode) {
            case RadiusWire.ACCESS_REQUEST:
            case RadiusWire.STATUS_SERVER:
                return answerCode == RadiusWire.ACCESS_ACCEPT
                        || answerCode == RadiusWire.ACCESS_REJECT
                        || answerCode == RadiusWire.ACCESS_CHALLENGE;
            case RadiusWire.ACCOUNTING_REQUEST:
                return answerCode == RadiusWire.ACCOUNTING_RESPONSE;
            case RadiusWire.DISCONNECT_REQUEST:
                return answerCode == DISCONNECT_ACK || answerCode == DISCONNECT_NAK;
            case RadiusWire.COA_REQUEST:
                return answerCode == COA_ACK || answerCode == COA_NAK;
            default:
                return false;
        }
    }

    /**
     * Sends the request, repeating it when no acceptable answer arrives in time.
     *
     * @param request an encoded, not yet signed request
     * @return the verified answer, or an empty array when the server did not give one
     */
    public byte[] exchange(InetSocketAddress target, byte[] request, byte[] secret,
                           boolean requireMessageAuthenticator) {
        byte[] signed = sign(request, secret);
        // a connected socket only delivers datagrams that come from the target
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.connect(target);
            for (int attempt = 1; attempt <= attempts; attempt++) {
                byte[] answer = attempt(socket, signed, secret, requireMessageAuthenticator);
                if (answer.length > 0) {
                    return answer;
                }
            }
        } catch (IOException e) {
            // some exceptions, like the one for an unreachable port, have no message
            LOGGER.warnf("RADIUS request to %s failed: %s", target,
                    e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
        return new byte[0];
    }

    private byte[] attempt(DatagramSocket socket, byte[] signed, byte[] secret,
                           boolean requireMessageAuthenticator) throws IOException {
        long deadline = System.nanoTime() + timeoutMillis * NANOS_PER_MILLI;
        byte[] buffer = new byte[RadiusWire.MAX_LENGTH];
        try {
            socket.send(new DatagramPacket(signed, signed.length));
            long left = timeoutMillis;
            while (left > 0) {
                socket.setSoTimeout((int) left);
                DatagramPacket received = new DatagramPacket(buffer, buffer.length);
                socket.receive(received);
                byte[] answer = verifiedAnswer(signed, Arrays.copyOf(buffer,
                        received.getLength()), secret, requireMessageAuthenticator);
                if (answer.length > 0) {
                    return answer;
                }
                LOGGER.warnf("ignored an answer from %s that failed verification",
                        socket.getRemoteSocketAddress());
                left = (deadline - System.nanoTime()) / NANOS_PER_MILLI;
            }
        } catch (SocketTimeoutException e) {
            LOGGER.debugf("no answer from %s yet", socket.getRemoteSocketAddress());
        }
        return new byte[0];
    }
}
