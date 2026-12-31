package com.github.vzakharchenko.radius.it.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** The few admin REST calls the tests need, without pulling in the Keycloak admin client. */
public final class KeycloakAdmin {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final long TOKEN_MARGIN_SECONDS = 20;

    private final HttpClient http = HttpClient.newHttpClient();
    private final String baseUrl;
    private final String user;
    private final String password;
    private String token;
    private long tokenExpiresAt;

    public KeycloakAdmin(String baseUrl, String user, String password) {
        this.baseUrl = baseUrl;
        this.user = user;
        this.password = LogSecrets.sent("password of the admin", password);
    }

    /** The admin token is reused until shortly before it expires. */
    private synchronized String token() {
        if (token == null || System.nanoTime() - tokenExpiresAt >= 0) {
            String form = "grant_type=password&client_id=admin-cli&username=" + encode(user)
                    + "&password=" + encode(password);
            HttpRequest request = HttpRequest.newBuilder(
                            URI.create(baseUrl + "/realms/master/protocol/openid-connect/token"))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form)).build();
            JsonNode grant = parse(send(request, 200));
            long seconds = Math.max(1, grant.path("expires_in").asLong(60) - TOKEN_MARGIN_SECONDS);
            tokenExpiresAt = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
            token = grant.get("access_token").asText();
        }
        return token;
    }

    public JsonNode get(String path) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/admin" + path))
                .header("Authorization", "Bearer " + token()).GET().build();
        return parse(send(request, 200));
    }

    public void put(String path, JsonNode body) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/admin" + path))
                .header("Authorization", "Bearer " + token())
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        send(request, 204);
    }

    public void post(String path, JsonNode body, int expectedStatus) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/admin" + path))
                .header("Authorization", "Bearer " + token())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        send(request, expectedStatus);
    }

    public void delete(String path) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/admin" + path))
                .header("Authorization", "Bearer " + token()).DELETE().build();
        send(request, 204);
    }

    /** The internal id of a client, or null if the realm has no such client. */
    public String clientUuid(String realm, String clientId) {
        JsonNode clients = get("/realms/" + realm + "/clients?clientId=" + encode(clientId));
        return clients.isEmpty() ? null : clients.get(0).get("id").asText();
    }

    public List<String> clientRoleNames(String realm, String clientId) {
        List<String> names = new ArrayList<>();
        get("/realms/" + realm + "/clients/" + clientUuid(realm, clientId) + "/roles")
                .forEach(role -> names.add(role.get("name").asText()));
        return names;
    }

    /** Gives the service account of one client a client role of another client. */
    public void grantClientRole(String realm, String serviceClientId, String roleClientId,
                                String role) {
        String roleClient = clientUuid(realm, roleClientId);
        JsonNode roleRep = get("/realms/" + realm + "/clients/" + roleClient + "/roles/"
                + encode(role));
        String account = get("/realms/" + realm + "/clients/"
                + clientUuid(realm, serviceClientId) + "/service-account-user").get("id").asText();
        post("/realms/" + realm + "/users/" + account + "/role-mappings/clients/" + roleClient,
                JSON.createArrayNode().add(roleRep), 204);
    }

    /** An access token for a confidential client (client credentials grant). */
    public String serviceAccountToken(String realm, String clientId, String clientSecret) {
        String form = "grant_type=client_credentials&client_id=" + encode(clientId)
                + "&client_secret=" + encode(LogSecrets.sent("secret of a client",
                clientSecret));
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/realms/" + realm
                        + "/protocol/openid-connect/token"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build();
        return parse(send(request, 200)).get("access_token").asText();
    }

    /** A direct access grant (a login with user name and password); the status is not checked. */
    public HttpResponse<String> passwordGrant(String realm, String clientId, String userName,
                                   String userPassword) {
        String form = "grant_type=password&scope=openid&client_id=" + encode(clientId)
                + "&username=" + encode(userName) + "&password="
                + encode(LogSecrets.sent("password sent to the token endpoint", userPassword));
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/realms/" + realm
                        + "/protocol/openid-connect/token"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build();
        try {
            return http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new IllegalStateException("password grant failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    /** A call to a realm resource outside the admin API; no status is expected or checked. */
    public HttpResponse<String> call(String method, String pathFromBase, String bearerToken) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(baseUrl + pathFromBase))
                .method(method, HttpRequest.BodyPublishers.noBody());
        if (bearerToken != null) {
            request.header("Authorization", "Bearer " + bearerToken);
        }
        try {
            return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new IllegalStateException(pathFromBase + " failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    public static JsonNode json(String body) {
        return parse(body);
    }

    public String userId(String realm, String username) {
        JsonNode users = get("/realms/" + realm + "/users?exact=true&username=" + encode(username));
        if (users.isEmpty()) {
            throw new IllegalStateException("no user " + username + " in realm " + realm);
        }
        return users.get(0).get("id").asText();
    }

    /** Enables or disables a realm; the admin API of the master realm keeps working. */
    public void setRealmEnabled(String realm, boolean enabled) {
        ObjectNode body = (ObjectNode) get("/realms/" + realm);
        body.put("enabled", enabled);
        put("/realms/" + realm, body);
    }

    /** Switches the brute force detection of a realm on or off. */
    public void setBruteForceProtected(String realm, boolean on) {
        ObjectNode body = (ObjectNode) get("/realms/" + realm);
        body.put("bruteForceProtected", on);
        put("/realms/" + realm, body);
    }

    public void setUserEnabled(String realm, String username, boolean enabled) {
        String path = "/realms/" + realm + "/users/" + userId(realm, username);
        ObjectNode body = (ObjectNode) get(path);
        body.put("enabled", enabled);
        put(path, body);
    }

    public void setClientEnabled(String realm, String clientId, boolean enabled) {
        JsonNode clients = get("/realms/" + realm + "/clients?clientId=" + encode(clientId));
        if (clients.isEmpty()) {
            throw new IllegalStateException("no client " + clientId + " in realm " + realm);
        }
        ObjectNode body = (ObjectNode) clients.get(0);
        body.put("enabled", enabled);
        put("/realms/" + realm + "/clients/" + body.get("id").asText(), body);
    }

    public void setClientAttribute(String realm, String clientId, String name, String value) {
        JsonNode clients = get("/realms/" + realm + "/clients?clientId=" + encode(clientId));
        if (clients.isEmpty()) {
            throw new IllegalStateException("no client " + clientId + " in realm " + realm);
        }
        ObjectNode body = (ObjectNode) clients.get(0);
        body.withObject("/attributes").put(name, value);
        put("/realms/" + realm + "/clients/" + body.get("id").asText(), body);
    }

    public int sessionCount(String realm, String username) {
        return get("/realms/" + realm + "/users/" + userId(realm, username) + "/sessions").size();
    }

    private String send(HttpRequest request, int expectedStatus) {
        try {
            HttpResponse<String> response = http.send(request,
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != expectedStatus) {
                throw new IllegalStateException(request.method() + " " + request.uri()
                        + " returned " + response.statusCode() + ": " + response.body());
            }
            return response.body();
        } catch (IOException e) {
            throw new IllegalStateException(request.uri() + " failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private static JsonNode parse(String body) {
        try {
            return JSON.readTree(body);
        } catch (IOException e) {
            throw new IllegalStateException("not JSON: " + body, e);
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
