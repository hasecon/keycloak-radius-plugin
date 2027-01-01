package com.github.vzakharchenko.radius.radius.server;

import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.UnpooledByteBufAllocator;
import org.testng.annotations.Test;
import org.tinyradius.attribute.Attributes;
import org.tinyradius.packet.AccessRequest;
import org.tinyradius.packet.AccountingRequest;
import org.tinyradius.packet.PacketEncoder;
import org.tinyradius.packet.RadiusPacket;
import org.tinyradius.util.RadiusPacketException;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.expectThrows;

public class RequestPasswordsTest extends AbstractRadiusTest {

    private static final String SECRET = "request-client-secret-0123456789";
    private static final int CHAP_PASSWORD = 3;

    /** As the codecs get it: parsed by the library from the bytes of the device. */
    private RadiusPacket received(RadiusPacket sent) throws RadiusPacketException {
        PacketEncoder encoder = new PacketEncoder(realDictionary);
        ByteBuf wire = encoder.toByteBuf(sent);
        try {
            return encoder.fromByteBuf(wire);
        } finally {
            wire.release();
        }
    }

    @Test
    public void papPasswordOfThreeBlocksIsRead() throws Exception {
        String password = "a-passphrase-that-needs-three-blocks-of-16-bytes";
        AccessRequest request = (AccessRequest) received(new AccessRequest(realDictionary, 7,
                null, "alice", password).encodeRequest(SECRET));
        assertNull(request.getUserPassword());

        RequestPasswords.read(request, SECRET);

        assertEquals(request.getAuthProtocol(), AccessRequest.AUTH_PAP);
        assertEquals(request.getUserPassword(), password);
    }

    @Test
    public void chapRequestIsLeftToTheLibrary() throws Exception {
        AccessRequest sent = new AccessRequest(realDictionary, 8, new byte[16]);
        sent.setUserName("alice");
        sent.addAttribute(Attributes.createAttribute(realDictionary, -1, CHAP_PASSWORD,
                new byte[17]));
        AccessRequest request = (AccessRequest) received(sent);

        RequestPasswords.read(request, SECRET);

        assertEquals(request.getAuthProtocol(), AccessRequest.AUTH_CHAP);
    }

    @Test
    public void accessRequestWithoutAPasswordIsRefusedAsByTheLibrary() throws Exception {
        AccessRequest sent = new AccessRequest(realDictionary, 9, new byte[16]);
        sent.setUserName("alice");
        RadiusPacket request = received(sent);

        expectThrows(RadiusPacketException.class, () -> RequestPasswords.read(request, SECRET));
    }

    @Test
    public void accountingRequestIsCheckedAsByTheLibrary() throws Exception {
        AccountingRequest sent = new AccountingRequest(realDictionary, 10, null);
        sent.addAttribute("User-Name", "alice");
        RadiusPacket good = received(sent.encodeRequest(SECRET));
        RadiusPacket other = received(sent.encodeRequest("another-secret-0123456789"));

        RequestPasswords.read(good, SECRET);
        expectThrows(RadiusPacketException.class, () -> RequestPasswords.read(other, SECRET));
    }

    /** The library would take buffers of Netty for this check and never release them. */
    @Test
    public void accountingRequestIsCheckedWithoutABufferOfNetty() throws Exception {
        AccountingRequest sent = new AccountingRequest(realDictionary, 11, null);
        sent.addAttribute("User-Name", "alice");
        sent.addAttribute("Acct-Session-Id", "session-0001");
        RadiusPacket request = received(sent.encodeRequest(SECRET));
        long before = UnpooledByteBufAllocator.DEFAULT.metric().usedHeapMemory();

        RequestPasswords.read(request, SECRET);

        assertEquals(UnpooledByteBufAllocator.DEFAULT.metric().usedHeapMemory(), before);
    }
}
