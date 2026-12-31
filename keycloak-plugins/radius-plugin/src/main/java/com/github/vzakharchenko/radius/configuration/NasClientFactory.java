package com.github.vzakharchenko.radius.configuration;

import com.github.vzakharchenko.radius.models.CidrRange;
import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.models.file.RadiusAccessModel;
import com.github.vzakharchenko.radius.models.file.RadiusClientModel;
import com.github.vzakharchenko.radius.models.file.RadiusConfigModel;
import com.github.vzakharchenko.radius.radius.handlers.protocols.ProtocolType;
import org.jboss.logging.Logger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Builds the list of trusted RADIUS clients from radius.config and refuses a configuration
 * that would leave the server open: weak secrets, unknown protocols, ambiguous addresses.
 */
public final class NasClientFactory {

    public static final String ANY_CLIENT = "any-client";
    private static final Logger LOGGER = Logger.getLogger(NasClientFactory.class);
    private static final String PREFIX = "radius.config: ";

    private NasClientFactory() {
    }

    public static List<NasClient> create(RadiusConfigModel config) {
        List<RadiusClientModel> models = config.getClients();
        List<NasClient> clients = new ArrayList<>(models.size() + 1);
        for (int i = 0; i < models.size(); i++) {
            clients.add(fromModel(models.get(i), i));
        }
        if (config.getRadiusIpAccess() != null) {
            config.getRadiusIpAccess().forEach(access -> clients.add(fromLegacy(access)));
        }
        addAnyClient(config, clients);
        checkUnique(clients);
        clients.forEach(NasClientFactory::warnAboutWeakSettings);
        return List.copyOf(clients);
    }

    private static NasClient fromModel(RadiusClientModel model, int index) {
        String name = model.getName() == null || model.getName().isBlank()
                ? "client-" + (index + 1) : model.getName().trim();
        String owner = "client \"" + name + '"';
        SecretPolicy.check(owner, model.getSharedSecret());
        return NasClient.builder(name)
                .addresses(addresses(owner, model.getAddresses()))
                .secret(model.getSharedSecret())
                .realms(realms(owner, model.getRealms()))
                .protocols(protocols(owner, model.getProtocols()))
                .requireMessageAuthenticator(model.isRequireMessageAuthenticator())
                .accounting(model.isAccounting())
                .accountingRequiresLogin(model.isAccountingRequiresLogin())
                .coaAddress(coaAddress(owner, model.getCoaAddress()))
                .build();
    }

    private static NasClient fromLegacy(RadiusAccessModel access) {
        String owner = "radiusIpAccess entry \"" + access.getIp() + '"';
        LOGGER.warnf("%s\"radiusIpAccess\" is deprecated and is not bound to realms; move %s "
                + "to \"clients\"", PREFIX, owner);
        SecretPolicy.check(owner, access.getSharedSecret());
        return NasClient.builder("radiusIpAccess-" + access.getIp())
                .addresses(addresses(owner, List.of(String.valueOf(access.getIp()))))
                .secret(access.getSharedSecret()).realms(List.of(NasClient.ANY_REALM)).build();
    }

    private static void addAnyClient(RadiusConfigModel config, List<NasClient> clients) {
        boolean hasGlobalSecret = config.getSharedSecret() != null
                && !config.getSharedSecret().isBlank();
        if (config.isAllowAnyClient()) {
            SecretPolicy.check("\"allowAnyClient\" (the top-level \"sharedSecret\")",
                    config.getSharedSecret());
            LOGGER.warnf("%s\"allowAnyClient\" is on: every address that knows the top-level "
                    + "shared secret is trusted. List the devices under \"clients\" instead.",
                    PREFIX);
            clients.add(NasClient.builder(ANY_CLIENT)
                    .addresses(List.of(CidrRange.parse("0.0.0.0/0"), CidrRange.parse("::/0")))
                    .secret(config.getSharedSecret())
                    .realms(List.of(NasClient.ANY_REALM)).build());
        } else if (hasGlobalSecret && clients.isEmpty()) {
            throw new IllegalStateException(PREFIX + "the top-level \"sharedSecret\" no longer "
                    + "admits every address. List the RADIUS devices under \"clients\", or set "
                    + "\"allowAnyClient\": true to keep the old behaviour.");
        } else if (hasGlobalSecret) {
            LOGGER.warnf("%sthe top-level \"sharedSecret\" is ignored because "
                    + "\"allowAnyClient\" is off", PREFIX);
        }
    }

    private static List<CidrRange> addresses(String owner, Collection<String> values) {
        if (values == null || values.isEmpty()) {
            throw new IllegalStateException(PREFIX + owner + " has no \"addresses\"");
        }
        List<CidrRange> ranges = new ArrayList<>(values.size());
        for (String value : values) {
            try {
                ranges.add(CidrRange.parse(value));
            } catch (IllegalArgumentException e) {
                throw new IllegalStateException(PREFIX + owner + ": " + e.getMessage(), e);
            }
        }
        return ranges;
    }

    /**
     * A device is bound to the realms it serves. Leaving the list out used to mean "every
     * realm", also the realms that are added later and the master realm; that now has to be
     * written down as {@link NasClient#ANY_REALM}.
     */
    /* default */ static List<String> realms(String owner, Collection<String> values) {
        if (values == null || values.isEmpty()) {
            throw new IllegalStateException(PREFIX + owner + " has no \"realms\". List the "
                    + "realms this device may authenticate against, or use [\"*\"] to allow "
                    + "every realm of this Keycloak.");
        }
        List<String> realms = new ArrayList<>(values.size());
        for (String value : values) {
            if (value == null || value.isBlank()) {
                throw new IllegalStateException(PREFIX + owner + " lists an empty realm name");
            }
            realms.add(value.trim());
        }
        return realms;
    }

    /* default */ static List<ProtocolType> protocols(String owner, Iterable<String> values) {
        List<ProtocolType> protocols = new ArrayList<>();
        if (values != null) {
            for (String value : values) {
                try {
                    protocols.add(ProtocolType.valueOf(value.trim().toUpperCase(Locale.ROOT)));
                } catch (IllegalArgumentException e) {
                    throw new IllegalStateException(PREFIX + owner + " lists the unknown "
                            + "protocol \"" + value + "\" (known: PAP, CHAP, MSCHAPV2)", e);
                }
            }
        }
        return protocols;
    }

    private static String coaAddress(String owner, String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            if (CidrRange.parse(value).isSingleAddress()) {
                return value.trim();
            }
        } catch (IllegalArgumentException e) {
            LOGGER.debug("invalid coaAddress", e);
        }
        throw new IllegalStateException(PREFIX + owner + ": \"coaAddress\" must be one literal "
                + "IP address");
    }

    private static void checkUnique(Collection<NasClient> clients) {
        Set<String> names = HashSet.newHashSet(clients.size());
        Set<CidrRange> ranges = HashSet.newHashSet(clients.size());
        for (NasClient client : clients) {
            if (!names.add(client.getName().toLowerCase(Locale.ROOT))) {
                throw new IllegalStateException(PREFIX + "two clients are named \""
                        + client.getName() + '"');
            }
            for (CidrRange range : client.getAddresses()) {
                if (!ranges.add(range)) {
                    throw new IllegalStateException(PREFIX + "the address " + range
                            + " is listed for more than one client");
                }
            }
        }
    }

    private static void warnAboutWeakSettings(NasClient client) {
        warnAboutAnyRealm(client);
        if (!client.isRequireMessageAuthenticator()) {
            LOGGER.warnf("%sclient \"%s\" does not require Message-Authenticator and is open "
                    + "to the BlastRADIUS attack (CVE-2024-3596)", PREFIX, client.getName());
        }
        if (client.allowsProtocol(ProtocolType.CHAP)
                || client.allowsProtocol(ProtocolType.MSCHAPV2)) {
            LOGGER.warnf("%sclient \"%s\" allows a legacy protocol (CHAP or MSCHAPv2), which "
                    + "needs a recoverable RADIUS password for every user", PREFIX,
                    client.getName());
        }
    }

    /* default */ static void warnAboutAnyRealm(NasClient client) {
        if (client.allowsAnyRealm()) {
            LOGGER.warnf("%sclient \"%s\" may authenticate against every realm of this "
                    + "Keycloak, also the master realm and realms that are added later. List "
                    + "its realms under \"realms\" instead of \"*\".", PREFIX, client.getName());
        }
    }
}
