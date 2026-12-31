package com.github.vzakharchenko.radius.configuration;

import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.models.RadSecClient;
import com.github.vzakharchenko.radius.models.RadSecSettings;
import com.github.vzakharchenko.radius.models.file.RadSecClientModel;
import com.github.vzakharchenko.radius.models.file.RadSecSettingsModel;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Builds the RADIUS over TLS settings from radius.config. With RadSec switched on it refuses
 * a configuration in which anybody with any certificate could connect: a CA bundle and at
 * least one client with a certificate name or fingerprint are required.
 */
public final class RadSecFactory {

    private static final String PREFIX = "radius.config: radsec: ";
    private static final Pattern SHA256 = Pattern.compile("[0-9a-f]{64}");
    private static final int MAX_PORT = 65_535;

    private RadSecFactory() {
    }

    /**
     * @param udpClients the clients of the UDP listener; a RadSec client cannot share a name
     *                   with one of them
     */
    public static RadSecSettings create(RadSecSettingsModel model,
                                        Collection<NasClient> udpClients) {
        RadSecSettings settings = new RadSecSettings();
        if (model == null) {
            return settings;
        }
        settings.setCert(model.getCertificate());
        settings.setPrivKey(model.getPrivateKey());
        settings.setTrustedCertificates(model.getTrustedCertificates());
        settings.setUseRadSec(model.isUseRadSec());
        settings.setnThreads(model.getNumberThreads());
        settings.setPort(model.getPort());
        settings.setIdleTimeoutSeconds(model.getIdleTimeoutSeconds());
        settings.setMaxConnections(model.getMaxConnections());
        if (model.isUseRadSec()) {
            check(model);
            settings.setClients(clients(model.getClients(), udpClients));
        }
        return settings;
    }

    private static void check(RadSecSettingsModel model) {
        require(!isBlank(model.getCertificate()) && !isBlank(model.getPrivateKey()),
                "\"certificate\" and \"privateKey\" are required");
        require(!isBlank(model.getTrustedCertificates()), "\"trustedCertificates\" is "
                + "required: the PEM file with the CA certificates that sign the "
                + "certificates of the devices");
        require(model.getPort() > 0 && model.getPort() <= MAX_PORT, "\"port\" is not a port");
        require(model.getIdleTimeoutSeconds() > 0, "\"idleTimeoutSeconds\" must be positive");
        require(model.getMaxConnections() > 0, "\"maxConnections\" must be positive");
        require(!model.getClients().isEmpty(), "no devices are listed under \"clients\"; "
                + "without them nobody may connect");
    }

    private static List<RadSecClient> clients(List<RadSecClientModel> models,
                                              Collection<NasClient> udpClients) {
        Set<String> names = HashSet.newHashSet(models.size() + udpClients.size());
        udpClients.forEach(client -> names.add(client.getName().toLowerCase(Locale.ROOT)));
        Set<String> identities = new HashSet<>();
        List<RadSecClient> clients = new ArrayList<>(models.size());
        for (int i = 0; i < models.size(); i++) {
            RadSecClient client = client(models.get(i), i);
            String name = client.getNasClient().getName();
            require(names.add(name.toLowerCase(Locale.ROOT)),
                    "two clients are named \"" + name + '"');
            for (String identity : identities(client)) {
                require(identities.add(identity), "\"" + identity + "\" is listed for more "
                        + "than one client");
            }
            NasClientFactory.warnAboutAnyRealm(client.getNasClient());
            clients.add(client);
        }
        return clients;
    }

    private static List<String> identities(RadSecClient client) {
        List<String> identities = new ArrayList<>(client.getSubjects());
        identities.addAll(client.getFingerprints());
        return identities;
    }

    private static RadSecClient client(RadSecClientModel model, int index) {
        String name = isBlank(model.getName()) ? "radsec-client-" + (index + 1)
                : model.getName().trim();
        String owner = "client \"" + name + '"';
        List<String> subjects = Objects.requireNonNullElse(model.getSubjects(), List.of());
        List<String> fingerprints = Objects.requireNonNullElse(model.getFingerprints(), List.of());
        require(!subjects.isEmpty() || !fingerprints.isEmpty(), owner + " has neither "
                + "\"subjects\" nor \"fingerprints\": it could not be told from any other "
                + "holder of a certificate");
        subjects.forEach(subject -> require(!isBlank(subject) && !subject.contains("*"),
                owner + ": a subject must be one exact name, without wildcards"));
        fingerprints.forEach(print -> require(
                SHA256.matcher(RadSecClient.normalizeFingerprint(print)).matches(),
                owner + ": \"" + print + "\" is not a SHA-256 fingerprint"));
        NasClient nasClient = NasClient.builder(name)
                .secret(RadSecSettings.FIXED_SECRET)
                .realms(NasClientFactory.realms(owner, model.getRealms()))
                .protocols(NasClientFactory.protocols(owner, model.getProtocols()))
                .requireMessageAuthenticator(model.isRequireMessageAuthenticator())
                .accounting(model.isAccounting())
                .accountingRequiresLogin(model.isAccountingRequiresLogin())
                .build();
        return new RadSecClient(nasClient, subjects, fingerprints);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(PREFIX + message);
        }
    }
}
