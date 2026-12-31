package com.github.vzakharchenko.radius.dm.logout;

import com.github.vzakharchenko.radius.event.log.LogText;
import com.github.vzakharchenko.radius.configuration.RadiusConfigHelper;
import com.github.vzakharchenko.radius.dm.jpa.DisconnectMessageManager;
import com.github.vzakharchenko.radius.dm.jpa.DmTableManager;
import com.github.vzakharchenko.radius.dm.models.DisconnectMessageModel;
import com.github.vzakharchenko.radius.dm.models.DisconnectMessageModelBuilder;
import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.providers.IRadiusCOAProvider;
import com.github.vzakharchenko.radius.providers.IRadiusCOAProviderFactory;
import com.github.vzakharchenko.radius.radius.handlers.session.AccountingSessionManager;
import com.github.vzakharchenko.radius.radius.handlers.session.KeycloakSessionUtils;
import com.github.vzakharchenko.radius.radius.handlers.session.RadiusAccountState;
import com.github.vzakharchenko.radius.radius.holder.IRadiusUserInfo;
import org.jboss.logging.Logger;
import org.keycloak.Config;
import org.keycloak.cluster.ClusterProvider;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.utils.KeycloakModelUtils;
import org.keycloak.services.scheduled.ScheduledTaskRunner;
import org.keycloak.timer.TimerProvider;
import org.tinyradius.packet.AccountingRequest;

import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Keeps a record of the RADIUS sessions that accounting reports, and tells the device to end
 * a session whose Keycloak session is gone: when the device reports on it, and once a minute
 * for all sessions on record. In a cluster that check runs on one node at a time.
 */
public class RadiusLogout implements IRadiusCOAProvider,
        IRadiusCOAProviderFactory<IRadiusCOAProvider> {

    public static final String RADIUS_LOGOUT_FACTORY = "radius-logout-factory";
    public static final String CLEAR_SESSIONS_TASK = "ClearExpiredRadiusSessions";
    public static final String ACCT_TERMINATE_CAUSE = "Acct-Terminate-Cause";
    /** One run does not take on more: an unreachable device costs seconds each time. */
    public static final int MAX_JOBS_PER_SWEEP = 50;

    private static final Logger LOGGER = Logger.getLogger(RadiusLogout.class);
    private static final long SWEEP_INTERVAL_MILLIS = 60_000L;
    /**
     * How long the cluster keeps the check reserved for the node that runs it, if that node
     * does not finish or dies. Longer than a check can take when no device answers.
     */
    private static final int SWEEP_LOCK_SECONDS = 900;

    private final AtomicBoolean sweeping = new AtomicBoolean();
    /**
     * The check of all sessions has a thread of its own: it may wait minutes for devices that
     * do not answer, and must not hold up the request for a session a device just reported.
     */
    private final ExecutorService sweeper = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "radius-disconnect-sweep");
        thread.setDaemon(true);
        return thread;
    });
    private final DisconnectQueue queue = new DisconnectQueue(this::send);
    private KeycloakSessionFactory sessionFactory;
    private DisconnectSender sender;
    /** Only used on the sweeper thread. */
    private boolean legacyRecordsConverted;

    @Override
    public IRadiusCOAProvider create(KeycloakSession session) {
        return new RadiusLogoutProvider(this);
    }

    @Override
    public void init(Config.Scope config) {
        // nothing to configure
    }

    /**
     * The scheduled check. Keycloak runs all its scheduled tasks on one timer thread, so the
     * work is handed over at once; a check that is still running is not started again.
     */
    protected void checkSessions(KeycloakSession session) {
        if (sweeping.compareAndSet(false, true)) {
            try {
                sweeper.execute(this::sweep);
            } catch (RejectedExecutionException e) {
                sweeping.set(false);
                LOGGER.debug("the check of RADIUS sessions is not started: shutting down", e);
            }
        }
    }

    /**
     * Runs the check on this node, unless another node of the cluster is running it. The
     * cluster lock is held until the check is done, so two nodes never send requests for the
     * same sessions at the same time. The session here only gives access to the lock; the
     * check opens its own transactions and sends without one.
     */
    protected void sweep() {
        try (KeycloakSession session = sessionFactory.create()) {
            boolean ranHere = session.getProvider(ClusterProvider.class)
                    .executeIfNotExecuted(CLEAR_SESSIONS_TASK, SWEEP_LOCK_SECONDS, () -> {
                        sweepOnThisNode();
                        return null;
                    }).isExecuted();
            if (!ranHere) {
                LOGGER.debug("another cluster node is checking the RADIUS sessions");
            }
        } catch (RuntimeException e) {
            LOGGER.error("the check of RADIUS sessions failed", e);
        } finally {
            sweeping.set(false);
        }
    }

    /** The sender is set in postInit, after the queue exists. */
    private void send(DisconnectJob job) {
        sender.execute(job);
    }

    /** Ends sessions whose Keycloak session is gone, then deletes old records. */
    private void sweepOnThisNode() {
        if (!legacyRecordsConverted) {
            LegacyRecords.convert(sessionFactory);
            legacyRecordsConverted = true;
        }
        List<DisconnectJob> jobs = KeycloakModelUtils.runJobInTransactionWithResult(
                sessionFactory, this::expiredSessions);
        jobs.forEach(queue::send);
        Instant endedBefore = Instant.now().minus(RadiusConfigHelper
                .getCoASettings().getRetention());
        int purged = KeycloakModelUtils.runJobInTransactionWithResult(sessionFactory,
                session -> new DisconnectMessageManager(session)
                        .purgeEndedSessions(endedBefore));
        if (purged > 0) {
            LOGGER.infof("Removed %d ended RADIUS sessions from the record", purged);
        }
    }

    private List<DisconnectJob> expiredSessions(KeycloakSession session) {
        return new DisconnectMessageManager(session).getAllActiveSessions().stream()
                .filter(dmm -> keycloakSessionIsGone(session, dmm))
                .limit(MAX_JOBS_PER_SWEEP)
                .map(dmm -> sender.prepare(session, dmm))
                .filter(Objects::nonNull).toList();
    }

    /** A record that cannot be checked is left for the next run; the others go on. */
    private static boolean keycloakSessionIsGone(KeycloakSession session,
                                                 DisconnectMessageModel dmm) {
        try {
            return !KeycloakSessionUtils.isActiveSession(session,
                    dmm.getKeycloakSessionId(), dmm.getRealmId());
        } catch (RuntimeException e) {
            LOGGER.warn("RADIUS session " + LogText.safe(dmm.getRadiusSessionId())
                    + " could not be checked", e);
            return false;
        }
    }

    private void timerSessions(KeycloakSession session) {
        TimerProvider provider = session.getProvider(TimerProvider.class);
        // every node starts its timer; which node does the work is settled in sweep()
        provider.schedule(new ScheduledTaskRunner(session.getKeycloakSessionFactory(),
                this::checkSessions), SWEEP_INTERVAL_MILLIS, CLEAR_SESSIONS_TASK);
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
        this.sessionFactory = factory;
        this.sender = new DisconnectSender(factory);
        KeycloakModelUtils.runJobInTransaction(factory, this::timerSessions);
    }

    /** Called once, when Keycloak stops; not at the end of a session. */
    @Override
    public void close() {
        sweeper.shutdownNow();
        queue.close();
    }

    @Override
    public String getId() {
        return RADIUS_LOGOUT_FACTORY;
    }


    private static String getAttr(String name, AccountingRequest request) {
        return request.getAttributeValue(name);
    }

    /** The literal IP address: no reverse DNS lookup, whose answer the peer could control. */
    private static String sourceIp(InetSocketAddress address) {
        return address.getAddress() == null ? address.getHostString()
                : address.getAddress().getHostAddress();
    }

    private static String nasClientName(KeycloakSession session) {
        NasClient nasClient = NasClient.of(session);
        return nasClient == null ? null : nasClient.getName();
    }

    @Override
    public void initSession(AccountingRequest request,
                            KeycloakSession session,
                            String sessionId) {
        IRadiusUserInfo radiusUserInfo = KeycloakSessionUtils
                .getRadiusUserInfo(session).getRadiusUserInfo();
        DisconnectMessageModel dm = DisconnectMessageModelBuilder.create()
                .radiusSessionId(getAttr("Acct-Session-Id", request))
                .address(sourceIp(radiusUserInfo.getAddress()))
                .nasClient(nasClientName(session))
                .realmId(radiusUserInfo.getRealmModel().getId())
                .userId(radiusUserInfo.getUserModel().getId())
                .clientId(radiusUserInfo.getClientModel().getId())
                .userName(request.getUserName())
                .nasPort(getAttr("NAS-Port", request))
                .nasPortType(getAttr("NAS-Port-Type", request))
                .nasIp(getAttr("NAS-IP-Address", request))
                .framedIp(getAttr("Framed-IP-Address", request))
                .callingStationId(getAttr("Calling-Station-Id", request))
                .calledStationId(getAttr("Called-Station-Id", request))
                .keycloakSessionId(sessionId).build();
        new DisconnectMessageManager(session).saveRadiusSession(dm);
    }

    /**
     * @return true if the record was made by the device that now reports on the session; a
     * device cannot end or disconnect the sessions of another
     */
    protected static boolean sameDevice(DisconnectMessageModel dm, KeycloakSession session,
                                        IRadiusUserInfo radiusUserInfo) {
        if (dm.getNasClient() != null) {
            return dm.getNasClient().equals(nasClientName(session));
        }
        return Objects.equals(dm.getAddress(), sourceIp(radiusUserInfo.getAddress()));
    }

    protected boolean isDeviceRequest(DmTableManager disconnectMessageManager,
                                      AccountingRequest request,
                                      DisconnectMessageModel dm) {
        RadiusAccountState radiusState = RadiusAccountState
                .getByRadiusState(request.getAttributeValue(
                        AccountingSessionManager.ACCT_STATUS_TYPE));
        if (radiusState == RadiusAccountState.STOP) {
            disconnectMessageManager.successEndSessionWithCause(
                    dm, request.getAttributeValue(ACCT_TERMINATE_CAUSE)
            );
            return true;
        }
        return false;
    }

    @Override
    public Runnable logout(AccountingRequest request, KeycloakSession session) {
        IRadiusUserInfo radiusUserInfo = KeycloakSessionUtils
                .getRadiusSessionInfo(session);
        DmTableManager disconnectMessageManager =
                new DisconnectMessageManager(session);
        DisconnectMessageModel dm = disconnectMessageManager.
                getDisconnectMessage(radiusUserInfo.getRealmModel().getId(),
                        request.getUserName(), getAttr("Acct-Session-Id", request));
        if (dm == null) {
            return null;
        }
        if (!sameDevice(dm, session, radiusUserInfo)) {
            LOGGER.warnf("accounting for RADIUS session %s ignored: it was started by "
                    + "another device", LogText.safe(dm.getRadiusSessionId()));
            return null;
        }
        if (isDeviceRequest(disconnectMessageManager, request, dm)) {
            return null;
        }
        DisconnectJob job = sender.prepare(session, dm);
        // a device that keeps reporting on the session gets one request at a time
        return job == null ? null : () -> queue.submit(job);
    }

    // use for testing only
    /* default */ void setSender(DisconnectSender sender) {
        this.sender = sender;
    }
}
