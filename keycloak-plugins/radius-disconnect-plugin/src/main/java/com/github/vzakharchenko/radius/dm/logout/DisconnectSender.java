package com.github.vzakharchenko.radius.dm.logout;

import com.github.vzakharchenko.radius.event.log.LogText;
import com.github.vzakharchenko.radius.configuration.RadiusConfigHelper;
import com.github.vzakharchenko.radius.dm.jpa.DisconnectMessageManager;
import com.github.vzakharchenko.radius.dm.jpa.DmTableManager;
import com.github.vzakharchenko.radius.dm.models.DisconnectMessageModel;
import com.github.vzakharchenko.radius.event.log.EventLoggerUtils;
import com.github.vzakharchenko.radius.models.CidrRange;
import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.models.RadiusServerSettings;
import com.github.vzakharchenko.radius.radius.RadiusLibraryUtils;
import com.github.vzakharchenko.radius.radius.client.RadiusRequester;
import com.github.vzakharchenko.radius.radius.dictionary.DictionaryLoader;
import org.jboss.logging.Logger;
import org.keycloak.events.EventBuilder;
import org.keycloak.events.EventType;
import org.keycloak.models.ClientModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.RealmModel;
import org.keycloak.models.utils.KeycloakModelUtils;
import org.tinyradius.packet.PacketType;
import org.tinyradius.packet.RadiusPacket;

import java.net.InetSocketAddress;

import static org.tinyradius.packet.RadiusPackets.nextPacketId;

/**
 * Tells a device to end a RADIUS session (Disconnect-Request, RFC 5176) and records what the
 * device answered.
 * <p>
 * The request goes to the address the configuration gives for the device ("coaAddress") or,
 * without one, to the address its accounting records came from. It never goes to an address
 * the device merely claimed in NAS-IP-Address. The shared secret comes from radius.config.
 * The network is not touched while a database transaction is open.
 */
public class DisconnectSender {

    public static final String ERROR_CAUSE = "Error-Cause";
    private static final Logger LOGGER = Logger.getLogger(DisconnectSender.class);

    private final KeycloakSessionFactory sessionFactory;
    private IDisconnectClient client = (request, target, secret) ->
            RadiusRequester.request(request, target, secret, false);

    public DisconnectSender(KeycloakSessionFactory sessionFactory) {
        this.sessionFactory = sessionFactory;
    }

    private static RadiusServerSettings settings() {
        return RadiusConfigHelper.getConfig().getRadiusSettings();
    }

    /**
     * @return the device of the session as radius.config knows it now, or null
     */
    protected static NasClient nasClient(DisconnectMessageModel dmm) {
        RadiusServerSettings settings = settings();
        String name = dmm.getNasClient();
        if (name != null) {
            return settings.findNasClient(name);
        }
        try {
            // a session recorded before 2.0 only has the address of the device
            return settings.findNasClient(CidrRange.address(dmm.getAddress()));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * @return where the Disconnect-Request for the session goes, or null if that is unknown
     */
    protected static InetSocketAddress target(DisconnectMessageModel dmm, NasClient nas) {
        String address = nas.getCoaAddress() == null ? dmm.getAddress() : nas.getCoaAddress();
        try {
            return new InetSocketAddress(CidrRange.address(address),
                    settings().getCoASettings().getCoaPort());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Collects, inside a transaction, what is needed to send the request.
     *
     * @return the job, or null when the device of the session is not (or no longer) configured;
     * that is counted as a failed attempt
     */
    public DisconnectJob prepare(KeycloakSession session, DisconnectMessageModel dmm) {
        NasClient nas = nasClient(dmm);
        if (nas == null || target(dmm, nas) == null) {
            LOGGER.warnf("RADIUS session %s cannot be disconnected: its device is not a "
                    + "configured client or has no usable address",
                    LogText.safe(dmm.getRadiusSessionId()));
            new DisconnectMessageManager(session).increaseEndAttempts(dmm,
                    "device is not a configured RADIUS client");
            return null;
        }
        return new DisconnectJob(dmm, DictionaryLoader.getInstance().loadDictionary(session),
                nas);
    }

    /**
     * Sends the request, without a transaction, and records the answer in a transaction of
     * its own.
     */
    public void execute(DisconnectJob job) {
        RadiusPacket answer = null;
        try {
            answer = send(job);
        } catch (RuntimeException e) {
            LOGGER.error("Disconnect-Request for RADIUS session "
                    + LogText.safe(job.session().getRadiusSessionId()) + " failed", e);
        }
        RadiusPacket received = answer;
        KeycloakModelUtils.runJobInTransaction(sessionFactory,
                session -> record(session, job.session(), received));
    }

    private RadiusPacket send(DisconnectJob job) {
        DisconnectMessageModel dmm = job.session();
        InetSocketAddress target = target(dmm, job.client());
        RadiusPacket request = new RadiusPacket(job.dictionary(),
                PacketType.DISCONNECT_REQUEST, nextPacketId());
        prepareDisconnectMessagePacket(request, dmm);
        LOGGER.infof("Disconnect-Request for RADIUS session %s to %s (client \"%s\")",
                LogText.safe(dmm.getRadiusSessionId()), target, job.client().getName());
        return client.request(request, target, job.client().getSecret());
    }

    private static void add(RadiusPacket packet, String name, String value) {
        if (value != null && !value.isEmpty()) {
            packet.addAttribute(name, value);
        }
    }

    protected void prepareDisconnectMessagePacket(RadiusPacket dmPacket,
                                                  DisconnectMessageModel dm) {
        dmPacket.addAttribute("Acct-Session-Id", dm.getRadiusSessionId());
        add(dmPacket, "NAS-IP-Address", dm.getNasIp());
        add(dmPacket, "Calling-Station-Id", dm.getCallingStationId());
        RadiusLibraryUtils.setUserName(dmPacket, dm.getUserName());
        add(dmPacket, "NAS-Port", dm.getNasPort());
        add(dmPacket, "NAS-Port-Type", dm.getNasPortType());
        add(dmPacket, "Framed-IP-Address", dm.getFramedIp());
        add(dmPacket, "Called-Station-Id", dm.getCalledStationId());
    }

    /** Stores the outcome; runs inside a transaction. */
    protected void record(KeycloakSession session, DisconnectMessageModel dmm,
                          RadiusPacket answer) {
        DmTableManager manager = new DisconnectMessageManager(session);
        if (answer == null) {
            manager.increaseEndAttempts(dmm, "no answer from the device");
        } else if (answer.getType() == PacketType.DISCONNECT_ACK) {
            manager.successEndSession(dmm);
        } else {
            String cause = answer.getAttributeValue(ERROR_CAUSE);
            manager.failEndSession(dmm, cause);
            sendErrorEvent(session, dmm, cause);
        }
    }

    private void sendErrorEvent(KeycloakSession session, DisconnectMessageModel dmm,
                                String cause) {
        RealmModel realm = session.realms().getRealm(dmm.getRealmId());
        if (realm == null) {
            return;
        }
        session.getContext().setRealm(realm);
        EventBuilder event = new EventBuilder(realm, session).event(EventType.LOGOUT_ERROR)
                .ipAddress(dmm.getAddress()).user(dmm.getUserId())
                .detail(EventLoggerUtils.RADIUS_MESSAGE, "the device refused to end RADIUS "
                        + "session " + dmm.getRadiusSessionId() + ": " + cause);
        ClientModel clientModel = realm.getClientById(dmm.getClientId());
        if (clientModel != null) {
            event.client(clientModel);
        }
        event.error("radius_disconnect_refused");
    }

    // use for testing only
    /* default */ void setClient(IDisconnectClient client) {
        this.client = client;
    }
}
