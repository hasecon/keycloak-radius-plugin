package com.github.vzakharchenko.radsec.test;

import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.models.RadSecSettings;
import com.github.vzakharchenko.radius.radius.wire.MessageAuthenticator;
import com.github.vzakharchenko.radius.radius.wire.RadiusDigests;
import com.github.vzakharchenko.radius.radius.wire.RadiusWire;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

/** RADIUS packets as a RadSec device would send them. */
public final class RadSecPackets {

    public static final byte[] SECRET = RadSecSettings.FIXED_SECRET
            .getBytes(StandardCharsets.US_ASCII);
    private static final SecureRandom RANDOM = new SecureRandom();

    private RadSecPackets() {
    }

    public static NasClient client() {
        return NasClient.builder("radsec-device").secret(RadSecSettings.FIXED_SECRET)
                .requireMessageAuthenticator(false).build();
    }

    /** A packet with a random authenticator and a User-Name, without Message-Authenticator. */
    public static byte[] plain(int code, int identifier) {
        byte[] authenticator = new byte[RadiusWire.AUTHENTICATOR_LENGTH];
        RANDOM.nextBytes(authenticator);
        byte[] user = "alice".getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(code);
        out.write(identifier);
        out.write(0);
        out.write(0);
        out.writeBytes(authenticator);
        out.write(1);
        out.write(user.length + 2);
        out.writeBytes(user);
        byte[] packet = out.toByteArray();
        RadiusWire.setLength(packet);
        return packet;
    }

    /** Access-Request or Status-Server with a valid Message-Authenticator. */
    public static byte[] signed(int code, int identifier) {
        byte[] packet = plain(code, identifier);
        return MessageAuthenticator.signFirst(packet, SECRET, RadiusWire.authenticator(packet));
    }

    public static byte[] accounting(int identifier) {
        byte[] packet = RadiusWire.withAuthenticator(
                plain(RadiusWire.ACCOUNTING_REQUEST, identifier),
                new byte[RadiusWire.AUTHENTICATOR_LENGTH]);
        return RadiusWire.withAuthenticator(packet,
                RadiusDigests.hashedRequestAuthenticator(packet, SECRET));
    }

    /** The reply the RADIUS library would encode for a request. */
    public static byte[] reply(int code, byte[] request) {
        byte[] reply = new byte[RadiusWire.HEADER_LENGTH];
        reply[0] = (byte) code;
        reply[1] = (byte) RadiusWire.identifier(request);
        RadiusWire.setLength(reply);
        return RadiusWire.withAuthenticator(reply, RadiusDigests.responseAuthenticator(reply,
                RadiusWire.authenticator(request), SECRET));
    }
}
