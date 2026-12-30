package com.github.vzakharchenko.radius.dm.jpa;

import com.github.vzakharchenko.radius.dm.models.DisconnectMessageModel;

import java.time.Instant;
import java.util.List;

public interface DmTableManager {
    void saveRadiusSession(DisconnectMessageModel disconnectMessageModel);

    /** The most recent record of a RADIUS session of a user in one realm. */
    DisconnectMessageModel getDisconnectMessage(String realmId, String userName,
                                                String radiusSessionId);

    List<DisconnectMessageModel> getAllActiveSessions();

    /** The open records made by version 1.x, which did not record the client of a session. */
    List<DisconnectMessageModel> getActiveSessionsWithoutClient();

    /** Sets the address of the device and its client on a record made by version 1.x. */
    void assignDevice(String id, String address, String nasClient);

    /** One page of the active sessions of a Called-Station-Id, oldest first. */
    List<DisconnectMessageModel> getAllActiveSessions(String realmId,
                                                      String calledStationId,
                                                      int first,
                                                      int max);

    DisconnectMessageModel getActiveSession(String realmId,
                                            String ip,
                                            String calledStationId);

    void successEndSession(DisconnectMessageModel dmm);

    void successEndSessionWithCause(DisconnectMessageModel dmm, String cause);

    void failEndSession(DisconnectMessageModel dmm, String message);

    void increaseEndAttempts(DisconnectMessageModel dmm, String message);

    /**
     * Deletes records of sessions that ended before the given moment, a batch at a time.
     *
     * @return the number of sessions deleted
     */
    int purgeEndedSessions(Instant endedBefore);
}
