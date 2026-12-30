package com.github.vzakharchenko.radius.models.file;

import java.util.List;

/**
 * One entry of "clients" in radius.config: a device that may send RADIUS requests.
 */
public class RadiusClientModel {
    private String name;
    private List<String> addresses;
    private String sharedSecret;
    private List<String> realms;
    private List<String> protocols;
    private boolean requireMessageAuthenticator = true;
    private boolean accounting = true;
    private boolean accountingRequiresLogin = true;
    private String coaAddress;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<String> getAddresses() {
        return addresses;
    }

    public void setAddresses(List<String> addresses) {
        this.addresses = addresses;
    }

    public String getSharedSecret() {
        return sharedSecret;
    }

    public void setSharedSecret(String sharedSecret) {
        this.sharedSecret = sharedSecret;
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

    public String getCoaAddress() {
        return coaAddress;
    }

    public void setCoaAddress(String coaAddress) {
        this.coaAddress = coaAddress;
    }
}
