package com.github.vzakharchenko.radius.dm.jpa;

import com.github.vzakharchenko.radius.dm.models.DMClientEndModel;
import com.github.vzakharchenko.radius.dm.models.DMKeycloakEndModel;
import com.github.vzakharchenko.radius.dm.models.DisconnectMessageModel;
import org.keycloak.connections.jpa.JpaConnectionProvider;
import org.keycloak.models.KeycloakSession;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

public class DisconnectMessageManager implements DmTableManager {

    public static final int MAX_ATTEMPTS = 2;
    private static final int PURGE_BATCH = 500;
    private static final List<String> PURGE_ORDER = List.of("DMKeycloakEndModel",
            "DMClientEndModel", "DisconnectMessageModel");
    public static final String SELECT_DMM_FROM_DISCONNECT_MESSAGE_MODEL_DMM =
            "SELECT dmm FROM DisconnectMessageModel dmm ";
    /** The records with their two "ended" rows, which are absent while a session is open. */
    private static final String SELECT_WITH_END_DATES =
            SELECT_DMM_FROM_DISCONNECT_MESSAGE_MODEL_DMM
                    + " left join DMKeycloakEndModel kem on (dmm.id=kem.id)"
                    + " left join DMClientEndModel cem on (dmm.id=cem.id) ";
    private final EntityManager em;

    public DisconnectMessageManager(KeycloakSession session) {
        JpaConnectionProvider jpp = session.getProvider(JpaConnectionProvider.class);
        em = jpp.getEntityManager();
    }

    /*
     * MODIFY_DATE is the @Version column of all three entities. Hibernate fills and advances
     * it; an entity that arrives at persist() with a version already set is taken for a
     * detached one and refused (Hibernate 6.6 and later).
     */
    @Override
    public void saveRadiusSession(DisconnectMessageModel disconnectMessageModel) {
        Date now = new Date();
        disconnectMessageModel.setCreatedDate(now);
        disconnectMessageModel.setId(UUID.randomUUID().toString());
        em.persist(disconnectMessageModel);
    }

    @Override
    public DisconnectMessageModel getDisconnectMessage(String realmId, String userName,
                                                       String radiusSessionId) {
        TypedQuery<DisconnectMessageModel> query = em.
                createQuery(SELECT_DMM_FROM_DISCONNECT_MESSAGE_MODEL_DMM +
                                "WHERE dmm.realmId = :realmId " +
                                "and dmm.userName = :userName " +
                                "and dmm.radiusSessionId = :radiusSessionId " +
                                "order by dmm.createdDate DESC",
                        DisconnectMessageModel.class);
        query.setParameter("realmId", realmId);
        query.setParameter("userName", userName);
        query.setParameter("radiusSessionId", radiusSessionId);
        query.setMaxResults(1);
        List<DisconnectMessageModel> list = query.getResultList();
        return list.isEmpty() ? null : list.getFirst();
    }

    @Override
    public List<DisconnectMessageModel> getAllActiveSessions() {
        TypedQuery<DisconnectMessageModel> query = em.
                createQuery(SELECT_WITH_END_DATES +
                                "WHERE kem.endDate is null and cem.endDate is null",
                        DisconnectMessageModel.class);
        return query.getResultList();
    }

    @Override
    public List<DisconnectMessageModel> getActiveSessionsWithoutClient() {
        return em.createQuery(SELECT_WITH_END_DATES +
                        "WHERE kem.endDate is null and cem.endDate is null" +
                        " and dmm.nasClient is null",
                DisconnectMessageModel.class).getResultList();
    }

    @Override
    public void assignDevice(String id, String address, String nasClient) {
        DisconnectMessageModel dmm = em.find(DisconnectMessageModel.class, id);
        if (dmm != null) {
            dmm.setAddress(address);
            dmm.setNasClient(nasClient);
        }
    }

    @Override
    public List<DisconnectMessageModel> getAllActiveSessions(String realmId,
                                                             String calledStationId,
                                                             int first,
                                                             int max) {
        TypedQuery<DisconnectMessageModel> query = em.
                createQuery(SELECT_WITH_END_DATES +
                                "WHERE  dmm.realmId= :realmId " +
                                "and dmm.calledStationId=:calledStationId " +
                                "and kem.endDate is null" +
                                " and cem.endDate is null" +
                                " order by dmm.createdDate, dmm.id",
                        DisconnectMessageModel.class);
        query.setParameter("realmId", realmId);
        query.setParameter("calledStationId", calledStationId);
        query.setFirstResult(first);
        query.setMaxResults(max);
        return query.getResultList();
    }

    @Override
    public DisconnectMessageModel getActiveSession(String realmId,
                                                   String ip,
                                                   String calledStationId) {
        TypedQuery<DisconnectMessageModel> query = em.
                createQuery(SELECT_WITH_END_DATES +
                                "WHERE kem.endDate is null and cem.endDate is null" +
                                " and dmm.realmId= :realmId  " +
                                " and dmm.framedIp= :framedIp " +
                                " and dmm.calledStationId= :calledStationId " +
                                "order by dmm.modifyDate DESC",
                        DisconnectMessageModel.class);
        query.setParameter("realmId", realmId);
        query.setParameter("framedIp", ip);
        query.setParameter("calledStationId", calledStationId);
        query.setMaxResults(1);
        return query.getResultStream().findFirst().orElse(null);
    }

    @Override
    public void successEndSession(DisconnectMessageModel dmm) {

        DMKeycloakEndModel kem = getDMClientEndModel(dmm, DMKeycloakEndModel.class);
        if (kem == null) {
            kem = new DMKeycloakEndModel();
        }
        Date now = new Date();
        kem.setEndDate(now);
        kem.setId(dmm.getId());
        kem.setEndStatus("ACK");
        kem.setEndMessage("Disconnected");
        em.persist(kem);
    }

    @Override
    public void successEndSessionWithCause(DisconnectMessageModel dmm, String cause) {
        DMClientEndModel cem = getDMClientEndModel(dmm, DMClientEndModel.class);
        if (cem == null) {
            cem = new DMClientEndModel();
        }
        Date now = new Date();
        cem.setEndDate(now);
        cem.setId(dmm.getId());
        cem.setEndCause(cause);
        em.persist(cem);
    }

    @Override
    public void failEndSession(DisconnectMessageModel dmm, String message) {
        DMKeycloakEndModel kem = getDMClientEndModel(dmm, DMKeycloakEndModel.class);
        if (kem == null) {
            kem = new DMKeycloakEndModel();
        }
        Date now = new Date();
        kem.setEndDate(now);
        kem.setId(dmm.getId());
        kem.setEndStatus("NAK");
        kem.setEndMessage(message);
        em.persist(kem);
    }

    protected <T> T getDMClientEndModel(DisconnectMessageModel dmm, Class<T> m) {
        TypedQuery<T> query = em.
                createQuery("SELECT m FROM " + m.getCanonicalName() + " m " +
                                "WHERE m.id = :id ",
                        m);
        query.setParameter("id", dmm.getId());
        List<T> list = query.getResultList();
        return list.isEmpty() ? null : list.getFirst();
    }

    private void increaseEndAttempts(DMKeycloakEndModel kem, String message) {
        // a record that a device answered before (ACK or NAK) has no count yet
        int attempts = kem.getAttempts() == null ? 0 : kem.getAttempts();
        if (attempts > MAX_ATTEMPTS) {
            Date now = new Date();
            kem.setEndDate(now);
            kem.setEndStatus("MAX_ATTEMPTS");
            kem.setEndMessage(message);
        } else {
            kem.setAttempts(attempts + 1);
        }
    }

    @Override
    public void increaseEndAttempts(DisconnectMessageModel dmm, String message) {
        DMKeycloakEndModel kem = getDMClientEndModel(dmm, DMKeycloakEndModel.class);
        if (kem == null) {
            kem = new DMKeycloakEndModel();
            kem.setId(dmm.getId());
            kem.setAttempts(0);
        }
        increaseEndAttempts(kem, message);
        em.persist(kem);
    }

    @Override
    public int purgeEndedSessions(Instant endedBefore) {
        TypedQuery<String> query = em.createQuery("SELECT dmm.id FROM DisconnectMessageModel dmm"
                + " WHERE EXISTS (SELECT kem.id FROM DMKeycloakEndModel kem"
                + " WHERE kem.id = dmm.id AND kem.endDate < :endedBefore)"
                + " OR EXISTS (SELECT cem.id FROM DMClientEndModel cem"
                + " WHERE cem.id = dmm.id AND cem.endDate < :endedBefore)", String.class);
        query.setParameter("endedBefore", Date.from(endedBefore));
        query.setMaxResults(PURGE_BATCH);
        List<String> ids = query.getResultList();
        if (!ids.isEmpty()) {
            // children first: not every database is asked to cascade
            for (String entity : PURGE_ORDER) {
                em.createQuery("DELETE FROM " + entity + " e WHERE e.id IN (:ids)")
                        .setParameter("ids", ids).executeUpdate();
            }
        }
        return ids.size();
    }

}
