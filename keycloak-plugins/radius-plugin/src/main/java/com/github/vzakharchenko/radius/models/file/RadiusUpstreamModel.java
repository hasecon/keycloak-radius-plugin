package com.github.vzakharchenko.radius.models.file;

import java.util.List;

/**
 * One entry of "upstreams" in radius.config: a RADIUS server that requests are forwarded to.
 */
public class RadiusUpstreamModel {
    private String name;
    private String address;
    private int authPort = 1812;
    private int accountingPort = 1813;
    private String sharedSecret;
    private boolean requireMessageAuthenticator = true;
    private List<String> replyAttributes;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public int getAuthPort() {
        return authPort;
    }

    public void setAuthPort(int authPort) {
        this.authPort = authPort;
    }

    public int getAccountingPort() {
        return accountingPort;
    }

    public void setAccountingPort(int accountingPort) {
        this.accountingPort = accountingPort;
    }

    public String getSharedSecret() {
        return sharedSecret;
    }

    public void setSharedSecret(String sharedSecret) {
        this.sharedSecret = sharedSecret;
    }

    public boolean isRequireMessageAuthenticator() {
        return requireMessageAuthenticator;
    }

    public void setRequireMessageAuthenticator(boolean requireMessageAuthenticator) {
        this.requireMessageAuthenticator = requireMessageAuthenticator;
    }

    /**
     * @return the names of the attributes of an Access-Accept of this server that are passed
     * on to the device, or null (the default) to pass on all of them
     */
    public List<String> getReplyAttributes() {
        return replyAttributes;
    }

    public void setReplyAttributes(List<String> replyAttributes) {
        this.replyAttributes = replyAttributes;
    }
}
