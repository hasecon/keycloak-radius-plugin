package com.github.vzakharchenko.radius.radius.handlers.session;

import java.util.List;
import org.tinyradius.attribute.Attributes;
import org.tinyradius.attribute.RadiusAttribute;
import org.keycloak.models.UserModel;
import org.keycloak.common.util.Time;
import com.github.vzakharchenko.radius.test.ModelBuilder;
import com.github.vzakharchenko.radius.models.CidrRange;
import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import org.keycloak.models.UserSessionModel;
import org.keycloak.models.UserSessionProvider;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.tinyradius.packet.AccountingRequest;
import org.tinyradius.util.RadiusEndpoint;

import java.net.InetSocketAddress;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static com.github.vzakharchenko.radius.radius.handlers.session.AccountingSessionManager.ACCT_SESSION_ID;
import static com.github.vzakharchenko.radius.radius.handlers.session.AccountingSessionManager.ACCT_STATUS_TYPE;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotNull;

public class AccountingSessionManagerTest extends AbstractRadiusTest {
    private AccountingSessionManager accountingSessionManager;
    private AccountingRequest request;
    private RadiusEndpoint radiusEndpoint;

    @BeforeMethod
    public void beforeMethods() {
        request = new AccountingRequest(realDictionary, 0, new byte[16]);
        request.addAttribute("realm-radius", realmModel.getName());
        request.addAttribute("User-Name", userModel.getUsername());
        radiusEndpoint = new RadiusEndpoint(new InetSocketAddress(0), "test");
        accountingSessionManager = new AccountingSessionManager(request, session, radiusEndpoint);
        device(ModelBuilder.ipClient());
    }

    private void device(NasClient client) {
        when(session.getAttribute("RADIUS_NAS_CLIENT", NasClient.class)).thenReturn(client);
    }

    /** The Class attribute a device got in the Access-Accept and sends back. */
    private void addProof(UserModel user, long issuedAt) {
        request.addAttribute(Attributes.createAttribute(realDictionary, -1, 25,
                AcceptProof.issue(session, realmModel, user, issuedAt)));
    }

    private void startNewSession() {
        request.addAttribute(ACCT_SESSION_ID, "new Session");
        request.addAttribute(ACCT_STATUS_TYPE, "Start");
        this.accountingSessionManager.init().updateContext().manageSession();
    }

    private void verifyNoSessionCreated() {
        verify(userSessionProvider, never()).createUserSession(any(), any(), any(), any(),
                any(), any(), anyBoolean(), any(), any(), any());
    }

    @Test
    public void startWithoutProofOfALoginCreatesNoSession() {
        startNewSession();
        verifyNoSessionCreated();
    }

    @Test
    public void startWithTheProofOfAnotherUserCreatesNoSession() {
        UserModel other = mock(UserModel.class);
        when(other.getId()).thenReturn("another-user");
        addProof(other, Time.currentTimeSeconds());
        startNewSession();
        verifyNoSessionCreated();
    }

    @Test
    public void startWithAnOldProofCreatesNoSession() {
        addProof(userModel, Time.currentTimeSeconds() - AcceptProof.VALIDITY.toSeconds() - 1);
        startNewSession();
        verifyNoSessionCreated();
    }

    @Test
    public void startWithTheProofGivenToAnotherDeviceCreatesNoSession() {
        addProof(userModel, Time.currentTimeSeconds());
        device(ModelBuilder.anyClient("another-device-Secret-0123"));
        startNewSession();
        verifyNoSessionCreated();
    }

    private AccountingRequest startOf(String accountingSessionId, RadiusAttribute proof) {
        AccountingRequest start = new AccountingRequest(realDictionary, 0, new byte[16]);
        start.addAttribute("realm-radius", realmModel.getName());
        start.addAttribute("User-Name", userModel.getUsername());
        start.addAttribute(ACCT_SESSION_ID, accountingSessionId);
        start.addAttribute(ACCT_STATUS_TYPE, "Start");
        start.addAttribute(proof);
        return start;
    }

    private void handle(AccountingRequest start) {
        new AccountingSessionManager(start, session, radiusEndpoint)
                .init().updateContext().manageSession();
    }

    private RadiusAttribute proofOfALogin() {
        return Attributes.createAttribute(realDictionary, -1, 25,
                AcceptProof.issue(session, realmModel, userModel, Time.currentTimeSeconds()));
    }

    private void verifySessionsCreated(int times) {
        verify(userSessionProvider, times(times)).createUserSession(any(), any(), any(), any(),
                any(), any(), anyBoolean(), any(), any(), any());
    }

    /**
     * One login, one session. A device that keeps the Class attribute of one Access-Accept
     * cannot use it for five minutes to start any number of sessions for that user.
     */
    @Test
    public void proofOfOneLoginStartsOneSession() {
        RadiusAttribute proof = proofOfALogin();
        handle(startOf("session-1", proof));
        verifySessionsCreated(1);

        handle(startOf("session-2", proof));
        handle(startOf("session-3", proof));

        verifySessionsCreated(1);
    }

    /**
     * The Start was not answered (the transaction failed, the reply was lost), so the device
     * sends it again: the same session may still be created with the same proof.
     */
    @Test
    public void repeatedStartOfTheSameSessionMayUseTheProofAgain() {
        RadiusAttribute proof = proofOfALogin();
        handle(startOf("session-1", proof));
        handle(startOf("session-1", proof));
        verifySessionsCreated(2);
    }

    @Test
    public void twoLoginsStartTwoSessions() {
        handle(startOf("session-1", proofOfALogin()));
        handle(startOf("session-2", proofOfALogin()));
        verifySessionsCreated(2);
    }

    @Test
    public void usedProofIsForgottenWhenItHasExpiredAnyway() {
        handle(startOf("session-1", proofOfALogin()));
        assertEquals(singleUseObjects.lifespans().size(), 2);
        singleUseObjects.lifespans().forEach((key, seconds) -> {
            assertTrue(key.startsWith("radius.accept."), key);
            assertTrue(seconds >= AcceptProof.VALIDITY.toSeconds() && seconds <= 600, key);
        });
    }

    @Test
    public void deviceWithoutProofDoesNotUseTheSingleUseStore() {
        device(NasClient.builder("legacy-device")
                .addresses(List.of(CidrRange.parse("192.0.2.9")))
                .secret("legacy-device-Secret-0123").realms(List.of(NasClient.ANY_REALM))
                .accountingRequiresLogin(false).build());
        startNewSession();
        verifySessionsCreated(1);
        assertTrue(singleUseObjects.lifespans().isEmpty());
    }

    @Test
    public void deviceThatMayAccountWithoutLoginNeedsNoProof() {
        device(NasClient.builder("legacy-device")
                .addresses(List.of(CidrRange.parse("192.0.2.9")))
                .secret("legacy-device-Secret-0123").realms(List.of(NasClient.ANY_REALM))
                .accountingRequiresLogin(false).build());
        startNewSession();
        verify(userSessionProvider).createUserSession(null, realmModel, userModel, "USER",
                "0.0.0.0", "radius", false, null, null,
                UserSessionModel.SessionPersistenceState.PERSISTENT);
    }

    @Test
    public void testInit() {
        IAccountingSessionManager accountingSessionManager = this.accountingSessionManager.init();
        assertNotNull(accountingSessionManager);
    }

    @Test
    public void testUpdateContext() {
        this.accountingSessionManager.init().updateContext();
    }

    @Test
    public void testManageSessionCreate() {
        addProof(userModel, Time.currentTimeSeconds());
        startNewSession();
        UserSessionProvider userSessionProvider1 = verify(userSessionProvider);
        userSessionProvider1.createUserSession(null, realmModel, userModel, "USER", "0.0.0.0",
                "radius", false, null, null, UserSessionModel.SessionPersistenceState.PERSISTENT);
    }

    @Test
    public void testManageSessionNotExists() {
        request.addAttribute(ACCT_SESSION_ID, "new Session");
        request.addAttribute(ACCT_STATUS_TYPE, "Alive");
        assertFalse(this.accountingSessionManager.init()
                .updateContext().manageSession().isValidSession());
    }

    @Test
    public void testManageSessionLogout() {
        request.addAttribute(ACCT_SESSION_ID, "new Session");
        request.addAttribute(ACCT_STATUS_TYPE, "Alive");
        this.accountingSessionManager.init().updateContext().manageSession().logout();
    }

    @Test
    public void testManageSessionUnsupported() {
        request.addAttribute(ACCT_STATUS_TYPE, "Accounting-On");
        this.accountingSessionManager.init().updateContext().manageSession().logout();
    }

    @Test
    public void testManageSessionUpdateSession() {
        request.addAttribute(ACCT_SESSION_ID, RADIUS_SESSION_ID);
        request.addAttribute(ACCT_STATUS_TYPE, "Alive");
        this.accountingSessionManager.init().updateContext().manageSession();
    }

    @Test
    public void testManageSessionRemoveSession() {
        request.addAttribute(ACCT_SESSION_ID, RADIUS_SESSION_ID);
        request.addAttribute(ACCT_STATUS_TYPE, "Stop");
        IAccountingSessionManager manager = this.accountingSessionManager
                .init().updateContext().manageSession();
        verify(userSessionProvider).removeUserSession(realmModel,
                userSessionModel);
        assertFalse(manager.isValidSession());
    }

    private void sessionWasStartedBy(String device) {
        when(authenticatedClientSessionModel.getNote(AccountingSessionManager.RADIUS_DEVICE))
                .thenReturn(device);
    }

    private IAccountingSessionManager record(String statusType) {
        request.addAttribute(ACCT_SESSION_ID, RADIUS_SESSION_ID);
        request.addAttribute(ACCT_STATUS_TYPE, statusType);
        return this.accountingSessionManager.init().updateContext().manageSession();
    }

    /** A new session remembers its device. */
    @Test
    public void startRecordsTheDeviceOfTheSession() {
        addProof(userModel, Time.currentTimeSeconds());
        startNewSession();
        verify(authenticatedClientSessionModel)
                .setNote(AccountingSessionManager.RADIUS_DEVICE, "ip-client");
    }

    @Test
    public void deviceThatStartedTheSessionMayStopIt() {
        sessionWasStartedBy("ip-client");
        assertFalse(record("Stop").isValidSession());
        verify(userSessionProvider).removeUserSession(realmModel, userSessionModel);
    }

    /**
     * Another device, with a secret of its own, cannot end a session by naming the user and
     * the Acct-Session-Id.
     */
    @Test
    public void anotherDeviceCannotStopTheSession() {
        sessionWasStartedBy("the-other-device");
        record("Stop");
        verify(userSessionProvider, never()).removeUserSession(any(), any());
    }

    @Test
    public void anotherDeviceCannotUpdateTheSession() {
        sessionWasStartedBy("the-other-device");
        assertFalse(record("Alive").isValidSession());
    }

    @Test
    public void deviceThatStartedTheSessionMayUpdateIt() {
        sessionWasStartedBy("ip-client");
        assertTrue(record("Alive").isValidSession());
    }

    @Test
    public void testManageSessionRemovenewSession() {
        request.addAttribute(ACCT_SESSION_ID, "new Session");
        request.addAttribute(ACCT_STATUS_TYPE, "Stop");
        this.accountingSessionManager.init().updateContext().manageSession();
        verify(userSessionProvider, never()).removeUserSession(realmModel,
                userSessionModel);
    }


}
