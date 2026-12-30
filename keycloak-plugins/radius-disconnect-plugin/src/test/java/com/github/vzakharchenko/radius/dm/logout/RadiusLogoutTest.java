package com.github.vzakharchenko.radius.dm.logout;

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
        onRecord(record());
        keycloakSessionIsGone();
        radiusLogout.sweep();
        verify(sender).prepare(any(), any());
        verify(sender).execute(any());
    }

    @Test
    public void sweepLeavesSessionsWithAKeycloakSessionAlone() {
        onRecord(record());
        radiusLogout.sweep();
        verify(sender, never()).prepare(any(), any());
    }

    @Test
    public void sessionThatCannotBeCheckedDoesNotStopTheOthers() {
        DisconnectMessageModel broken = record();
        broken.setKeycloakSessionId("broken");
        when(typedQuery.getResultList()).thenReturn(Arrays.asList(broken, record()))
                .thenReturn(List.of());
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
        onRecord(record());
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
}
