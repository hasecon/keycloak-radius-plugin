package com.github.vzakharchenko.radius.dm.logout;

import com.github.vzakharchenko.radius.configuration.RadiusConfigHelper;
import com.github.vzakharchenko.radius.dm.jpa.DisconnectMessageManager;
import com.github.vzakharchenko.radius.dm.models.DisconnectMessageModel;
import com.github.vzakharchenko.radius.event.log.LogText;
import com.github.vzakharchenko.radius.models.CidrRange;
import com.github.vzakharchenko.radius.models.NasClient;
import org.jboss.logging.Logger;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.utils.KeycloakModelUtils;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Version 1.x recorded the device of a session under the name that reverse DNS gave for its
 * address. Since 2.0 a record holds the address itself and the name of the client in
 * radius.config. The open records of 1.x are rewritten once after the upgrade, so those
 * sessions can still be told apart by device and still be ended.
 *
 * <p>The name is looked up in DNS again, outside a transaction. An answer is only used if
 * radius.config names exactly that address for a client (not a range that contains it); the
 * Disconnect-Request for the session is signed with the secret of that client.
 */
public final class LegacyRecords {

    private static final Logger LOGGER = Logger.getLogger(LegacyRecords.class);

    /** Where a device of 1.x is now: its address, and the client that address belongs to. */
    public record Device(String address, String nasClient) {
    }

    private LegacyRecords() {
    }

    /**
     * @return the number of records that were rewritten
     */
    public static int convert(KeycloakSessionFactory factory) {
        return convert(factory, LegacyRecords::lookUp);
    }

    /* default */ static int convert(KeycloakSessionFactory factory,
                                     Function<String, Device> resolver) {
        Map<String, String> hostNames = KeycloakModelUtils.runJobInTransactionWithResult(
                factory, LegacyRecords::recordedByName);
        Map<String, Device> byName = new HashMap<>();
        Map<String, Device> byRecord = new HashMap<>();
        hostNames.forEach((id, name) -> {
            // an unknown name is kept as null, so it is looked up once
            if (!byName.containsKey(name)) {
                byName.put(name, resolver.apply(name));
            }
            Device device = byName.get(name);
            if (device != null) {
                byRecord.put(id, device);
            }
        });
        if (!byRecord.isEmpty()) {
            KeycloakModelUtils.runJobInTransaction(factory, session -> byRecord.forEach(
                    (id, device) -> new DisconnectMessageManager(session).assignDevice(id,
                            device.address(), device.nasClient())));
        }
        report(hostNames.size(), byRecord.size());
        return byRecord.size();
    }

    private static void report(int found, int converted) {
        if (converted > 0) {
            LOGGER.infof("%d RADIUS sessions recorded before 2.0 now carry the address and "
                    + "the client of their device", converted);
        }
        if (found > converted) {
            LOGGER.warnf("%d RADIUS sessions recorded before 2.0 name a device that is not "
                    + "a client in radius.config (any more); they cannot be disconnected and "
                    + "are closed when their Keycloak session ends", found - converted);
        }
    }

    /** @return record id and device name of the open records that hold no IP address */
    private static Map<String, String> recordedByName(KeycloakSession session) {
        Map<String, String> names = new HashMap<>();
        for (DisconnectMessageModel record
                : new DisconnectMessageManager(session).getActiveSessionsWithoutClient()) {
            String address = record.getAddress();
            if (address != null && !isAddress(address)) {
                names.put(record.getId(), address);
            }
        }
        return names;
    }

    private static boolean isAddress(String value) {
        try {
            CidrRange.address(value);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** Looks a name up; DNS in production. */
    /* default */ @FunctionalInterface interface NameService {
        InetAddress[] addressesOf(String hostName) throws UnknownHostException;
    }

    private static Device lookUp(String hostName) {
        return lookUp(hostName, InetAddress::getAllByName);
    }

    /**
     * @return the configured client behind the name, or null (kept in the map as "unknown")
     */
    /* default */ static Device lookUp(String hostName, NameService names) {
        try {
            for (InetAddress address : names.addressesOf(hostName)) {
                NasClient client = RadiusConfigHelper.getConfig().getRadiusSettings()
                        .findNasClient(address);
                if (client != null && namesExactly(client, address)) {
                    return new Device(address.getHostAddress(), client.getName());
                }
            }
        } catch (UnknownHostException e) {
            LOGGER.debugf("device name %s of a session recorded before 2.0 is unknown to DNS",
                    LogText.safe(hostName));
        }
        return null;
    }

    /**
     * An answer of DNS is not proof of who the device is. It is used only when radius.config
     * names that one address for a client; an address that merely lies in a range of a client
     * could be any host of that network, which would then receive the Disconnect-Request.
     */
    private static boolean namesExactly(NasClient client, InetAddress address) {
        return client.getAddresses().stream()
                .anyMatch(range -> range.isSingleAddress() && range.contains(address));
    }
}
