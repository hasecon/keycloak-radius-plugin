package com.github.vzakharchenko.radius.models;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Collection;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * A RADIUS server that requests are forwarded to. It is defined by the administrator of the
 * server in radius.config; a role or group in Keycloak can only point at it by name, so a
 * realm administrator cannot send passwords to an address of their own choosing.
 */
public final class RadiusUpstream {

    private final String name;
    private final InetAddress address;
    private final int authPort;
    private final int accountingPort;
    private final String secret;
    private final boolean requireMessageAuthenticator;
    private final Set<String> replyAttributes;

    private RadiusUpstream(Builder builder) {
        this.name = builder.name;
        this.address = builder.address;
        this.authPort = builder.authPort;
        this.accountingPort = builder.accountingPort;
        this.secret = builder.secret;
        this.requireMessageAuthenticator = builder.requireMessageAuthenticator;
        this.replyAttributes = builder.replyAttributes;
    }

    public static Builder builder(String name, InetAddress address) {
        return new Builder(name, address);
    }

    public String getName() {
        return name;
    }

    public InetSocketAddress authEndpoint() {
        return new InetSocketAddress(address, authPort);
    }

    public InetSocketAddress accountingEndpoint() {
        return new InetSocketAddress(address, accountingPort);
    }

    public String getSecret() {
        return secret;
    }

    /**
     * @return true if an answer to an Access-Request without Message-Authenticator is ignored
     */
    public boolean isRequireMessageAuthenticator() {
        return requireMessageAuthenticator;
    }

    /**
     * @return true if the answers of this server are passed on whole; false if only the
     * attributes listed under "replyAttributes" are
     */
    public boolean passesEveryReplyAttribute() {
        return replyAttributes == null;
    }

    /**
     * @param attributeName the name of an attribute as the dictionary has it, or null for an
     *                      attribute the dictionary does not know
     * @return true if that attribute of an Access-Accept of this server may reach the device
     */
    public boolean allowsReplyAttribute(String attributeName) {
        return replyAttributes == null || attributeName != null
                && replyAttributes.contains(attributeName.toLowerCase(Locale.ROOT));
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof RadiusUpstream && ((RadiusUpstream) other).name.equals(name);
    }

    @Override
    public int hashCode() {
        return name.hashCode();
    }

    @Override
    public String toString() {
        return "upstream \"" + name + "\" (" + address.getHostAddress() + ')';
    }

    /** Collects the settings of one upstream server. */
    public static final class Builder {
        private final String name;
        private final InetAddress address;
        private int authPort = 1812;
        private int accountingPort = 1813;
        private String secret;
        private boolean requireMessageAuthenticator = true;
        private Set<String> replyAttributes;

        private Builder(String name, InetAddress address) {
            this.name = name;
            this.address = address;
        }

        public Builder authPort(int value) {
            this.authPort = value;
            return this;
        }

        public Builder accountingPort(int value) {
            this.accountingPort = value;
            return this;
        }

        public Builder secret(String value) {
            this.secret = value;
            return this;
        }

        public Builder requireMessageAuthenticator(boolean value) {
            this.requireMessageAuthenticator = value;
            return this;
        }

        /**
         * @param names the attributes of an Access-Accept that are passed on to the device;
         *              null passes on all of them, an empty collection none
         */
        public Builder replyAttributes(Collection<String> names) {
            if (names != null) {
                this.replyAttributes = lowerCase(names);
            }
            return this;
        }

        private static Set<String> lowerCase(Collection<String> names) {
            Set<String> lower = HashSet.newHashSet(names.size());
            names.forEach(value -> lower.add(value.trim().toLowerCase(Locale.ROOT)));
            return Set.copyOf(lower);
        }

        public RadiusUpstream build() {
            return new RadiusUpstream(this);
        }
    }
}
