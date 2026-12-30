package com.github.vzakharchenko.radius.radius.server;

import com.github.vzakharchenko.radius.models.CidrRange;
import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.models.RadiusServerSettings;
import com.github.vzakharchenko.radius.radius.server.RadiusDatagramGuard.Port;
import com.github.vzakharchenko.radius.radius.wire.MessageAuthenticator;
import com.github.vzakharchenko.radius.radius.wire.MessageAuthenticator.Verdict;
import com.github.vzakharchenko.radius.radius.wire.RadiusDigests;
import com.github.vzakharchenko.radius.radius.wire.RadiusWire;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import com.github.vzakharchenko.radius.test.ModelBuilder;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.channel.socket.DatagramPacket;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.expectThrows;

/**
 * K4 (BlastRADIUS) and H8 (work before integrity check, no duplicate detection), on the bytes
 * that go over the wire.
 */
public class RadiusDatagramGuardTest extends AbstractRadiusTest {

    private static final String STRICT_SECRET = "strict-client-secret-0123456789";
    private static final String LENIENT_SECRET = "lenient-client-secret-0123456789";
    private static final InetSocketAddress LOCAL = new InetSocketAddress("10.0.0.254", 1812);
    private static final InetSocketAddress STRICT = new InetSocketAddress("10.0.0.1", 40001);
    private static final InetSocketAddress LENIENT = new InetSocketAddress("10.0.0.2", 40002);
    private static final InetSocketAddress NO_ACCOUNTING =
            new InetSocketAddress("10.0.0.3", 40003);
    private static final InetSocketAddress STRANGER = new InetSocketAddress("192.0.2.66", 4000);
    private static final byte[] REQUEST_AUTH = new byte[]{9, 8, 7, 6, 5, 4, 3, 2, 1, 0, 1, 2, 3,
            4, 5, 6};

    private final AtomicLong nanos = new AtomicLong();
    private EmbeddedChannel auth;
    private EmbeddedChannel accounting;

    @BeforeMethod
    public void beforeMethod() {
        RadiusServerSettings settings = ModelBuilder.createRadiusServerSettings();
        settings.setNasClients(List.of(
                client("strict", STRICT, STRICT_SECRET).build(),
                client("lenient", LENIENT, LENIENT_SECRET)
                        .requireMessageAuthenticator(false).build(),
                client("no-accounting", NO_ACCOUNTING, STRICT_SECRET).accounting(false)
                        .build()));
        when(configuration.getRadiusSettings()).thenReturn(settings);
        nanos.set(0);
        auth = new EmbeddedChannel(new RadiusDatagramGuard(Port.AUTHENTICATION,
                new RequestCache(4, 30, nanos::get)));
        accounting = new EmbeddedChannel(new RadiusDatagramGuard(Port.ACCOUNTING,
                new RequestCache(4, 30, nanos::get)));
    }

    private static NasClient.Builder client(String name, InetSocketAddress address,
                                            String secret) {
        return NasClient.builder(name).secret(secret).addresses(List.of(
                CidrRange.parse(address.getAddress().getHostAddress())));
    }

    private static byte[] bytes(String secret) {
        return secret.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] attribute(int type, String value) {
        byte[] text = value.getBytes(StandardCharsets.UTF_8);
        byte[] attribute = new byte[text.length + 2];
        attribute[0] = (byte) type;
        attribute[1] = (byte) attribute.length;
        System.arraycopy(text, 0, attribute, 2, text.length);
        return attribute;
    }

    private static byte[] packet(int code, int id, byte[] authenticator, byte[]... attributes) {
        int length = 20;
        for (byte[] attribute : attributes) {
            length += attribute.length;
        }
        byte[] packet = new byte[length];
        packet[0] = (byte) code;
        packet[1] = (byte) id;
        packet[2] = (byte) (length >>> 8);
        packet[3] = (byte) length;
        System.arraycopy(authenticator, 0, packet, 4, 16);
        int pos = 20;
        for (byte[] attribute : attributes) {
            System.arraycopy(attribute, 0, packet, pos, attribute.length);
            pos += attribute.length;
        }
        return packet;
    }

    private static byte[] accessRequest(int id) {
        return packet(1, id, REQUEST_AUTH, attribute(1, "alice"));
    }

    private static byte[] signedAccessRequest(int id, String secret) {
        return MessageAuthenticator.signFirst(accessRequest(id), bytes(secret), REQUEST_AUTH);
    }

    /** A reply as the RADIUS library encodes it: Response Authenticator, no HMAC. */
    private static byte[] libraryReply(int code, int id, String secret, byte[] requestAuth) {
        byte[] reply = packet(code, id, new byte[16], attribute(18, "from the library"));
        return RadiusWire.withAuthenticator(reply,
                RadiusDigests.responseAuthenticator(reply, requestAuth, bytes(secret)));
    }

    /** @return what the guard passed on to the RADIUS library, or null if it dropped it */
    private static byte[] receive(EmbeddedChannel channel, InetSocketAddress from, byte[] data) {
        channel.writeInbound(new DatagramPacket(Unpooled.wrappedBuffer(data), LOCAL, from));
        DatagramPacket passed = channel.readInbound();
        return passed == null ? null : release(passed);
    }

    /** @return what the guard put on the wire */
    private static byte[] send(EmbeddedChannel channel, InetSocketAddress to, byte[] data) {
        channel.writeOutbound(new DatagramPacket(Unpooled.wrappedBuffer(data), to, LOCAL));
        return sent(channel);
    }

    private static byte[] sent(EmbeddedChannel channel) {
        DatagramPacket written = channel.readOutbound();
        return written == null ? null : release(written);
    }

    private static byte[] release(DatagramPacket datagram) {
        byte[] data = ByteBufUtil.getBytes(datagram.content());
        datagram.release();
        return data;
    }

    @Test
    public void unknownSenderIsDropped() {
        assertNull(receive(auth, STRANGER, signedAccessRequest(1, STRICT_SECRET)));
    }

    @Test
    public void malformedPacketIsDropped() {
        byte[] request = signedAccessRequest(1, STRICT_SECRET);
        request[21] = 0; // attribute length zero
        assertNull(receive(auth, STRICT, request));
        assertNull(receive(auth, STRICT, new byte[5]));
    }

    @Test
    public void accessRequestNeedsMessageAuthenticator() {
        assertNull(receive(auth, STRICT, accessRequest(1)), "absent");
        assertNull(receive(auth, STRICT, signedAccessRequest(2, LENIENT_SECRET)),
                "signed with another secret");
        assertNotNull(receive(auth, STRICT, signedAccessRequest(3, STRICT_SECRET)));
    }

    @Test
    public void lenientClientMayOmitItButNotGetItWrong() {
        assertNotNull(receive(auth, LENIENT, accessRequest(1)));
        assertNull(receive(auth, LENIENT, signedAccessRequest(2, STRICT_SECRET)));
        byte[] withProxyState = packet(1, 3, REQUEST_AUTH, attribute(1, "alice"),
                attribute(33, "state"));
        assertNull(receive(auth, LENIENT, withProxyState),
                "Proxy-State without Message-Authenticator is the BlastRADIUS vector");
    }

    @Test
    public void eachPortTakesOnlyItsOwnRequests() {
        byte[] accountingRequest = accountingRequest(1, STRICT_SECRET);
        assertNull(receive(auth, STRICT, accountingRequest));
        assertNull(receive(accounting, STRICT, signedAccessRequest(2, STRICT_SECRET)));
        assertNull(receive(auth, STRICT, packet(2, 3, REQUEST_AUTH)), "a reply is no request");
    }

    private static byte[] accountingRequest(int id, String secret) {
        byte[] request = packet(4, id, new byte[16], attribute(1, "alice"));
        return RadiusWire.withAuthenticator(request,
                RadiusDigests.hashedRequestAuthenticator(request, bytes(secret)));
    }

    @Test
    public void accountingRequestNeedsTheRightAuthenticator() {
        assertNotNull(receive(accounting, STRICT, accountingRequest(1, STRICT_SECRET)));
        assertNull(receive(accounting, STRICT, accountingRequest(2, LENIENT_SECRET)));
        assertNull(receive(accounting, NO_ACCOUNTING, accountingRequest(3, STRICT_SECRET)),
                "accounting is switched off for this client");
    }

    @Test
    public void accountingResponseIsSentAsItIs() {
        byte[] request = accountingRequest(1, STRICT_SECRET);
        receive(accounting, STRICT, request);
        byte[] reply = libraryReply(5, 1, STRICT_SECRET, RadiusWire.authenticator(request));
        assertEquals(send(accounting, STRICT, reply), reply);
    }

    @Test
    public void replyCarriesMessageAuthenticatorFirst() {
        receive(auth, STRICT, signedAccessRequest(7, STRICT_SECRET));
        byte[] reply = send(auth, STRICT, libraryReply(2, 7, STRICT_SECRET, REQUEST_AUTH));

        assertEquals(reply[20] & 0xff, 80, "Message-Authenticator must be the first attribute");
        assertEquals(MessageAuthenticator.verify(reply, bytes(STRICT_SECRET), REQUEST_AUTH),
                Verdict.VALID);
        assertEquals(RadiusWire.authenticator(reply), RadiusDigests.responseAuthenticator(reply,
                REQUEST_AUTH, bytes(STRICT_SECRET)));
        assertEquals(RadiusWire.code(reply), 2);
        assertEquals(RadiusWire.identifier(reply), 7);
    }

    @Test
    public void rejectAndChallengeAreSignedToo() {
        receive(auth, LENIENT, accessRequest(1));
        byte[] reject = send(auth, LENIENT, libraryReply(3, 1, LENIENT_SECRET, REQUEST_AUTH));
        assertEquals(reject[20] & 0xff, 80);
        receive(auth, LENIENT, accessRequest(2));
        byte[] challenge = send(auth, LENIENT,
                libraryReply(11, 2, LENIENT_SECRET, REQUEST_AUTH));
        assertEquals(MessageAuthenticator.verify(challenge, bytes(LENIENT_SECRET),
                REQUEST_AUTH), Verdict.VALID);
    }

    @Test
    public void retransmissionIsNotHandledTwice() {
        byte[] request = signedAccessRequest(7, STRICT_SECRET);
        assertNotNull(receive(auth, STRICT, request));
        assertNull(receive(auth, STRICT, request), "still being handled: ignore");
        assertNull(sent(auth));

        byte[] reply = send(auth, STRICT, libraryReply(2, 7, STRICT_SECRET, REQUEST_AUTH));
        assertNull(receive(auth, STRICT, request), "answered: do not handle again");
        assertEquals(sent(auth), reply, "the reply that was sent is sent again");
    }

    @Test
    public void sameIdentifierFromAnotherPortIsAnotherRequest() {
        byte[] request = signedAccessRequest(7, STRICT_SECRET);
        assertNotNull(receive(auth, STRICT, request));
        assertNotNull(receive(auth, new InetSocketAddress(STRICT.getAddress(), 40009), request));
    }

    @Test
    public void retransmissionIsForgottenAfterTheCacheLifetime() {
        byte[] request = signedAccessRequest(7, STRICT_SECRET);
        assertNotNull(receive(auth, STRICT, request));
        nanos.addAndGet(31_000_000_000L);
        assertNotNull(receive(auth, STRICT, request));
    }

    /** The reply to an old request must never be turned into the reply to a newer one. */
    @Test
    public void staleReplyIsNotSentForAReusedIdentifier() {
        receive(auth, STRICT, signedAccessRequest(7, STRICT_SECRET));
        byte[] newerAuthenticator = new byte[16];
        newerAuthenticator[0] = 42;
        byte[] newer = MessageAuthenticator.signFirst(
                packet(1, 7, newerAuthenticator, attribute(1, "mallory")),
                bytes(STRICT_SECRET), newerAuthenticator);
        assertNotNull(receive(auth, STRICT, newer));

        byte[] acceptForOldRequest = libraryReply(2, 7, STRICT_SECRET, REQUEST_AUTH);
        expectThrows(IllegalStateException.class, () -> send(auth, STRICT, acceptForOldRequest));
        assertNull(sent(auth));
    }

    @Test
    public void replyWithoutAKnownRequestIsNotSent() {
        expectThrows(IllegalStateException.class,
                () -> send(auth, STRICT, libraryReply(2, 99, STRICT_SECRET, REQUEST_AUTH)));
        assertNull(sent(auth));
    }

    @Test
    public void cacheIsBounded() {
        RequestCache cache = new RequestCache(4, 30, nanos::get);
        for (int id = 0; id < 50; id++) {
            cache.begin(STRICT, accessRequest(id), bytes(STRICT_SECRET));
        }
        assertEquals(cache.size(), 4);
        assertNull(cache.find(STRICT, 0));
        assertNotNull(cache.find(STRICT, 49));
    }

    @Test
    public void statusServerIsAnsweredByTheGuardItself() {
        byte[] status = MessageAuthenticator.signFirst(packet(12, 5, REQUEST_AUTH),
                bytes(STRICT_SECRET), REQUEST_AUTH);
        assertNull(receive(auth, STRICT, status), "not passed on to the library");
        byte[] reply = sent(auth);
        assertEquals(RadiusWire.code(reply), 2);
        assertEquals(RadiusWire.identifier(reply), 5);
        assertEquals(MessageAuthenticator.verify(reply, bytes(STRICT_SECRET), REQUEST_AUTH),
                Verdict.VALID);
        assertEquals(RadiusWire.authenticator(reply), RadiusDigests.responseAuthenticator(reply,
                REQUEST_AUTH, bytes(STRICT_SECRET)));

        assertNull(receive(accounting, STRICT, status.clone()));
        assertEquals(RadiusWire.code(sent(accounting)), 5);
    }

    @Test
    public void statusServerWithoutMessageAuthenticatorIsDropped() {
        assertNull(receive(auth, LENIENT, packet(12, 5, REQUEST_AUTH)));
        assertNull(sent(auth));
    }

    @Override
    protected List<? extends Object> resetMock() {
        return List.of();
    }

    private static UnansweredRequest unanswered(byte[] request) {
        return UnansweredRequest.from(STRICT, RadiusWire.identifier(request),
                RadiusWire.authenticator(request));
    }

    /**
     * A request that was dropped, or could not be handled, gets no reply. The device sends it
     * again, and that retransmission must be handled: it is not a repeat of a request that is
     * still in progress.
     */
    @Test
    public void unansweredRequestIsHandledWhenItIsSentAgain() {
        byte[] request = signedAccessRequest(7, STRICT_SECRET);
        assertNotNull(receive(auth, STRICT, request));
        assertNull(receive(auth, STRICT, request), "in progress: ignore");

        auth.writeOutbound(unanswered(request));
        assertNull(sent(auth), "nothing goes to the device");
        assertNotNull(receive(auth, STRICT, request), "handled as a new request");
    }

    @Test
    public void answeredRequestStaysOnRecord() {
        byte[] request = signedAccessRequest(7, STRICT_SECRET);
        assertNotNull(receive(auth, STRICT, request));
        byte[] reply = send(auth, STRICT, libraryReply(2, 7, STRICT_SECRET, REQUEST_AUTH));

        auth.writeOutbound(unanswered(request));
        assertNull(receive(auth, STRICT, request), "not handled twice");
        assertEquals(sent(auth), reply);
    }

    @Test
    public void newerRequestWithTheSameIdentifierStaysOnRecord() {
        byte[] older = signedAccessRequest(7, STRICT_SECRET);
        byte[] otherAuth = REQUEST_AUTH.clone();
        otherAuth[0] ^= 0x55;
        byte[] newer = MessageAuthenticator.signFirst(packet(1, 7, otherAuth,
                attribute(1, "alice")), bytes(STRICT_SECRET), otherAuth);
        assertNotNull(receive(auth, STRICT, older));
        assertNotNull(receive(auth, STRICT, newer));

        auth.writeOutbound(unanswered(older));
        assertNull(receive(auth, STRICT, newer), "the newer request is still in progress");
    }
}
