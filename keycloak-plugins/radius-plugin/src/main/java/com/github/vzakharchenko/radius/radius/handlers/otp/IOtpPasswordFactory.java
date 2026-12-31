package com.github.vzakharchenko.radius.radius.handlers.otp;

import org.keycloak.models.KeycloakSession;

public interface IOtpPasswordFactory {
    OtpPasswordInfo getOTPs(KeycloakSession session);

    /**
     * Lets Keycloak validate and use up an OTP code: a TOTP code is accepted once, and the
     * counter of an HOTP credential moves past the code.
     *
     * @return false if Keycloak refuses the code, for example because it was used before
     */
    boolean validOTP(KeycloakSession session, String password, String credId);

    /**
     * Uses up the OTP code at the end of the password that was just accepted, if there is one.
     *
     * @return false if that code was already used: the login must then be refused
     */
    boolean consumeUsedOtp(KeycloakSession session);
}
