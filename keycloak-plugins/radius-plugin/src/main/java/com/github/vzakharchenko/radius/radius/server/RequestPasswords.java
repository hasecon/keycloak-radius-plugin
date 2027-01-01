package com.github.vzakharchenko.radius.radius.server;

import com.github.vzakharchenko.radius.radius.wire.PacketBytes;
import com.github.vzakharchenko.radius.radius.wire.PapPassword;
import com.github.vzakharchenko.radius.radius.wire.RadiusDigests;
import org.tinyradius.attribute.RadiusAttribute;
import org.tinyradius.packet.AccessRequest;
import org.tinyradius.packet.RadiusPacket;
import org.tinyradius.util.RadiusPacketException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import static com.github.vzakharchenko.radius.radius.wire.RadiusWire.AUTHENTICATOR_LENGTH;

/**
 * Completes a request that the library has parsed ({@code PacketEncoder.fromByteBuf}), as
 * its {@code fromDatagram(datagram, secret)} does with
 * {@link RadiusPacket#verify(String, byte[])}: the same, except that the password of a PAP
 * request is read here ({@link PapPassword}). The library cannot read a password of more
 * than 32 bytes. And the authenticator of a request that is no Access-Request is checked
 * here: the library takes buffers of Netty for it that it never releases (see
 * {@link PacketBytes}).
 */
public final class RequestPasswords {

    private RequestPasswords() {
    }

    /**
     * @throws RadiusPacketException    as the library, for a request it does not accept
     * @throws IllegalArgumentException for a User-Password attribute that cannot be one
     */
    public static void read(RadiusPacket packet, String secret) throws RadiusPacketException {
        if (!(packet instanceof AccessRequest request)) {
            checkHashedAuthenticator(packet, secret);
            return;
        }
        RadiusAttribute hidden = request.getAttribute(PapPassword.USER_PASSWORD);
        if (hidden == null) {
            request.verify(secret, new byte[AUTHENTICATOR_LENGTH]);
            return;
        }
        request.setAuthProtocol(AccessRequest.AUTH_PAP);
        request.setUserPassword(PapPassword.reveal(hidden.getValue(),
                request.getAuthenticator(), secret.getBytes(StandardCharsets.UTF_8)));
    }

    /**
     * The Request Authenticator of an Accounting-Request (RFC 2866 section 3), as
     * {@code RadiusPacket.verify} checks it.
     */
    private static void checkHashedAuthenticator(RadiusPacket packet, String secret)
            throws RadiusPacketException {
        byte[] authenticator = packet.getAuthenticator();
        if (authenticator == null || authenticator.length != AUTHENTICATOR_LENGTH
                || !MessageDigest.isEqual(authenticator, RadiusDigests
                .hashedRequestAuthenticator(PacketBytes.request(packet),
                        secret.getBytes(StandardCharsets.UTF_8)))) {
            throw new RadiusPacketException(
                    "Authenticator check failed (bad authenticator or shared secret)");
        }
    }
}
