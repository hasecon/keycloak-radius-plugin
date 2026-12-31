package com.github.vzakharchenko.radius.providers;

import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.utils.KeycloakModelUtils;

public abstract class AbstractRadiusServerProviderFactory
        implements IRadiusServerProviderFactory<IRadiusServerProvider> {

    private IRadiusServerProvider radiusServerProvider;

    protected abstract IRadiusServerProvider createInstance(KeycloakSession session);

    @Override
    public IRadiusServerProvider create(KeycloakSession session) {
        if (radiusServerProvider == null) {
            radiusServerProvider = createInstance(session);
        }
        return radiusServerProvider;
    }

    @Override
    public void init(Config.Scope config) {

    }


    /** Called once, when Keycloak stops: the listener and its threads are released. */
    @Override
    public void close() {
        if (radiusServerProvider != null) {
            radiusServerProvider.stop();
        }
    }

    public abstract void postInit(KeycloakSession session,
                                  IRadiusServerProvider serverProvider);

    @Override
    public final void postInit(KeycloakSessionFactory factory) {
        KeycloakModelUtils.runJobInTransaction(factory, session ->
                postInit(session, create(session)));
    }

    // use for testing only
    public void setRadiusServer(IRadiusServerProvider radiusServer) {
        this.radiusServerProvider = radiusServer;
    }
}
