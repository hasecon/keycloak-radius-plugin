package com.github.vzakharchenko.radius.it.support;

import java.util.function.Supplier;

/** Reads the debug output of FreeRADIUS (-X) in the role of a device. */
public final class FreeRadiusLog {

    private static final String DISCONNECT_REQUEST = "Received Disconnect-Request";
    private static final int POLL_MILLIS = 100;

    private FreeRadiusLog() {
    }

    /**
     * @return the part of the log that belongs to the Disconnect-Request of a session, up to
     * the answer of FreeRADIUS; null if there is none, or FreeRADIUS is still writing it
     */
    public static String disconnectRequest(String log, String sessionId) {
        String attribute = "Acct-Session-Id = \"" + sessionId + "\"";
        int session = log.indexOf(attribute, Math.max(0, log.indexOf(DISCONNECT_REQUEST)));
        while (session >= 0) {
            int start = log.lastIndexOf("Received ", session);
            if (log.startsWith(DISCONNECT_REQUEST, start)) {
                int end = log.indexOf("Finished request", session);
                // without that line FreeRADIUS is still writing the block: look again later
                return end < 0 ? null : log.substring(start, end);
            }
            session = log.indexOf(attribute, session + 1);
        }
        return null;
    }

    /**
     * Waits for the Disconnect-Request of a session.
     *
     * @param log gives the log as it is now
     * @return as {@link #disconnectRequest}, null if it did not come in time
     */
    public static String awaitDisconnectRequest(Supplier<String> log, String sessionId,
                                                int seconds) throws InterruptedException {
        String request = disconnectRequest(log.get(), sessionId);
        long end = System.nanoTime() + seconds * 1_000_000_000L;
        while (request == null && System.nanoTime() < end) {
            Thread.sleep(POLL_MILLIS);
            request = disconnectRequest(log.get(), sessionId);
        }
        return request;
    }
}
