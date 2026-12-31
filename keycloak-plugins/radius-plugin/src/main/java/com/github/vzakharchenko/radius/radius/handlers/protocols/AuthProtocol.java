package com.github.vzakharchenko.radius.radius.handlers.protocols;

import com.github.vzakharchenko.radius.radius.handlers.session.PasswordData;
import org.keycloak.models.RealmModel;
import org.tinyradius.packet.AccessRequest;
import org.tinyradius.packet.RadiusPacket;

import java.net.InetSocketAddress;

public interface AuthProtocol {
    boolean verifyPassword(PasswordData password);

    boolean verifyPassword();

    /**
     * Called after a password was accepted: uses up the OTP code that was part of it.
     *
     * @return false if the code had been used before; the login is then refused
     */
    boolean consumeOtp();

    RealmModel getRealm();

    boolean isValid(InetSocketAddress address);

    RadiusPacket prepareAnswer(RadiusPacket answer);

    ProtocolType getType();

    AccessRequest getAccessRequest();
}
