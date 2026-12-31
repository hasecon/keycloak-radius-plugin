package com.github.vzakharchenko.radius.it.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Everything the test run knows that Keycloak must never write to its log: the secrets and
 * passwords of the test configuration, and every password a test sends. The test clients
 * report what they send; {@link ContainerLogCheck} looks for all of it after the run.
 */
public final class LogSecrets {

    private static final ObjectMapper JSON = new ObjectMapper();
    /** Fields that hold a secret wherever they occur in radius.config or a realm file. */
    private static final Set<String> SECRET_FIELDS = Set.of("sharedSecret",
            "credentialEncryptionKey", "secret");
    private static final String[] CONFIGURATION = {"radius.config", "realm-radius-it.json",
            "realm-radius-it-2.json"};
    private static final String[] PRIVATE_KEYS = {"radsec/server.key", "radsec/device.key",
            "radsec/unlisted.key", "radsec/untrusted.key"};
    /** Enough of a private key to recognise it, without searching for whole files. */
    private static final int KEY_SAMPLE = 48;

    /** The value, and what it is. */
    private static final Map<String, String> SENT = new ConcurrentHashMap<>();

    private LogSecrets() {
    }

    /**
     * Reports a value that a test sends to Keycloak and that Keycloak must not log.
     *
     * @param what what the value is, for the report: "password sent over RADIUS"
     * @return the value, so the call can wrap the place where it is used
     */
    public static String sent(String what, String value) {
        // the secret of RADIUS over TLS is the same everywhere (RFC 6614) and no secret
        if (value != null && !value.isEmpty() && !RadSecTestClient.SECRET.equals(value)) {
            SENT.putIfAbsent(value, what);
        }
        return value;
    }

    /**
     * @return every value that must not be in the log, with what it is
     */
    public static Map<String, String> all() {
        Map<String, String> all = new TreeMap<>(SENT);
        for (String resource : CONFIGURATION) {
            collect(read(resource), resource, all);
        }
        for (String resource : PRIVATE_KEYS) {
            String body = new String(bytes(resource), StandardCharsets.US_ASCII)
                    .replaceAll("-----[A-Z ]+-----", "").replaceAll("\\s", "");
            all.putIfAbsent(body.substring(0, Math.min(KEY_SAMPLE, body.length())),
                    "private key " + resource);
        }
        all.putIfAbsent(KeycloakRadiusContainer.ADMIN_PASSWORD, "password of the admin");
        return all;
    }

    private static void collect(JsonNode node, String where, Map<String, String> all) {
        if (node.isArray()) {
            node.forEach(child -> collect(child, where, all));
        } else if (node.isObject()) {
            String owner = node.path("username").asText(node.path("clientId")
                    .asText(node.path("name").asText("")));
            String here = owner.isEmpty() ? where : where + ", " + owner;
            node.fields().forEachRemaining(field -> {
                if (SECRET_FIELDS.contains(field.getKey()) && field.getValue().isTextual()) {
                    all.putIfAbsent(field.getValue().asText(),
                            field.getKey() + " (" + here + ")");
                } else if ("credentials".equals(field.getKey())) {
                    field.getValue().forEach(credential -> credential(credential, here, all));
                } else {
                    collect(field.getValue(), here, all);
                }
            });
        }
    }

    /** A credential of a user in a realm file: a password to import, or stored secret data. */
    private static void credential(JsonNode credential, String where, Map<String, String> all) {
        String type = credential.path("type").asText("credential");
        if (credential.path("value").isTextual()) {
            all.putIfAbsent(credential.path("value").asText(), type + " (" + where + ")");
        }
        if (credential.path("secretData").isTextual()) {
            JsonNode stored = parse(credential.path("secretData").asText());
            for (String field : new String[]{"value", "password"}) {
                if (stored.path(field).isTextual()) {
                    all.putIfAbsent(stored.path(field).asText(),
                            "stored " + type + " (" + where + ")");
                }
            }
        }
    }

    private static JsonNode read(String resource) {
        return parse(new String(bytes(resource), StandardCharsets.UTF_8));
    }

    private static JsonNode parse(String json) {
        try {
            return JSON.readTree(json);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static byte[] bytes(String resource) {
        try (InputStream in = LogSecrets.class.getResourceAsStream("/" + resource)) {
            if (in == null) {
                throw new IllegalStateException("test resource " + resource + " is missing");
            }
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
