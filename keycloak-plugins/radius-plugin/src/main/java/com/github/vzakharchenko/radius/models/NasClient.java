package com.github.vzakharchenko.radius.models;

import com.github.vzakharchenko.radius.radius.handlers.protocols.ProtocolType;

import org.keycloak.models.KeycloakSession;

import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A device that may talk RADIUS to this server (a NAS: switch, access point, VPN gateway), as
 * configured in radius.config. Everything the server trusts about a peer comes from here.
 */
public final class NasClient {

    /** In "realms" of radius.config: this client may authenticate against every realm. */
    public static final String ANY_REALM = "*";

    private static final String SESSION_ATTRIBUTE = "RADIUS_NAS_CLIENT";

    private final String name;
    private final List<CidrRange> addresses;
    private final String secret;
    private final Set<String> realms;
    private final Set<ProtocolType> protocols;
    private final boolean requireMessageAuthenticator;
    private final boolean accounting;
    private final boolean accountingRequiresLogin;
    private final String coaAddress;

    private NasClient(Builder builder) {
        this.name = builder.name;
        this.addresses = List.copyOf(builder.addresses);
        this.secret = builder.secret;
        this.realms = builder.realms.stream().map(String::trim)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        this.protocols = builder.protocols.isEmpty()
                ? EnumSet.of(ProtocolType.PAP) : EnumSet.copyOf(builder.protocols);
        this.requireMessageAuthenticator = builder.requireMessageAuthenticator;
        this.accounting = builder.accounting;
        this.accountingRequiresLogin = builder.accountingRequiresLogin;
        this.coaAddress = builder.coaAddress;
    }

    public static Builder builder(String name) {
        return new Builder(name);
    }

    public String getName() {
        return name;
    }

    public List<CidrRange> getAddresses() {
        return addresses;
    }

    public String getSecret() {
        return secret;
    }

    public byte[] secretBytes() {
        return secret.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * @return the realms this client may authenticate against; {@link #ANY_REALM} stands for
     * every realm, and a client without realms may use none
     */
    public Set<String> getRealms() {
        return Set.copyOf(realms);
    }

    /**
     * @param realmName the name of a realm, spelled as Keycloak has it: realm names are case
     *                  sensitive, here as in Keycloak
     */
    public boolean allowsRealm(String realmName) {
        return realmName != null
                && (realms.contains(ANY_REALM) || realms.contains(realmName));
    }

    /**
     * @return true if the client is not bound to realms: it was configured with
     * {@link #ANY_REALM}
     */
    public boolean allowsAnyRealm() {
        return realms.contains(ANY_REALM);
    }

    /**
     * @return the realm to use when a request names none: the first one listed for this client,
     * or null if it lists no realm by name
     */
    public String defaultRealm() {
        return realms.stream().filter(realm -> !ANY_REALM.equals(realm)).findFirst()
                .orElse(null);
    }

    public Set<ProtocolType> getProtocols() {
        return EnumSet.copyOf(protocols);
    }

    public boolean allowsProtocol(ProtocolType type) {
        return protocols.contains(type);
    }

    public boolean isRequireMessageAuthenticator() {
        return requireMessageAuthenticator;
    }

    public boolean isAccounting() {
        return accounting;
    }

    /**
     * @return true if an Accounting Start of this device only creates a Keycloak session
     * when it carries the Class attribute of a recent Access-Accept (the default)
     */
    public boolean isAccountingRequiresLogin() {
        return accountingRequiresLogin;
    }

    /**
     * @return where Disconnect and CoA requests for this client go, or null for the address a
     * session was started from
     */
    public String getCoaAddress() {
        return coaAddress;
    }

    /**
     * @return the length of the longest matching prefix, or -1 if the address is not covered
     */
    public int match(InetAddress address) {
        int best = -1;
        for (CidrRange range : addresses) {
            if (range.contains(address)) {
                best = Math.max(best, range.getPrefixLength());
            }
        }
        return best;
    }

    /**
     * @return the client that sent the request this session handles, or null
     */
    public static NasClient of(KeycloakSession session) {
        return session.getAttribute(SESSION_ATTRIBUTE, NasClient.class);
    }

    /**
     * Records on the session which client sent the request it handles.
     */
    public void attachTo(KeycloakSession session) {
        session.setAttribute(SESSION_ATTRIBUTE, this);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof NasClient && ((NasClient) other).name.equals(name);
    }

    @Override
    public int hashCode() {
        return name.hashCode();
    }

    @Override
    public String toString() {
        // never include the secret
        return "NasClient{" + name + ' ' + addresses + '}';
    }

    public static final class Builder {
        private final String name;
        private Collection<CidrRange> addresses = List.of();
        private String secret;
        private Collection<String> realms = List.of();
        private Collection<ProtocolType> protocols = List.of();
        private boolean requireMessageAuthenticator = true;
        private boolean accounting = true;
        private boolean accountingRequiresLogin = true;
        private String coaAddress;

        private Builder(String name) {
            this.name = name;
        }

        public Builder addresses(Collection<CidrRange> values) {
            this.addresses = values;
            return this;
        }

        public Builder secret(String value) {
            this.secret = value;
            return this;
        }

        public Builder realms(Collection<String> values) {
            this.realms = values;
            return this;
        }

        public Builder protocols(Collection<ProtocolType> values) {
            this.protocols = values;
            return this;
        }

        public Builder requireMessageAuthenticator(boolean value) {
            this.requireMessageAuthenticator = value;
            return this;
        }

        public Builder accounting(boolean value) {
            this.accounting = value;
            return this;
        }

        public Builder accountingRequiresLogin(boolean value) {
            this.accountingRequiresLogin = value;
            return this;
        }

        public Builder coaAddress(String value) {
            this.coaAddress = value;
            return this;
        }

        public NasClient build() {
            return new NasClient(this);
        }
    }
}
