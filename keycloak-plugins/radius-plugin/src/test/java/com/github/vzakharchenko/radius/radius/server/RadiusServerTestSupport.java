package com.github.vzakharchenko.radius.radius.server;

import java.util.concurrent.TimeUnit;

/**
 * For tests that start a real {@link KeycloakRadiusServer}. The server sets up its channels
 * on its own threads, and those read the mocked session. A test that goes on before that is
 * done lets them run into the next test, which is setting the same mocks up again.
 */
public final class RadiusServerTestSupport {

    private static final long SECONDS = 10;

    private RadiusServerTestSupport() {
    }

    /** Waits until the server has set up its channels, whether it could bind or not. */
    public static void awaitStarted(KeycloakRadiusServer server) {
        if (server.getServer() != null) {
            server.getServer().isReady().awaitUninterruptibly(SECONDS, TimeUnit.SECONDS);
        }
    }

    /** Waits for the server to be set up, then stops it and releases its threads. */
    public static void stop(KeycloakRadiusServer server) {
        awaitStarted(server);
        server.stop();
    }
}
