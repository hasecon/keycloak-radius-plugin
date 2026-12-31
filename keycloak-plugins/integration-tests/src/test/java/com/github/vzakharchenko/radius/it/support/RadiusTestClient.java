package com.github.vzakharchenko.radius.it.support;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.*;

/**
 * Minimal RADIUS-over-UDP client for the integration tests. It signs requests and checks replies
 * itself, so a test can leave out or corrupt any part of a packet.
 */
public final class RadiusTestClient {

    /** What to do with the Message-Authenticator attribute of a request. */
    public enum MessageAuth { VALID, ABSENT, INVALID }

    /**
     * A reply and what the client could verify about it.
     *
     * @param packet                    the decoded reply
     * @param authenticatorValid        Response Authenticator matches (RFC 2865 section 3)
     * @param messageAuthenticatorValid null when the reply has no Message-Authenticator
     */
    public record Reply(RadiusTestPacket packet, boolean authenticatorValid,
                        Boolean messageAuthenticatorValid) {
        public int code() {
            return packet.code();
        }
    }

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final AtomicInteger NEXT_ID = new AtomicInteger(RANDOM.nextInt(256));
    private static final int BLOCK = 16;

    private final InetSocketAddress server;
    private final byte[] secret;
    private int timeoutMillis = 10_000;

    public RadiusTestClient(String host, int port, String sharedSecret) {
        this.server = new InetSocketAddress(host, port);
        this.secret = LogSecrets.sent("shared secret of a test client", sharedSecret)
                .getBytes(StandardCharsets.UTF_8);
    }

    public RadiusTestClient timeoutMillis(int millis) {
        this.timeoutMillis = millis;
        return this;
    }

    public RadiusTestClient withSecret(String otherSecret) {
        return new RadiusTestClient(server.getHostString(), server.getPort(), otherSecret)
                .timeoutMillis(timeoutMillis);
    }

    /** Access-Request with PAP, without Message-Authenticator and without extra attributes. */
    public RadiusTestPacket papRequest(String userName, String password) {
        byte[] requestAuthenticator = new byte[AUTHENTICATOR_LENGTH];
        RANDOM.nextBytes(requestAuthenticator);
        return new RadiusTestPacket(ACCESS_REQUEST, NEXT_ID.getAndIncrement() & 0xff)
                .authenticator(requestAuthenticator)
                .add(USER_NAME, userName)
                .add(USER_PASSWORD, encryptPap(LogSecrets.sent(
                        "password sent over RADIUS", password), requestAuthenticator))
                .add(NAS_IDENTIFIER, "integration-test-nas");
    }

    public RadiusTestPacket accountingRequest(String userName, int statusType, String sessionId) {
        return new RadiusTestPacket(ACCOUNTING_REQUEST, NEXT_ID.getAndIncrement() & 0xff)
                .add(USER_NAME, userName)
                .addInteger(ACCT_STATUS_TYPE, statusType)
                .add(ACCT_SESSION_ID, sessionId)
                .add(NAS_IDENTIFIER, "integration-test-nas");
    }

    /** Sends an Access-Request; returns null when the server does not answer in time. */
    public Reply sendAccessRequest(RadiusTestPacket request, MessageAuth messageAuth) {
        byte[] wire = encodeAccessRequest(request, messageAuth);
        return exchange(wire, request.authenticator());
    }

    /** Sends an Accounting-Request (RFC 2866); returns null when the server stays silent. */
    public Reply sendAccountingRequest(RadiusTestPacket request) {
        byte[] wire = encodeAccountingRequest(request);
        return exchange(wire, Arrays.copyOfRange(wire, AUTHENTICATOR_OFFSET,
                AUTHENTICATOR_OFFSET + AUTHENTICATOR_LENGTH));
    }

    /** @return the request with its Request Authenticator filled in */
    public byte[] encodeAccountingRequest(RadiusTestPacket request) {
        byte[] wire = request.authenticator(new byte[AUTHENTICATOR_LENGTH]).encode();
        byte[] requestAuthenticator = md5(wire, secret);
        System.arraycopy(requestAuthenticator, 0, wire, AUTHENTICATOR_OFFSET, AUTHENTICATOR_LENGTH);
        return wire;
    }

    /**
     * @return an Accounting-Request that also carries a Message-Authenticator, as devices and
     * proxies send it since BlastRADIUS: the HMAC over the packet with a zero authenticator,
     * then the Request Authenticator over the result
     */
    public byte[] encodeSignedAccountingRequest(RadiusTestPacket request) {
        RadiusTestPacket signed = new RadiusTestPacket(request.code(), request.identifier())
                .authenticator(new byte[AUTHENTICATOR_LENGTH])
                .add(MESSAGE_AUTHENTICATOR, new byte[BLOCK]);
        request.attributes().forEach(a -> signed.add(a.type(), a.value()));
        byte[] wire = signed.encode();
        System.arraycopy(hmacMd5(wire), 0, wire, HEADER_LENGTH + 2, BLOCK);
        System.arraycopy(md5(wire, secret), 0, wire, AUTHENTICATOR_OFFSET, AUTHENTICATOR_LENGTH);
        return wire;
    }

    /** Sends bytes as they are; for malformed-packet tests. */
    public Reply sendRaw(byte[] wire, byte[] requestAuthenticator) {
        return exchange(wire, requestAuthenticator);
    }

    public byte[] encodeAccessRequest(RadiusTestPacket request, MessageAuth messageAuth) {
        if (messageAuth == MessageAuth.ABSENT) {
            return request.encode();
        }
        RadiusTestPacket signed = new RadiusTestPacket(request.code(), request.identifier())
                .authenticator(request.authenticator())
                .add(MESSAGE_AUTHENTICATOR, new byte[BLOCK]);
        request.attributes().forEach(a -> signed.add(a.type(), a.value()));
        byte[] wire = signed.encode();
        byte[] mac = hmacMd5(wire);
        if (messageAuth == MessageAuth.INVALID) {
            mac[0] ^= 0x55;
        }
        // the Message-Authenticator value starts right after the header and its two-byte prefix
        System.arraycopy(mac, 0, wire, HEADER_LENGTH + 2, BLOCK);
        return wire;
    }

    /**
     * Sends the same bytes twice from one socket, as a device does when it retransmits. The
     * server recognises a retransmission by the address and port of the sender and the packet
     * identifier, so a copy from another socket would be a new request.
     *
     * @return both replies; an element is null when that copy got no answer in time
     */
    public List<Reply> retransmit(byte[] wire, byte[] requestAuthenticator, long pauseMillis) {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setSoTimeout(timeoutMillis);
            Reply first = exchange(socket, wire, requestAuthenticator);
            Thread.sleep(pauseMillis);
            return Arrays.asList(first, exchange(socket, wire, requestAuthenticator));
        } catch (IOException e) {
            throw new IllegalStateException("RADIUS exchange with " + server + " failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private Reply exchange(byte[] wire, byte[] requestAuthenticator) {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setSoTimeout(timeoutMillis);
            return exchange(socket, wire, requestAuthenticator);
        } catch (IOException e) {
            throw new IllegalStateException("RADIUS exchange with " + server + " failed", e);
        }
    }

    private Reply exchange(DatagramSocket socket, byte[] wire, byte[] requestAuthenticator)
            throws IOException {
        try {
            socket.send(new DatagramPacket(wire, wire.length, server));
            byte[] buffer = new byte[4096];
            DatagramPacket received = new DatagramPacket(buffer, buffer.length);
            socket.receive(received);
            return verify(buffer, received.getLength(), requestAuthenticator);
        } catch (SocketTimeoutException e) {
            return null;
        }
    }

    /** Checks a reply against the request it answers. */
    public Reply verify(byte[] buffer, int length, byte[] requestAuthenticator) {
        RadiusTestPacket reply = RadiusTestPacket.decode(buffer, length);
        byte[] wire = Arrays.copyOf(buffer, length);
        byte[] forHash = wire.clone();
        System.arraycopy(requestAuthenticator, 0, forHash, AUTHENTICATOR_OFFSET,
                AUTHENTICATOR_LENGTH);
        boolean authenticatorValid = MessageDigest.isEqual(md5(forHash, secret),
                reply.authenticator());
        return new Reply(reply, authenticatorValid,
                messageAuthenticatorValid(reply, forHash));
    }

    private Boolean messageAuthenticatorValid(RadiusTestPacket reply, byte[] wireWithRequestAuth) {
        if (reply.first(MESSAGE_AUTHENTICATOR) == null) {
            return null;
        }
        byte[] zeroed = wireWithRequestAuth.clone();
        int pos = HEADER_LENGTH;
        while (pos < zeroed.length) {
            int attributeLength = zeroed[pos + 1] & 0xff;
            if ((zeroed[pos] & 0xff) == MESSAGE_AUTHENTICATOR) {
                Arrays.fill(zeroed, pos + 2, pos + attributeLength, (byte) 0);
            }
            pos += attributeLength;
        }
        return MessageDigest.isEqual(hmacMd5(zeroed), reply.first(MESSAGE_AUTHENTICATOR).value());
    }

    /** User-Password hiding of RFC 2865 section 5.2. */
    private byte[] encryptPap(String password, byte[] requestAuthenticator) {
        byte[] plain = password.getBytes(StandardCharsets.UTF_8);
        int padded = Math.max(BLOCK, (plain.length + BLOCK - 1) / BLOCK * BLOCK);
        byte[] result = Arrays.copyOf(plain, padded);
        byte[] previous = requestAuthenticator;
        for (int offset = 0; offset < padded; offset += BLOCK) {
            byte[] mask = md5(secret, previous);
            for (int i = 0; i < BLOCK; i++) {
                result[offset + i] ^= mask[i];
            }
            previous = Arrays.copyOfRange(result, offset, offset + BLOCK);
        }
        return result;
    }

    private static byte[] md5(byte[] first, byte[] second) {
        try {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            digest.update(first);
            digest.update(second);
            return digest.digest();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private byte[] hmacMd5(byte[] data) {
        try {
            Mac mac = Mac.getInstance("HmacMD5");
            mac.init(new SecretKeySpec(secret, "HmacMD5"));
            return mac.doFinal(data);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
