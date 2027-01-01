package com.github.vzakharchenko.radius.radius.wire;

import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import org.testng.annotations.Test;
import org.tinyradius.attribute.Attributes;
import org.tinyradius.attribute.VendorSpecificAttribute;
import org.tinyradius.packet.AccessRequest;
import org.tinyradius.packet.AccountingRequest;
import org.tinyradius.packet.PacketEncoder;
import org.tinyradius.packet.RadiusPacket;
import org.tinyradius.packet.RadiusPackets;
import org.tinyradius.util.RadiusPacketException;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.expectThrows;

/**
 * The plugin writes packets itself; the bytes must be the ones the library writes.
 */
public class PacketBytesTest extends AbstractRadiusTest {

    private static final String SECRET = "packet-bytes-secret-0123456789abc";
    private static final int ACCESS_ACCEPT = 2;
    private static final int ACCOUNTING_RESPONSE = 5;
    private static final int MICROSOFT = 311;
    private static final int MS_MPPE_SEND_KEY = 16;
    private static final int MS_MPPE_RECV_KEY = 17;
    private static final int REPLY_MESSAGE = 18;
    private static final int CLASS = 25;

    private static byte[] authenticator(int seed) {
        byte[] authenticator = new byte[RadiusWire.AUTHENTICATOR_LENGTH];
        java.util.Arrays.fill(authenticator, (byte) seed);
        return authenticator;
    }

    private byte[] byTheLibrary(RadiusPacket packet) throws RadiusPacketException {
        ByteBuf buffer = new PacketEncoder(realDictionary).toByteBuf(packet);
        try {
            return ByteBufUtil.getBytes(buffer);
        } finally {
            buffer.release();
        }
    }

    private RadiusPacket accept() {
        RadiusPacket accept = RadiusPackets.create(realDictionary, ACCESS_ACCEPT, 200);
        accept.addAttribute(Attributes.createAttribute(realDictionary, -1, REPLY_MESSAGE,
                "welcome, Zoë".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        accept.addAttribute(Attributes.createAttribute(realDictionary, -1, CLASS,
                new byte[48]));
        accept.addAttribute(Attributes.createAttribute(realDictionary, MICROSOFT,
                MS_MPPE_SEND_KEY, new byte[34]));
        accept.addAttribute(Attributes.createAttribute(realDictionary, MICROSOFT,
                MS_MPPE_RECV_KEY, new byte[34]));
        return accept;
    }

    @Test
    public void aReplyIsWrittenAsTheLibraryWritesIt() throws Exception {
        RadiusPacket accept = accept();
        assertTrue(accept.getAttributes().stream()
                .anyMatch(VendorSpecificAttribute.class::isInstance));

        assertEquals(PacketBytes.reply(accept, authenticator(7), SECRET),
                byTheLibrary(accept.encodeResponse(SECRET, authenticator(7))));
    }

    @Test
    public void aReplyWithoutAttributesIsWrittenAsTheLibraryWritesIt() throws Exception {
        RadiusPacket response = RadiusPackets.create(realDictionary, ACCOUNTING_RESPONSE, 0);

        byte[] bytes = PacketBytes.reply(response, authenticator(9), SECRET);

        assertEquals(bytes, byTheLibrary(response.encodeResponse(SECRET, authenticator(9))));
        assertEquals(bytes.length, RadiusWire.HEADER_LENGTH);
    }

    @Test
    public void aRequestIsWrittenAsTheLibraryWritesIt() throws Exception {
        RadiusPacket login = new AccessRequest(realDictionary, 255, null, "alice",
                "a-passphrase-of-more-than-one-block").encodeRequest(SECRET);
        assertEquals(PacketBytes.request(login), byTheLibrary(login));

        AccountingRequest start = new AccountingRequest(realDictionary, 1, null, "alice",
                AccountingRequest.ACCT_STATUS_TYPE_START);
        RadiusPacket accounting = start.encodeRequest(SECRET);
        assertEquals(PacketBytes.request(accounting), byTheLibrary(accounting));
    }

    /**
     * Why this class is there: what the library takes from Netty's unpooled allocator to
     * write a packet, it never gives back, so Netty's count of it only rises.
     */
    @Test
    public void noBufferOfNettyIsLeftBehind() throws Exception {
        RadiusPacket accept = accept();
        long before = UnpooledByteBufAllocator.DEFAULT.metric().usedHeapMemory();

        for (int i = 0; i < 100; i++) {
            PacketBytes.reply(accept, authenticator(i), SECRET);
        }
        assertEquals(UnpooledByteBufAllocator.DEFAULT.metric().usedHeapMemory(), before);

        byTheLibrary(accept.encodeResponse(SECRET, authenticator(1)));
        assertTrue(UnpooledByteBufAllocator.DEFAULT.metric().usedHeapMemory() > before,
                "the library gives its buffers back now: PacketBytes may not be needed");
    }

    @Test
    public void aPacketThatIsTooLongIsRefused() {
        RadiusPacket accept = RadiusPackets.create(realDictionary, ACCESS_ACCEPT, 1);
        for (int i = 0; i < 17; i++) {
            accept.addAttribute(Attributes.createAttribute(realDictionary, -1, REPLY_MESSAGE,
                    new byte[253]));
        }
        expectThrows(IllegalArgumentException.class,
                () -> PacketBytes.reply(accept, authenticator(1), SECRET));
    }

    @Test
    public void aReplyNeedsASecretAndTheAuthenticatorOfTheRequest() {
        RadiusPacket accept = accept();
        expectThrows(IllegalArgumentException.class,
                () -> PacketBytes.reply(accept, authenticator(1), ""));
        expectThrows(IllegalArgumentException.class,
                () -> PacketBytes.reply(accept, authenticator(1), null));
        expectThrows(IllegalArgumentException.class,
                () -> PacketBytes.reply(accept, new byte[4], SECRET));
        expectThrows(IllegalArgumentException.class,
                () -> PacketBytes.reply(accept, null, SECRET));
    }

    @Test
    public void aRequestNeedsItsAuthenticator() {
        expectThrows(IllegalArgumentException.class,
                () -> PacketBytes.request(new AccessRequest(realDictionary, 1, null)));
    }

    @Test
    public void aVendorAttributeWithoutContentIsRefused() {
        RadiusPacket accept = RadiusPackets.create(realDictionary, ACCESS_ACCEPT, 1,
                authenticator(1),
                java.util.List.of(new VendorSpecificAttribute(realDictionary, MICROSOFT)));
        expectThrows(IllegalArgumentException.class,
                () -> PacketBytes.reply(accept, authenticator(1), SECRET));
    }
}
