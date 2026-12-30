package com.github.vzakharchenko.radius.dm.jpa;

import com.github.vzakharchenko.radius.dm.models.DMKeycloakEndModel;
import com.github.vzakharchenko.radius.dm.models.DisconnectMessageModel;
import com.github.vzakharchenko.radius.dm.test.AbstractJPATest;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.testng.Assert.*;

public class DisconnectMessageManagerTest extends AbstractJPATest {
    private DisconnectMessageManager disconnectMessageManager;

    @BeforeMethod
    public void beforeMethods() {
        disconnectMessageManager = new DisconnectMessageManager(session);
    }

    @Test
    public void saveTest() {
        DisconnectMessageModel disconnectMessageModel = new DisconnectMessageModel();
        disconnectMessageManager.saveRadiusSession(disconnectMessageModel);
        verify(entityManager).persist(any());
    }

    @Test
    public void endSessionTest() {
        DisconnectMessageModel disconnectMessageModel = new DisconnectMessageModel();
        disconnectMessageManager.successEndSession(disconnectMessageModel);
        verify(entityManager).persist(any());
    }

    @Test
    public void endSessionTestWithCause() {
        DisconnectMessageModel disconnectMessageModel = new DisconnectMessageModel();
        disconnectMessageManager.successEndSessionWithCause(disconnectMessageModel, "test");
        verify(entityManager).persist(any());
    }

    @Test
    public void failedEndSessionTest() {
        DisconnectMessageModel disconnectMessageModel = new DisconnectMessageModel();
        disconnectMessageManager.failEndSession(disconnectMessageModel, "error");
        verify(entityManager).persist(any());
    }

    @Test
    public void increaseEndAttemptsTestNull() {
        DisconnectMessageModel disconnectMessageModel = new DisconnectMessageModel();
        disconnectMessageManager.increaseEndAttempts(disconnectMessageModel, "");
        verify(entityManager).persist(any());
    }

    @Test
    public void increaseEndAttemptsTestNotNull() {
        DisconnectMessageModel disconnectMessageModel = new DisconnectMessageModel();
        DMKeycloakEndModel dmKeycloakEndModel = new DMKeycloakEndModel();
        dmKeycloakEndModel.setAttempts(1);
        when(typedQuery.getResultList()).thenReturn(Arrays.asList(dmKeycloakEndModel));
        disconnectMessageManager.increaseEndAttempts(disconnectMessageModel, "");
        verify(entityManager).persist(dmKeycloakEndModel);
        assertEquals(dmKeycloakEndModel.getAttempts().intValue(), 2);
    }

    @Test
    public void increaseEndAttemptsTestMax() {

        DisconnectMessageModel disconnectMessageModel = new DisconnectMessageModel();
        DMKeycloakEndModel dmKeycloakEndModel = new DMKeycloakEndModel();
        dmKeycloakEndModel.setAttempts(3);
        when(typedQuery.getResultList()).thenReturn(Arrays.asList(dmKeycloakEndModel));
        disconnectMessageManager.increaseEndAttempts(disconnectMessageModel,
                "max connection attempts");
        verify(entityManager).persist(dmKeycloakEndModel);
        assertEquals(dmKeycloakEndModel.getAttempts().intValue(), 3);
        assertEquals(dmKeycloakEndModel.getEndMessage(), "max connection attempts");
        assertEquals(dmKeycloakEndModel.getEndStatus(), "MAX_ATTEMPTS");
    }

    @Test
    public void getDisconnectMessageTestNull() {
        DisconnectMessageModel disconnectMessage = disconnectMessageManager
                .getDisconnectMessage("realm", "test", "sessionId");
        assertNull(disconnectMessage);
    }

    @Test
    public void getDisconnectMessageTest() {
        DisconnectMessageModel disconnectMessageModel = new DisconnectMessageModel();
        when(typedQuery.getResultList()).thenReturn(Arrays.asList(disconnectMessageModel));
        DisconnectMessageModel disconnectMessage = disconnectMessageManager
                .getDisconnectMessage("realm", "test", "sessionId");
        assertEquals(disconnectMessage, disconnectMessageModel);
    }

    /**
     * Hibernate 6.6 and later refuse to persist an entity whose @Version is already set
     * ("detached entity passed to persist"); with that, no RADIUS session was ever recorded.
     */
    @Test
    public void newRowsLeaveTheVersionColumnToHibernate() {
        DisconnectMessageModel session = new DisconnectMessageModel();
        disconnectMessageManager.saveRadiusSession(session);
        assertNull(session.getModifyDate());
        assertNotNull(session.getCreatedDate());
        assertNotNull(session.getId());
    }

    @Test
    public void getDisconnectMessages() {
        DisconnectMessageModel disconnectMessageModel = new DisconnectMessageModel();
        when(typedQuery.getResultList()).thenReturn(Arrays.asList(disconnectMessageModel));
        List<DisconnectMessageModel> disconnectMessages = disconnectMessageManager
                .getAllActiveSessions();
        assertEquals(disconnectMessages.size(), 1);
    }

    @Test
    public void getAllActiveSessionsTest() {
        DisconnectMessageModel disconnectMessageModel = new DisconnectMessageModel();
        when(typedQuery.getResultList()).thenReturn(Arrays.asList(disconnectMessageModel));
        List<DisconnectMessageModel> disconnectMessages = disconnectMessageManager
                .getAllActiveSessions("test", "test", 20, 10);
        assertEquals(disconnectMessages.size(), 1);
        verify(typedQuery).setFirstResult(20);
        verify(typedQuery).setMaxResults(10);
    }

    @Test
    public void getActiveSessionTest() {
        DisconnectMessageModel disconnectMessageModel = new DisconnectMessageModel();
        Stream stream = mock(Stream.class);
        when(stream.findFirst()).thenReturn(Optional.of(disconnectMessageModel));
        when(typedQuery.getResultStream()).thenReturn(stream);
        DisconnectMessageModel disconnectMessage = disconnectMessageManager
                .getActiveSession("test", "ip", "test"
                );
        assertNotNull(disconnectMessage);
    }

    @Test
    public void lookupOfASessionIsLimitedToTheRealm() {
        disconnectMessageManager.getDisconnectMessage("realm", "test", "sessionId");
        verify(typedQuery).setParameter("realmId", "realm");
        verify(typedQuery).setMaxResults(1);
    }

    @Test
    public void purgeWithNothingToDeleteRunsNoDeletes() {
        assertEquals(disconnectMessageManager.purgeEndedSessions(java.time.Instant.now()), 0);
        verify(entityManager, never()).createQuery(anyString());
    }

    @Test
    public void purgeDeletesTheEndRecordsBeforeTheSession() {
        jakarta.persistence.Query delete = mock(jakarta.persistence.Query.class);
        when(delete.setParameter(anyString(), any())).thenReturn(delete);
        when(entityManager.createQuery(anyString())).thenReturn(delete);
        when(typedQuery.getResultList()).thenReturn(Arrays.asList("a", "b"));
        assertEquals(disconnectMessageManager.purgeEndedSessions(java.time.Instant.now()), 2);
        org.mockito.InOrder order = inOrder(entityManager);
        order.verify(entityManager).createQuery(contains("DMKeycloakEndModel"));
        order.verify(entityManager).createQuery(contains("DMClientEndModel"));
        order.verify(entityManager).createQuery(contains("DisconnectMessageModel"));
        verify(delete, times(3)).executeUpdate();
    }

    /**
     * A record the device answered before (ACK or NAK) has no attempt count. When the device
     * keeps reporting on the session and then stops answering, counting must still work.
     */
    @Test
    public void attemptOnARecordTheDeviceAnsweredBefore() {
        DMKeycloakEndModel answered = new DMKeycloakEndModel();
        answered.setEndStatus("NAK");
        when(typedQuery.getResultList()).thenReturn(Arrays.asList(answered));
        disconnectMessageManager.increaseEndAttempts(new DisconnectMessageModel(), "silent");
        verify(entityManager).persist(answered);
        assertEquals(answered.getAttempts().intValue(), 1);
    }

    @Test
    public void recordsOfVersion1AreFoundByTheirMissingClient() {
        DisconnectMessageModel legacy = new DisconnectMessageModel();
        when(typedQuery.getResultList()).thenReturn(Arrays.asList(legacy));
        assertEquals(disconnectMessageManager.getActiveSessionsWithoutClient(),
                List.of(legacy));
        verify(entityManager).createQuery(contains("dmm.nasClient is null"), any());
    }

    @Test
    public void deviceIsSetOnARecord() {
        DisconnectMessageModel legacy = new DisconnectMessageModel();
        legacy.setAddress("nas1.example.org");
        when(entityManager.find(DisconnectMessageModel.class, "id")).thenReturn(legacy);
        disconnectMessageManager.assignDevice("id", "10.0.0.5", "wlc");
        assertEquals(legacy.getAddress(), "10.0.0.5");
        assertEquals(legacy.getNasClient(), "wlc");
        disconnectMessageManager.assignDevice("deleted meanwhile", "10.0.0.5", "wlc");
    }
}
