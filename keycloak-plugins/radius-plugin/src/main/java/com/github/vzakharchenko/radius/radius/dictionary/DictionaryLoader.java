package com.github.vzakharchenko.radius.radius.dictionary;

import com.github.vzakharchenko.radius.providers.IRadiusDictionaryProvider;
import org.jboss.logging.Logger;
import org.keycloak.models.KeycloakSession;
import org.tinyradius.dictionary.Dictionary;
import org.tinyradius.dictionary.MemoryDictionary;
import org.tinyradius.dictionary.WritableDictionary;

import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

public final class DictionaryLoader {

    private static final Logger LOGGER = Logger.getLogger(DictionaryLoader.class);

    private static final DictionaryLoader INSTANCE = new DictionaryLoader();

    // published only when it is complete, so a request never reads a half-filled dictionary
    private final AtomicReference<WritableDictionary> loaded = new AtomicReference<>();

    private DictionaryLoader() {
    }

    public static DictionaryLoader getInstance() {
        return INSTANCE;
    }

    public Dictionary loadDictionary(KeycloakSession session) {
        WritableDictionary dictionary = loaded.get();
        if (dictionary == null) {
            dictionary = new MemoryDictionary();
            Set<IRadiusDictionaryProvider> providers = session
                    .getAllProviders(IRadiusDictionaryProvider.class);
            for (IRadiusDictionaryProvider provider : providers) {
                LOGGER.info("parse Dictionary " + provider);
                provider.parseDictionary(dictionary);
            }
            for (IRadiusDictionaryProvider provider : providers) {
                LOGGER.info("parse post Dictionary " + provider);
                provider.parsePostDictionary(dictionary);
            }
            if (!loaded.compareAndSet(null, dictionary)) {
                // another thread finished first: all use the same one
                dictionary = loaded.get();
            }
        }
        return dictionary;
    }

    // use for testing only
    public void setWritableDictionary(WritableDictionary writableDictionary) {
        loaded.set(writableDictionary);
    }
}
