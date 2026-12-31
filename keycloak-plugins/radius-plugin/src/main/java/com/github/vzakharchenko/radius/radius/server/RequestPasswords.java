package com.github.vzakharchenko.radius.radius.server;

import com.github.vzakharchenko.radius.radius.wire.PapPassword;
import org.tinyradius.attribute.RadiusAttribute;
import org.tinyradius.packet.AccessRequest;
import org.tinyradius.packet.RadiusPacket;
import org.tinyradius.util.RadiusPacketException;

import java.nio.charset.StandardCharsets;

import static com.github.vzakharchenko.radius.radius.wire.RadiusWire.AUTHENTICATOR_LENGTH;

/**
 * Completes a request that the library has parsed ({@code PacketEncoder.fromByteBuf}), as
 * its {@code fromDatagram(datagram, secret)} does with
 * {@link RadiusPacket#verify(String, byte[])}: the same, except that the password of a PAP
 * request is read here ({@link PapPassword}). The library cannot read a password of more
 * than 32 bytes.
 */
public final class RequestPasswords {

    private RequestPasswords() {
    }

    /**
     * @throws RadiusPacketException    as the library, for a request it does not accept
     * @throws IllegalArgumentException for a User-Password attribute that cannot be one
     */
    public static void read(RadiusPacket packet, String secret) throws RadiusPacketException {
        RadiusAttribute hidden = packet instanceof AccessRequest
                ? packet.getAttribute(PapPassword.USER_PASSWORD) : null;
        if (hidden == null) {
            packet.verify(secret, new byte[AUTHENTICATOR_LENGTH]);
            return;
        }
        AccessRequest request = (AccessRequest) packet;
        request.setAuthProtocol(AccessRequest.AUTH_PAP);
        request.setUserPassword(PapPassword.reveal(hidden.getValue(),
                request.getAuthenticator(), secret.getBytes(StandardCharsets.UTF_8)));
    }
}
