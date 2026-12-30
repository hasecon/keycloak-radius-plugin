package com.github.vzakharchenko.radius.proxy.endpoints;

import com.github.vzakharchenko.radius.proxy.providers.IRadiusProxyEndpointProvider;
import com.github.vzakharchenko.radius.proxy.providers.IRadiusProxyEndpointProviderFactory;
import com.github.vzakharchenko.radius.radius.handlers.session.KeycloakSessionUtils;
import com.github.vzakharchenko.radius.radius.holder.IRadiusUserInfo;
import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.UserModel;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reads from a role or group which upstream RADIUS server the requests of a user go to. The
 * attribute names the server; its address and shared secret are in radius.config.
 */
public abstract class AbstractProxyEndpointProvider<T>
        implements IRadiusProxyEndpointProvider, IRadiusProxyEndpointProviderFactory {

    /** The role or group attribute that names an entry of "upstreams" in radius.config. */
    public static final String UPSTREAM_ATTRIBUTE = "RadiusProxyUpstream";

    /** Attributes of releases before 2.0, which held the address and the secret themselves. */
    private static final List<String> LEGACY_ATTRIBUTES = List.of(
            "AccessRequestAddress", "AccessRequestSecret",
            "AccountingRequestAddress", "AccountingRequestSecret");

    protected abstract void walker(T t, Map<String, Set<String>> attributes);

    protected abstract Collection<T> getTypes(UserModel userModel);

    private String upstreamName(T t) {
        Map<String, Set<String>> attributes = new HashMap<>();
        walker(t, attributes);
        Set<String> names = attributes.get(UPSTREAM_ATTRIBUTE);
        if (names != null && !names.isEmpty()) {
            return names.iterator().next().trim();
        }
        if (LEGACY_ATTRIBUTES.stream().anyMatch(attributes::containsKey)) {
            // forwarding silently switched off would let the user in without the upstream check
            throw new IllegalStateException("a role or group of the user still has the "
                    + "attributes AccessRequestAddress/AccessRequestSecret. Define the server "
                    + "under \"upstreams\" in radius.config and set the attribute "
                    + UPSTREAM_ATTRIBUTE + " to its name.");
        }
        return null;
    }

    @Override
    public String getUpstreamName(KeycloakSession session) {
        IRadiusUserInfo radiusSessionInfo = KeycloakSessionUtils.getRadiusSessionInfo(session);
        if (radiusSessionInfo != null) {
            for (T t : getTypes(radiusSessionInfo.getUserModel())) {
                String name = upstreamName(t);
                if (name != null && !name.isEmpty()) {
                    return name;
                }
            }
        }
        return null;
    }

    @Override
    public IRadiusProxyEndpointProvider create(KeycloakSession session) {
        return this;
    }

    @Override
    public void init(Config.Scope config) {
        // nothing to configure
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
        // nothing to prepare
    }

    @Override
    public void close() {
        // nothing to release
    }

}
