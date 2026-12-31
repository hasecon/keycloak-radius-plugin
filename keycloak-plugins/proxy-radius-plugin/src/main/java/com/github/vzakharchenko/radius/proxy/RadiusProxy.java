package com.github.vzakharchenko.radius.proxy;

import com.github.vzakharchenko.radius.providers.IRadiusProxyProvider;
import com.github.vzakharchenko.radius.providers.IRadiusProxyProviderFactory;
import com.github.vzakharchenko.radius.providers.IUpstreamCall;
import com.github.vzakharchenko.radius.proxy.proxy.IComponentProxy;
import com.github.vzakharchenko.radius.proxy.proxy.RadiusComponentProxy;
import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.tinyradius.packet.AccessRequest;
import org.tinyradius.packet.AccountingRequest;
import org.tinyradius.packet.RadiusPacket;
import org.tinyradius.server.RequestCtx;

public class RadiusProxy implements IRadiusProxyProvider, IRadiusProxyProviderFactory {

    public static final String RADIUS_PROXY = "radius-proxy";

    private IComponentProxy componentProxy = new RadiusComponentProxy();

    @Override
    public IUpstreamCall prepare(KeycloakSession session, RequestCtx msg) {
        RadiusPacket request = msg.getRequest();
        if (request instanceof AccessRequest || request instanceof AccountingRequest) {
            return componentProxy.prepare(session, request);
        }
        throw new IllegalStateException(request + " (" + request
                .getClass() + ") does not have Handler");
    }

    @Override
    public IRadiusProxyProvider create(KeycloakSession session) {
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
        // nothing to release: every request uses a socket of its own
    }

    @Override
    public String getId() {
        return RADIUS_PROXY;
    }

    // use for testing only
    void setComponentProxy(IComponentProxy componentProxy) {
        this.componentProxy = componentProxy;
    }
}
