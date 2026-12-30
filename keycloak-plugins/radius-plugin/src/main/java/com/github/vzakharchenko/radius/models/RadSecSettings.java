package com.github.vzakharchenko.radius.models;

import java.util.Collection;
import java.util.List;

public class RadSecSettings {
    /** The shared secret of every RADIUS over TLS connection (RFC 6614, section 2.3). */
    public static final String FIXED_SECRET = "radsec";

    private String privKey = "";
    private int nThreads = 8;
    private String cert = "";
    private String trustedCertificates = "";
    private boolean useRadSec;
    private int port = 2083;
    private int idleTimeoutSeconds = 120;
    private int maxConnections = 256;
    private List<RadSecClient> clients = List.of();

    public String getPrivKey() {
        return privKey;
    }

    public void setPrivKey(String privKey) {
        this.privKey = privKey;
    }

    public String getCert() {
        return cert;
    }

    public void setCert(String cert) {
        this.cert = cert;
    }

    public String getTrustedCertificates() {
        return trustedCertificates;
    }

    public void setTrustedCertificates(String trustedCertificates) {
        this.trustedCertificates = trustedCertificates;
    }

    public boolean isUseRadSec() {
        return useRadSec;
    }

    public void setUseRadSec(boolean useRadSec) {
        this.useRadSec = useRadSec;
    }

    public int getnThreads() {
        return nThreads;
    }

    public void setnThreads(int nThreads) {
        this.nThreads = nThreads;
    }

    public int getPort() {
        return port;
    }

    public void setPort(int port) {
        this.port = port;
    }

    public int getIdleTimeoutSeconds() {
        return idleTimeoutSeconds;
    }

    public void setIdleTimeoutSeconds(int idleTimeoutSeconds) {
        this.idleTimeoutSeconds = idleTimeoutSeconds;
    }

    public int getMaxConnections() {
        return maxConnections;
    }

    public void setMaxConnections(int maxConnections) {
        this.maxConnections = maxConnections;
    }

    public List<RadSecClient> getClients() {
        return clients;
    }

    public void setClients(Collection<RadSecClient> clients) {
        this.clients = List.copyOf(clients);
    }

    /**
     * @return the client the verified certificate belongs to, or null: the connection must
     * then be closed
     */
    public RadSecClient findClient(Collection<String> certificateNames, String sha256) {
        return clients.stream().filter(client -> client.matches(certificateNames, sha256))
                .findFirst().orElse(null);
    }
}
