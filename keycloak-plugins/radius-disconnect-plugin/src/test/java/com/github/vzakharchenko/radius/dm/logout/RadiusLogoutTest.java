package com.github.vzakharchenko.radius.dm.logout;

import static org.testng.Assert.assertTrue;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.ArgumentMatchers.anyInt;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.Callable;
import org.keycloak.cluster.ExecutionResult;
import org.keycloak.cluster.ClusterProvider;
import com.github.vzakharchenko.radius.dm.models.DMClientEndModel;
import com.github.vzakharchenko.radius.dm.models.DisconnectMessageModel;
import com.github.vzakharchenko.radius.dm.test.AbstractJPATest;
import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.providers.IRadiusCOAProvider;
import com.github.vzakharchenko.radius.test.ModelBuilder;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.tinyradius.packet.AccountingRequest;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;

import static com.github.vzakharchenko.radius.dm.logout.RadiusLogout.ACCT_TERMINATE_CAUSE;
import static com.github.vzakharchenko.radius.dm.logout.RadiusLogout.RADIUS_LOGOUT_FACTORY;
import static com.github.vzakharchenko.radius.radius.handlers.session.AccountingSessionManager.ACCT_STATUS_TYPE;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;

public class RadiusLogoutTest extends AbstractJPATest {

    private RadiusLogout radiusLogout;
    @Mock
    private DisconnectSender sender;
    private ClusterProvider cluster;

    @BeforeMethod
    public void beforeMethods() throws UnknownHostException {
        reset(sender);
        radiusLogout = new RadiusLogout();
        radiusLogout.postInit(keycloakSessionFactory);
        radiusLogout.setSender(sender);
        when(radiusUserInfo.getAddress()).thenReturn(new InetSocketAddress(
                InetAddress.getByName(ModelBuilder.IP), 40000));
        when(session.getAttribute(anyString(), eq(NasClient.class)))
                .thenReturn(ModelBuilder.ipClient());
        when(sender.prepare(any(), any())).thenAnswer(i -> new DisconnectJob(
                i.getArgument(1), realDictionary, ModelBuilder.ipClient()));
        cluster = getProvider(ClusterProvider.class);
        when(cluster.executeIfNotExecuted(anyString(), anyInt(), any())).thenAnswer(
                i -> ExecutionResult.executed(((Callable<?>) i.getArgument(2)).call()));
    }

    @AfterMethod(alwaysRun = true)
    public void afterMethods() {
        radiusLogout.close();
    }

    private AccountingRequest accounting(String statusType) {
        AccountingRequest request = new AccountingRequest(realDictionary, 1, new byte[16]);
        request.setUserName(USER);
        request.addAttribute("Acct-Session-Id", "acct-session");
        request.addAttribute(ACCT_STATUS_TYPE, statusType);
        return request;
    }

    private DisconnectMessageModel record() {
        DisconnectMessageModel dmm = new DisconnectMessageModel();
        dmm.setId("id");
        dmm.setRadiusSessionId("acct-session");
        dmm.setKeycloakSessionId("keycloak-session");
        dmm.setRealmId(REALM_RADIUS_ID);
        dmm.setUserName(USER);
        dmm.setAddress(ModelBuilder.IP);
        dmm.setNasClient("ip-client");
        return dmm;
    }

    private void keycloakSessionIsGone() {
        when(userSessionProvider.getUserSession(eq(realmModel), anyString()))
                .thenReturn(null);
    }

    private void onRecord(DisconnectMessageModel dmm) {
        when(typedQuery.getResultList()).thenReturn(Arrays.asList(dmm))
                .thenReturn(List.of());
    }

    /** The first check after a start first looks for records made by version 1.x. */
    private void onRecordForTheCheck(DisconnectMessageModel... records) {
        when(typedQuery.getResultList()).thenReturn(List.of())
                .thenReturn(Arrays.asList(records)).thenReturn(List.of());
    }

    @Test
    public void methodsTests() {
        radiusLogout.init(null);
        assertEquals(radiusLogout.getId(), RADIUS_LOGOUT_FACTORY);
    }

    /**
     * Keycloak closes the provider at the end of every session that used it. The worker
     * belongs to the factory and has to survive that.
     */
    @Test
    public void closingTheProviderOfASessionLeavesTheWorkerRunning() {
        IRadiusCOAProvider provider = radiusLogout.create(session);
        onRecord(record());
        Runnable afterwards = provider.logout(accounting("Interim-Update"), session);
        provider.close();
        assertNotNull(afterwards);
        afterwards.run();
        verify(sender, timeout(2000)).execute(any());
    }

    @Test
    public void providerOfASessionRecordsTheSession() {
        radiusLogout.create(session).initSession(accounting("Start"), session, "kc");
        verify(entityManager).persist(any());
    }

    /** H15: the shared secret is not copied into the database with every session. */
    @Test
    public void sessionIsRecordedWithTheNameOfItsDeviceAndWithoutASecret() {
        radiusLogout.initSession(accounting("Start"), session, "keycloak-session");
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(entityManager).persist(captor.capture());
        DisconnectMessageModel saved = (DisconnectMessageModel) captor.getValue();
        assertEquals(saved.getNasClient(), "ip-client");
        assertEquals(saved.getAddress(), ModelBuilder.IP);
        assertEquals(saved.getRadiusSessionId(), "acct-session");
        assertEquals(saved.getKeycloakSessionId(), "keycloak-session");
    }

    @Test
    public void accountingForAnUnknownSessionDoesNothing() {
        assertNull(radiusLogout.logout(accounting("Interim-Update"), session));
        verify(sender, never()).prepare(any(), any());
    }

    @Test
    public void stopFromTheDeviceEndsTheRecordWithoutADisconnect() {
        onRecord(record());
        AccountingRequest stop = accounting("Stop");
        stop.addAttribute(ACCT_TERMINATE_CAUSE, "User-Request");
        assertNull(radiusLogout.logout(stop, session));
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(entityManager).persist(captor.capture());
        assertNotNull(((DMClientEndModel) captor.getValue()).getEndDate());
        verify(sender, never()).prepare(any(), any());
    }

    /** The network is used after the transaction, and not on the thread of the request. */
    @Test
    public void interimUpdateWithoutAKeycloakSessionDisconnectsAfterTheTransaction() {
        onRecord(record());
        Runnable afterwards = radiusLogout.logout(accounting("Interim-Update"), session);
        assertNotNull(afterwards);
        verify(sender, never()).execute(any());
        afterwards.run();
        verify(sender, timeout(2000)).execute(any());
    }

    @Test
    public void anotherDeviceCannotEndOrDisconnectTheSession() {
        DisconnectMessageModel dmm = record();
        dmm.setNasClient("some-other-device");
        onRecord(dmm);
        assertNull(radiusLogout.logout(accounting("Stop"), session));
        verify(entityManager, never()).persist(any());
        verify(sender, never()).prepare(any(), any());
    }

    @Test
    public void sessionFromBefore20IsMatchedByTheSourceAddress() {
        DisconnectMessageModel dmm = record();
        dmm.setNasClient(null);
        onRecord(dmm);
        assertNotNull(radiusLogout.logout(accounting("Interim-Update"), session));
        dmm.setAddress("198.51.100.200");
        onRecord(dmm);
        assertNull(radiusLogout.logout(accounting("Interim-Update"), session));
    }

    @Test
    public void deviceThatCannotBeReachedGivesNoWork() {
        onRecord(record());
        when(sender.prepare(any(), any())).thenReturn(null);
        assertNull(radiusLogout.logout(accounting("Interim-Update"), session));
    }

    @Test
    public void sweepDisconnectsSessionsWhoseKeycloakSessionIsGone() {
        onRecordForTheCheck(record());
        keycloakSessionIsGone();
        radiusLogout.sweep();
        verify(sender).prepare(any(), any());
        verify(sender).execute(any());
    }

    @Test
    public void sweepLeavesSessionsWithAKeycloakSessionAlone() {
        onRecordForTheCheck(record());
        radiusLogout.sweep();
        verify(sender, never()).prepare(any(), any());
    }

    @Test
    public void sessionThatCannotBeCheckedDoesNotStopTheOthers() {
        DisconnectMessageModel broken = record();
        broken.setKeycloakSessionId("broken");
        onRecordForTheCheck(broken, record());
        keycloakSessionIsGone();
        when(userSessionProvider.getUserSession(realmModel, "broken"))
                .thenThrow(new IllegalStateException("cache"));
        radiusLogout.sweep();
        verify(sender).prepare(any(), any());
        verify(sender).execute(any());
    }

    @Test
    public void sweepSurvivesAFailure() {
        when(typedQuery.getResultList()).thenThrow(new IllegalStateException("database"));
        radiusLogout.sweep();
        radiusLogout.sweep();
        verify(sender, never()).execute(any());
    }

    /** The timer thread of Keycloak is released at once; the work runs elsewhere. */
    @Test
    public void scheduledCheckHandsTheWorkOver() {
        onRecordForTheCheck(record());
        keycloakSessionIsGone();
        radiusLogout.checkSessions(session);
        verify(sender, timeout(2000)).execute(any());
    }

    @Test
    public void checkAfterCloseIsIgnored() {
        radiusLogout.close();
        radiusLogout.checkSessions(session);
        radiusLogout.checkSessions(session);
        verify(sender, never()).prepare(any(), any());
    }

    /**
     * In a cluster every node has the timer. The lock of the cluster is taken for the whole
     * check, not only for handing the work over: otherwise all nodes would send their own
     * Disconnect-Requests for the same sessions.
     */
    @Test
    public void lockOfTheClusterIsHeldUntilTheCheckIsDone() {
        onRecordForTheCheck(record());
        keycloakSessionIsGone();
        doAnswer(i -> {
            verify(sender, never()).execute(any());
            Object done = ((Callable<?>) i.getArgument(2)).call();
            verify(sender).execute(any());
            return ExecutionResult.executed(done);
        }).when(cluster).executeIfNotExecuted(eq(RadiusLogout.CLEAR_SESSIONS_TASK), anyInt(),
                any());
        radiusLogout.sweep();
        verify(sender).execute(any());
    }

    @Test
    public void checkIsLeftToTheNodeThatIsRunningIt() {
        onRecordForTheCheck(record());
        keycloakSessionIsGone();
        doReturn(ExecutionResult.notExecuted()).when(cluster)
                .executeIfNotExecuted(anyString(), anyInt(), any());
        radiusLogout.sweep();
        verify(sender, never()).prepare(any(), any());
        verify(sender, never()).execute(any());
    }

    /**
     * A device reports on a session every few minutes, and every report of a session whose
     * Keycloak session is gone asks for a disconnect. While one request waits for the device,
     * the others add nothing.
     */
    @Test
    public void sessionHasOneDisconnectRequestAtATime() throws InterruptedException {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger sent = new AtomicInteger();
        doAnswer(i -> {
            sent.incrementAndGet();
            started.countDown();
            release.await();
            return null;
        }).when(sender).execute(any());
        for (int i = 0; i < 5; i++) {
            onRecord(record());
            radiusLogout.logout(accounting("Interim-Update"), session).run();
        }
        assertTrue(started.await(5, TimeUnit.SECONDS));
        assertEquals(sent.get(), 1, "five reports while the device has not answered");
        release.countDown();

        // the session is free a moment after the device answered: the next report that finds
        // it free sends a request again
        for (int i = 0; i < 500 && sent.get() < 2; i++) {
            onRecord(record());
            radiusLogout.logout(accounting("Interim-Update"), session).run();
            Thread.sleep(10);
        }
        assertEquals(sent.get(), 2);
    }

    /**
     * The check may wait minutes for devices that do not answer. The request for a session a
     * device has just reported on does not wait behind it.
     */
    @Test
    public void reportedSessionDoesNotWaitForTheCheck() throws InterruptedException {
        DisconnectMessageModel silent = record();
        silent.setId("silent");
        onRecordForTheCheck(silent);
        keycloakSessionIsGone();
        CountDownLatch checking = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch reported = new CountDownLatch(1);
        doAnswer(i -> {
            DisconnectJob job = i.getArgument(0);
            if ("silent".equals(job.session().getId())) {
                checking.countDown();
                release.await();
            } else {
                reported.countDown();
            }
            return null;
        }).when(sender).execute(any());
        radiusLogout.checkSessions(session);
        assertTrue(checking.await(5, TimeUnit.SECONDS));

        onRecord(record());
        radiusLogout.logout(accounting("Interim-Update"), session).run();
        assertTrue(reported.await(5, TimeUnit.SECONDS), "sent while the check still waits");
        release.countDown();
    }
}
