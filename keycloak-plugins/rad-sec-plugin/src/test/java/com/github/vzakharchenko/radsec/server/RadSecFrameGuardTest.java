package com.github.vzakharchenko.radsec.server;

import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.models.RadSecSettings;
import com.github.vzakharchenko.radius.radius.handlers.NasClientResolver;
import com.github.vzakharchenko.radius.radius.wire.MessageAuthenticator;
import com.github.vzakharchenko.radius.radius.wire.MessageAuthenticator.Verdict;
import com.github.vzakharchenko.radius.radius.wire.RadiusWire;
import com.github.vzakharchenko.radsec.test.RadSecPackets;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.Arrays;

import static com.github.vzakharchenko.radius.radius.wire.RadiusWire.ACCESS_ACCEPT;
import static com.github.vzakharchenko.radius.radius.wire.RadiusWire.ACCESS_REQUEST;
import static com.github.vzakharchenko.radius.radius.wire.RadiusWire.ACCOUNTING_RESPONSE;
import static com.github.vzakharchenko.radius.radius.wire.RadiusWire.MESSAGE_AUTHENTICATOR;
import static com.github.vzakharchenko.radius.radius.wire.RadiusWire.STATUS_SERVER;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

public class RadSecFrameGuardTest {

    private EmbeddedChannel channel;

    @BeforeMethod
    public void beforeMethods() {
        channel = new EmbeddedChannel(RadSecChannelInitializer.frameDecoder(),
                new RadSecFrameGuard());
        recognisedAs(RadSecPackets.client());
    }

    private void recognisedAs(NasClient client) {
        channel.attr(NasClientResolver.CHANNEL_CLIENT).set(client);
    }

    private byte[] received() {
        ByteBuf buffer = channel.readInbound();
        return buffer == null ? null : ByteBufUtil.getBytes(buffer);
    }

    private byte[] sent() {
        ByteBuf buffer = channel.readOutbound();
        return buffer == null ? null : ByteBufUtil.getBytes(buffer);
    }

    private static Verdict replyVerdict(byte[] reply, byte[] request) {
        return MessageAuthenticator.verify(reply, RadSecPackets.SECRET,
                RadiusWire.authenticator(request));
    }

    @Test
    public void requestOfARecognisedDeviceIsPassedOn() {
        byte[] request = RadSecPackets.signed(ACCESS_REQUEST, 7);
        channel.writeInbound(Unpooled.wrappedBuffer(request));
        assertEquals(received(), request);
        assertTrue(channel.isOpen());
    }

    /** K5: nothing is handled for a peer whose certificate was not recognised. */
    @Test
    public void packetOfAnUnrecognisedPeerClosesTheConnection() {
        recognisedAs(null);
        channel.writeInbound(Unpooled.wrappedBuffer(RadSecPackets.signed(ACCESS_REQUEST, 7)));
        assertNull(received());
        assertFalse(channel.isOpen());
    }

    /** H12: TCP delivers a stream; two packets may arrive as one piece. */
    @Test
    public void twoPacketsInOneSegmentAreBothHandled() {
        byte[] first = RadSecPackets.signed(ACCESS_REQUEST, 1);
        byte[] second = RadSecPackets.accounting(2);
        channel.writeInbound(Unpooled.wrappedBuffer(first, second));
        assertEquals(received(), first);
        assertEquals(received(), second);
        assertNull(received());
    }

    /** H12: ... and one packet may arrive in pieces. */
    @Test
    public void packetInPiecesIsHandledOnce() {
        byte[] request = RadSecPackets.signed(ACCESS_REQUEST, 3);
        channel.writeInbound(Unpooled.wrappedBuffer(Arrays.copyOfRange(request, 0, 3)));
        channel.writeInbound(Unpooled.wrappedBuffer(Arrays.copyOfRange(request, 3, 21)));
        assertNull(received());
        channel.writeInbound(Unpooled.wrappedBuffer(
                Arrays.copyOfRange(request, 21, request.length)));
        assertEquals(received(), request);
        assertNull(received());
    }

    @Test
    public void lengthThatCannotBeAPacketClosesTheConnection() {
        byte[] request = RadSecPackets.signed(ACCESS_REQUEST, 3);
        request[2] = 0;
        request[3] = 2;
        channel.writeInbound(Unpooled.wrappedBuffer(request));
        assertNull(received());
        assertFalse(channel.isOpen());
    }

    @Test
    public void lengthBeyondTheMaximumClosesTheConnection() {
        byte[] request = RadSecPackets.signed(ACCESS_REQUEST, 3);
        request[2] = (byte) 0xff;
        channel.writeInbound(Unpooled.wrappedBuffer(request));
        assertNull(received());
        assertFalse(channel.isOpen());
    }

    @Test
    public void wrongMessageAuthenticatorClosesTheConnection() {
        byte[] request = RadSecPackets.signed(ACCESS_REQUEST, 7);
        request[RadiusWire.HEADER_LENGTH + 5] ^= 0x55;
        channel.writeInbound(Unpooled.wrappedBuffer(request));
        assertNull(received());
        assertFalse(channel.isOpen());
    }

    @Test
    public void missingMessageAuthenticatorIsAcceptedUnlessTheClientMustSendIt() {
        byte[] request = RadSecPackets.plain(ACCESS_REQUEST, 7);
        channel.writeInbound(Unpooled.wrappedBuffer(request));
        assertEquals(received(), request);

        recognisedAs(NasClient.builder("strict").secret(RadSecSettings.FIXED_SECRET).build());
        channel.writeInbound(Unpooled.wrappedBuffer(RadSecPackets.plain(ACCESS_REQUEST, 8)));
        assertNull(received());
        assertFalse(channel.isOpen());
    }

    @Test
    public void accountingIsCheckedAgainstItsRequestAuthenticator() {
        byte[] request = RadSecPackets.accounting(9);
        channel.writeInbound(Unpooled.wrappedBuffer(request));
        assertEquals(received(), request);

        byte[] forged = RadSecPackets.accounting(10);
        forged[RadiusWire.AUTHENTICATOR_OFFSET] ^= 0x55;
        channel.writeInbound(Unpooled.wrappedBuffer(forged));
        assertNull(received());
        assertFalse(channel.isOpen());
    }

    @Test
    public void accountingIsRefusedWhenSwitchedOffForTheClient() {
        recognisedAs(NasClient.builder("no-accounting").secret(RadSecSettings.FIXED_SECRET)
                .requireMessageAuthenticator(false).accounting(false).build());
        channel.writeInbound(Unpooled.wrappedBuffer(RadSecPackets.accounting(9)));
        assertNull(received());
        assertFalse(channel.isOpen());
    }

    @Test
    public void otherPacketCodesAreRefused() {
        channel.writeInbound(Unpooled.wrappedBuffer(
                RadSecPackets.signed(RadiusWire.DISCONNECT_REQUEST, 9)));
        assertNull(received());
        assertFalse(channel.isOpen());
    }

    @Test
    public void statusServerIsAnsweredHere() {
        byte[] request = RadSecPackets.signed(STATUS_SERVER, 11);
        channel.writeInbound(Unpooled.wrappedBuffer(request));
        assertNull(received());
        byte[] reply = sent();
        assertNotNull(reply);
        assertEquals(RadiusWire.code(reply), ACCESS_ACCEPT);
        assertEquals(RadiusWire.identifier(reply), 11);
        assertEquals(replyVerdict(reply, request), Verdict.VALID);
    }

    @Test
    public void statusServerWithoutMessageAuthenticatorClosesTheConnection() {
        channel.writeInbound(Unpooled.wrappedBuffer(RadSecPackets.plain(STATUS_SERVER, 11)));
        assertNull(sent());
        assertFalse(channel.isOpen());
    }

    /** K4: the reply carries a Message-Authenticator, as its first attribute. */
    @Test
    public void accessReplyIsSignedWithMessageAuthenticatorFirst() {
        byte[] request = RadSecPackets.signed(ACCESS_REQUEST, 12);
        channel.writeInbound(Unpooled.wrappedBuffer(request));
        received();
        channel.writeOutbound(Unpooled.wrappedBuffer(
                RadSecPackets.reply(ACCESS_ACCEPT, request)));
        byte[] reply = sent();
        assertNotNull(reply);
        assertEquals(RadiusWire.indexOf(reply, MESSAGE_AUTHENTICATOR, RadiusWire.HEADER_LENGTH),
                RadiusWire.HEADER_LENGTH);
        assertEquals(replyVerdict(reply, request), Verdict.VALID);
    }

    @Test
    public void accountingReplyIsSentAsItIs() {
        byte[] request = RadSecPackets.accounting(13);
        channel.writeInbound(Unpooled.wrappedBuffer(request));
        received();
        byte[] encoded = RadSecPackets.reply(ACCOUNTING_RESPONSE, request);
        channel.writeOutbound(Unpooled.wrappedBuffer(encoded));
        assertEquals(sent(), encoded);
    }

    @Test
    public void replyThatNoRequestWaitsForIsNotSent() {
        byte[] request = RadSecPackets.signed(ACCESS_REQUEST, 14);
        try {
            channel.writeOutbound(Unpooled.wrappedBuffer(
                    RadSecPackets.reply(ACCESS_ACCEPT, request)));
        } catch (IllegalStateException e) {
            // EmbeddedChannel rethrows the failure of the write
        }
        assertNull(sent());
    }

    @Test
    public void everyRequestIsAnsweredOnce() {
        byte[] request = RadSecPackets.signed(ACCESS_REQUEST, 15);
        channel.writeInbound(Unpooled.wrappedBuffer(request));
        received();
        channel.writeOutbound(Unpooled.wrappedBuffer(
                RadSecPackets.reply(ACCESS_ACCEPT, request)));
        assertNotNull(sent());
        try {
            channel.writeOutbound(Unpooled.wrappedBuffer(
                    RadSecPackets.reply(ACCESS_ACCEPT, request)));
        } catch (IllegalStateException e) {
            // EmbeddedChannel rethrows the failure of the write
        }
        assertNull(sent());
    }
}
