package com.github.vzakharchenko.radsec.codec;

import com.github.vzakharchenko.radius.models.RadSecSettings;
import com.github.vzakharchenko.radius.radius.wire.RadiusWire;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import com.github.vzakharchenko.radsec.test.RadSecPackets;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.tinyradius.packet.AccessRequest;
import org.tinyradius.packet.AccountingRequest;
import org.tinyradius.packet.PacketEncoder;
import org.tinyradius.packet.RadiusPacket;
import org.tinyradius.server.RequestCtx;

import java.net.InetSocketAddress;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

public class RadSecCodecTest extends AbstractRadiusTest {

    private EmbeddedChannel channel;

    @BeforeMethod
    public void beforeMethods() {
        channel = new EmbeddedChannel(new RadSecCodec(new PacketEncoder(realDictionary))) {
            @Override
            protected java.net.SocketAddress remoteAddress0() {
                return new InetSocketAddress("192.0.2.10", 40000);
            }
        };
    }

    @Test
    public void accountingRequestBecomesARequestWithTheFixedSecret() {
        channel.writeInbound(Unpooled.wrappedBuffer(RadSecPackets.accounting(5)));
        RequestCtx request = channel.readInbound();
        assertNotNull(request);
        assertTrue(request.getRequest() instanceof AccountingRequest);
        assertEquals(request.getRequest().getIdentifier(), 5);
        assertEquals(request.getEndpoint().getSecret(), RadSecSettings.FIXED_SECRET);
        assertEquals(request.getEndpoint().getAddress().getHostString(), "192.0.2.10");
    }

    @Test
    public void accountingRequestWithAWrongAuthenticatorClosesTheConnection() {
        byte[] forged = RadSecPackets.accounting(5);
        forged[RadiusWire.AUTHENTICATOR_OFFSET] ^= 0x55;
        channel.writeInbound(Unpooled.wrappedBuffer(forged));
        assertNull(channel.readInbound());
        assertFalse(channel.isOpen());
    }

    @Test
    public void replyIsEncodedForTheRequestItAnswers() throws Exception {
        channel.writeInbound(Unpooled.wrappedBuffer(RadSecPackets.accounting(6)));
        RequestCtx request = channel.readInbound();
        RadiusPacket answer = new RadiusPacket(realDictionary, RadiusWire.ACCOUNTING_RESPONSE, 6);
        channel.writeOutbound(request.withResponse(answer));
        ByteBuf encoded = channel.readOutbound();
        byte[] reply = ByteBufUtil.getBytes(encoded);
        assertEquals(RadiusWire.code(reply), RadiusWire.ACCOUNTING_RESPONSE);
        assertEquals(RadiusWire.identifier(reply), 6);
        assertEquals(reply, RadSecPackets.reply(RadiusWire.ACCOUNTING_RESPONSE,
                ByteBufUtil.getBytes(new PacketEncoder(realDictionary)
                        .toByteBuf(request.getRequest()))));
    }

    @Test
    public void accessRequestIsDecoded() throws Exception {
        AccessRequest sent = new AccessRequest(realDictionary, 7, null);
        sent.setUserName("alice");
        sent.setUserPassword("alice-Password-1");
        ByteBuf wire = new PacketEncoder(realDictionary)
                .toByteBuf(sent.encodeRequest(RadSecSettings.FIXED_SECRET));
        channel.writeInbound(wire);
        RequestCtx request = channel.readInbound();
        assertNotNull(request);
        assertTrue(request.getRequest() instanceof AccessRequest);
        assertEquals(((AccessRequest) request.getRequest()).getUserPassword(),
                "alice-Password-1");
    }

    /** More than two blocks of 16 bytes: the library cannot read such a password. */
    @Test
    public void passwordOfThreeBlocksIsDecoded() throws Exception {
        String password = "a-passphrase-that-needs-three-blocks-of-16-bytes";
        AccessRequest sent = new AccessRequest(realDictionary, 8, null);
        sent.setUserName("alice");
        sent.setUserPassword(password);
        channel.writeInbound(new PacketEncoder(realDictionary)
                .toByteBuf(sent.encodeRequest(RadSecSettings.FIXED_SECRET)));
        RequestCtx request = channel.readInbound();
        assertNotNull(request, "the connection was closed instead");
        assertEquals(((AccessRequest) request.getRequest()).getUserPassword(), password);
        assertTrue(channel.isOpen());
    }
}
