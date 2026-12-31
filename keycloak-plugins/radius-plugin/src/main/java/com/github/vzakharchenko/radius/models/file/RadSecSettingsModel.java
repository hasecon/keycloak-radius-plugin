package com.github.vzakharchenko.radius.models.file;

import java.util.ArrayList;
import java.util.List;

/**
 * "radsec" in radius.config: RADIUS over TLS (RFC 6614).
 */
public class RadSecSettingsModel {
    private String privateKey = "";
    private String certificate = "";
    private String trustedCertificates = "";
    private int numberThreads = 8;
    private boolean useRadSec;
    private int port = 2083;
    private int idleTimeoutSeconds = 120;
    private int maxConnections = 256;
    private List<RadSecClientModel> clients = new ArrayList<>();

    public String getPrivateKey() {
        return privateKey;
    }

    public void setPrivateKey(String privateKey) {
        this.privateKey = privateKey;
    }

    public String getCertificate() {
        return certificate;
    }

    public void setCertificate(String certificate) {
        this.certificate = certificate;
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

    public int getNumberThreads() {
        return numberThreads;
    }

    public void setNumberThreads(int numberThreads) {
        this.numberThreads = numberThreads;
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

    public List<RadSecClientModel> getClients() {
        return clients;
    }

    public void setClients(List<RadSecClientModel> clients) {
        this.clients = clients == null ? new ArrayList<>() : clients;
    }
}
