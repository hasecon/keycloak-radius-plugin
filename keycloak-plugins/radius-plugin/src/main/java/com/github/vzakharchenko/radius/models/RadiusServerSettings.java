package com.github.vzakharchenko.radius.models;

import com.github.vzakharchenko.radius.radius.handlers.protocols.ProtocolType;

import javax.crypto.SecretKey;
import java.net.InetAddress;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

public class RadiusServerSettings {
    private SecretKey credentialKey;
    private int authPort;
    private boolean useUdpRadius;
    private int accountPort;
    private int numberThreads;
    private final Set<ProtocolType> otpWithoutPassword = EnumSet.noneOf(ProtocolType.class);
    private String externalDictionary;
    private RadSecSettings radSecSettings;
    private CoASettings coASettings;
    private List<NasClient> nasClients = List.of();
    private Map<String, RadiusUpstream> upstreams = Map.of();
    private boolean requireBruteForceDetection = true;

    public int getAuthPort() {
        return authPort;
    }

    public void setAuthPort(int authPort) {
        this.authPort = authPort;
    }

    public int getAccountPort() {
        return accountPort;
    }

    public void setAccountPort(int accountPort) {
        this.accountPort = accountPort;
    }

    public List<NasClient> getNasClients() {
        return nasClients;
    }

    public void setNasClients(Collection<NasClient> nasClients) {
        this.nasClients = List.copyOf(nasClients);
    }

    /**
     * @return the configured client whose address range fits best, or null for an unknown peer
     */
    public NasClient findNasClient(InetAddress address) {
        NasClient best = null;
        int bestPrefix = -1;
        for (NasClient client : nasClients) {
            int prefix = client.match(address);
            if (prefix > bestPrefix) {
                best = client;
                bestPrefix = prefix;
            }
        }
        return best;
    }

    public void setUpstreams(Collection<RadiusUpstream> values) {
        Map<String, RadiusUpstream> byName = HashMap.newHashMap(values.size());
        values.forEach(upstream -> byName.put(
                upstream.getName().toLowerCase(Locale.ROOT), upstream));
        this.upstreams = Map.copyOf(byName);
    }

    public Collection<RadiusUpstream> getUpstreams() {
        return upstreams.values();
    }

    /**
     * @return the upstream RADIUS server of that name in radius.config, or null
     */
    public RadiusUpstream findUpstream(String name) {
        return name == null ? null : upstreams.get(name.trim().toLowerCase(Locale.ROOT));
    }

    /**
     * @return the configured client of that name, or null
     */
    public NasClient findNasClient(String name) {
        return nasClients.stream().filter(client -> client.getName().equalsIgnoreCase(name))
                .findFirst().orElse(null);
    }

    public boolean isUseUdpRadius() {
        return useUdpRadius;
    }

    public void setUseUdpRadius(boolean useUdpRadius) {
        this.useUdpRadius = useUdpRadius;
    }

    public RadSecSettings getRadSecSettings() {
        return radSecSettings;
    }

    public void setRadSecSettings(RadSecSettings radSecSettings) {
        this.radSecSettings = radSecSettings;
    }

    public int getNumberThreads() {
        return numberThreads;
    }

    public void setNumberThreads(int numberThreads) {
        this.numberThreads = numberThreads;
    }

    public CoASettings getCoASettings() {
        return coASettings;
    }

    public void setCoASettings(CoASettings coASettings) {
        this.coASettings = coASettings;
    }

    public boolean isOtpWithoutPassword(ProtocolType type) {
        return otpWithoutPassword.contains(type);
    }

    public void addOtpWithoutPassword(ProtocolType type) {
        this.otpWithoutPassword.add(type);
    }

    public void removeOtpWithoutPassword(ProtocolType type) {
        this.otpWithoutPassword.remove(type);
    }

    public String getExternalDictionary() {
        return externalDictionary;
    }

    public void setExternalDictionary(String externalDictionary) {
        this.externalDictionary = externalDictionary;
    }

    /**
     * CHAP and MSCHAPv2 need a RADIUS password per user that can be read back.
     *
     * @return the name of a client (UDP or RadSec) that may use one of them, if any
     */
    public Optional<String> legacyProtocolClient() {
        Stream<NasClient> radSec = radSecSettings == null ? Stream.empty()
                : radSecSettings.getClients().stream().map(RadSecClient::getNasClient);
        return Stream.concat(nasClients.stream(), radSec)
                .filter(client -> client.allowsProtocol(ProtocolType.CHAP)
                        || client.allowsProtocol(ProtocolType.MSCHAPV2))
                .map(NasClient::getName).findFirst();
    }

    /**
     * @return true (the default) if a RADIUS login is refused in a realm that does not lock
     * accounts after failed attempts
     */
    public boolean isRequireBruteForceDetection() {
        return requireBruteForceDetection;
    }

    public void setRequireBruteForceDetection(boolean requireBruteForceDetection) {
        this.requireBruteForceDetection = requireBruteForceDetection;
    }

    /** @return the key that encrypts stored RADIUS passwords, or null if none is configured */
    public SecretKey getCredentialKey() {
        return credentialKey;
    }

    public void setCredentialKey(SecretKey credentialKey) {
        this.credentialKey = credentialKey;
    }
}
