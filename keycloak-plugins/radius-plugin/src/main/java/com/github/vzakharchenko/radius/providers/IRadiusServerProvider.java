package com.github.vzakharchenko.radius.providers;

import org.keycloak.models.RealmModel;
import org.keycloak.provider.Provider;

public interface IRadiusServerProvider extends Provider {

    boolean init(RealmModel realmModel);

    /**
     * Closes the listener and releases its threads. Called once, when Keycloak stops;
     * {@link #close()} is called at the end of every Keycloak session and must not do this.
     */
    default void stop() {
        // nothing to release
    }
}
