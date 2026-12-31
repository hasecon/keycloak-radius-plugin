package com.github.vzakharchenko.radius.radius.server;

import com.github.vzakharchenko.radius.models.CidrRange;
import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.models.RadiusServerSettings;
import com.github.vzakharchenko.radius.radius.handlers.KeycloakSecretProvider;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import com.github.vzakharchenko.radius.test.ModelBuilder;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.channel.socket.DatagramPacket;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.tinyradius.packet.AccessRequest;
import org.tinyradius.packet.PacketEncoder;
import org.tinyradius.packet.PacketType;
import org.tinyradius.packet.RadiusPacket;
import org.tinyradius.server.RequestCtx;
import org.tinyradius.server.ResponseCtx;
import org.tinyradius.util.RadiusEndpoint;

import java.net.InetSocketAddress;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

/**
 * The codec between the guard and the handlers. That it writes no packet to the log is
 * checked on the log of the integration tests.
 */
public class RadiusDatagramCodecTest extends AbstractRadiusTest {

    private static final String SECRET = "codec-client-secret-0123456789";
    private static final InetSocketAddress LOCAL = new InetSocketAddress("10.0.0.254", 1812);
    private static final InetSocketAddress DEVICE = new InetSocketAddress("10.0.0.1", 40001);
    private static final InetSocketAddress STRANGER = new InetSocketAddress("192.0.2.66", 4000);
    private static final int REPLY_MESSAGE = 18;

    private PacketEncoder packetEncoder;
    private EmbeddedChannel channel;

    @BeforeMethod
    public void beforeMethod() {
        RadiusServerSettings settings = ModelBuilder.createRadiusServerSettings();
        settings.setNasClients(List.of(NasClient.builder("device").secret(SECRET).addresses(
                List.of(CidrRange.parse(DEVICE.getAddress().getHostAddress()))).build()));
        when(configuration.getRadiusSettings()).thenReturn(settings);
        packetEncoder = new PacketEncoder(realDictionary);
        channel = new EmbeddedChannel(
                new RadiusDatagramCodec(packetEncoder, new KeycloakSecretProvider()));
    }

    private DatagramPacket login(InetSocketAddress sender) throws Exception {
        RadiusPacket request = new AccessRequest(realDictionary, 7, null, "alice",
                "alice-password").encodeRequest(SECRET);
        return packetEncoder.toDatagram(request, LOCAL, sender);
    }

    @Test
    public void requestOfAConfiguredDeviceReachesTheHandlers() throws Exception {
        channel.writeInbound(login(DEVICE));

        RequestCtx request = channel.readInbound();
        assertNotNull(request);
        assertEquals(request.getRequest().getIdentifier(), 7);
        assertEquals(((AccessRequest) request.getRequest()).getUserName(), "alice");
        assertEquals(request.getEndpoint().getAddress(), DEVICE);
        assertEquals(request.getEndpoint().getSecret(), SECRET);
        assertNull(channel.readOutbound());
    }

    /** More than two blocks of 16 bytes: the library cannot read such a password. */
    @Test
    public void passwordOfThreeBlocksReachesTheHandlers() throws Exception {
        String password = "a-passphrase-that-needs-three-blocks-of-16-bytes";
        RadiusPacket sent = new AccessRequest(realDictionary, 8, null, "alice", password)
                .encodeRequest(SECRET);
        channel.writeInbound(packetEncoder.toDatagram(sent, LOCAL, DEVICE));

        RequestCtx request = channel.readInbound();
        assertNotNull(request, "no request for the handlers");
        assertEquals(((AccessRequest) request.getRequest()).getUserPassword(), password);
        assertNull(channel.readOutbound());
    }

    @Test
    public void packetOfAnUnknownSenderIsIgnored() throws Exception {
        channel.writeInbound(login(STRANGER));

        assertNull(channel.readInbound());
        assertNull(channel.readOutbound());
    }

    @Test
    public void packetThatCannotBeReadIsReportedToTheGuard() {
        byte[] authenticator = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16};
        // an Access-Request whose User-Password is too short to be one
        byte[] wire = ByteBufUtil.decodeHexDump("0109001b" + ByteBufUtil.hexDump(authenticator)
                + "0207" + "6162636465");

        channel.writeInbound(new DatagramPacket(Unpooled.wrappedBuffer(wire), LOCAL, DEVICE));

        assertNull(channel.readInbound());
        UnansweredRequest unanswered = channel.readOutbound();
        assertNotNull(unanswered, "the guard keeps waiting for a reply");
        assertEquals(unanswered.getPeer(), DEVICE);
        assertEquals(unanswered.getIdentifier(), 9);
        assertTrue(unanswered.isFor(authenticator));
    }

    private ResponseCtx reply(RadiusPacket response) {
        RadiusPacket request = new AccessRequest(realDictionary, 7, new byte[16]);
        return new ResponseCtx(request, new RadiusEndpoint(DEVICE, SECRET), response);
    }

    @Test
    public void replyGoesToThePeerOfTheRequest() {
        channel.writeOutbound(reply(
                new RadiusPacket(realDictionary, PacketType.ACCESS_ACCEPT, 7)));

        DatagramPacket datagram = channel.readOutbound();
        assertNotNull(datagram);
        assertEquals(datagram.recipient(), DEVICE);
        byte[] wire = ByteBufUtil.getBytes(datagram.content());
        assertEquals(wire[0], PacketType.ACCESS_ACCEPT);
        assertEquals(wire[1], 7);
        datagram.release();
    }

    @Test
    public void replyThatCannotBeWrittenIsReportedToTheGuard() {
        RadiusPacket tooLong = new RadiusPacket(realDictionary, PacketType.ACCESS_ACCEPT, 7);
        for (int i = 0; i < 20; i++) {
            tooLong.addAttribute(org.tinyradius.attribute.Attributes.createAttribute(
                    realDictionary, -1, REPLY_MESSAGE, new byte[250]));
        }

        channel.writeOutbound(reply(tooLong));

        UnansweredRequest unanswered = channel.readOutbound();
        assertNotNull(unanswered, "the guard keeps waiting for a reply");
        assertEquals(unanswered.getPeer(), DEVICE);
        assertEquals(unanswered.getIdentifier(), 7);
    }
}
