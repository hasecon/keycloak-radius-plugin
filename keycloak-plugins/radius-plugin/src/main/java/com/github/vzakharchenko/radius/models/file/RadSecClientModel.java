package com.github.vzakharchenko.radius.models.file;

import java.util.List;

/**
 * One entry of "radsec.clients" in radius.config: a device that may connect with RADIUS over
 * TLS. It is recognised by its certificate, not by its address.
 */
public class RadSecClientModel {
    private String name;
    private List<String> subjects;
    private List<String> fingerprints;
    private List<String> realms;
    private List<String> protocols;
    private boolean requireMessageAuthenticator;
    private boolean accounting = true;
    private boolean accountingRequiresLogin = true;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<String> getSubjects() {
        return subjects;
    }

    public void setSubjects(List<String> subjects) {
        this.subjects = subjects;
    }

    public List<String> getFingerprints() {
        return fingerprints;
    }

    public void setFingerprints(List<String> fingerprints) {
        this.fingerprints = fingerprints;
    }

    public List<String> getRealms() {
        return realms;
    }

    public void setRealms(List<String> realms) {
        this.realms = realms;
    }

    public List<String> getProtocols() {
        return protocols;
    }

    public void setProtocols(List<String> protocols) {
        this.protocols = protocols;
    }

    public boolean isRequireMessageAuthenticator() {
        return requireMessageAuthenticator;
    }

    public void setRequireMessageAuthenticator(boolean requireMessageAuthenticator) {
        this.requireMessageAuthenticator = requireMessageAuthenticator;
    }

    public boolean isAccounting() {
        return accounting;
    }

    public void setAccounting(boolean accounting) {
        this.accounting = accounting;
    }

    public boolean isAccountingRequiresLogin() {
        return accountingRequiresLogin;
    }

    public void setAccountingRequiresLogin(boolean accountingRequiresLogin) {
        this.accountingRequiresLogin = accountingRequiresLogin;
    }
}
