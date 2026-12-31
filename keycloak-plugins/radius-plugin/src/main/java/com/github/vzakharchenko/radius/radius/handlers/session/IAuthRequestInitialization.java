package com.github.vzakharchenko.radius.radius.handlers.session;

import com.github.vzakharchenko.radius.radius.handlers.protocols.AuthProtocol;
import org.keycloak.models.KeycloakSession;

import java.net.InetSocketAddress;

public interface IAuthRequestInitialization {
    boolean init(InetSocketAddress address,
                 String username,
                 AuthProtocol protocol,
                 KeycloakSession threadSession);

    /**
     * Records the final outcome: audit event and brute force detection.
     *
     * @param threadSession a session with an open transaction; it need not be the session
     *                      the login was checked in
     * @param subject       who logged in; null if the request never got as far as a user
     */
    void afterAuth(AuthOutcome outcome,
                   KeycloakSession threadSession,
                   AuthSubject subject);
}
