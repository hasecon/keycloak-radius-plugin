package com.github.vzakharchenko.radius.it;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.vzakharchenko.radius.it.support.KeycloakAdmin;
import com.github.vzakharchenko.radius.it.support.RadiusIntegrationEnvironment;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.Reply;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;

import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.ACCOUNTING_RESPONSE;
import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.CALLED_STATION_ID;
import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.FRAMED_IP_ADDRESS;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertTrue;

/**
 * K6 and K7: the session REST API of the disconnect plugin on a real Keycloak. It is reachable
 * only with a client role of the RADIUS client, never returns the shared secret, and ends a
 * session only through POST. The sessions it shows come from the plugin's own database table.
 */
public class SessionApiIT extends AbstractRadiusIT {

    private static final String REALM = RadiusIntegrationEnvironment.REALM;
    private static final String RADIUS_CLIENT = "radius-nas";
    private static final String API = "/realms/" + REALM + "/radius/v1/radius";
    private static final String VIEW = "view-radius-sessions";
    private static final String MANAGE = "manage-radius-sessions";
    private static final int START = 1;

    private String viewer;
    private String manager;
    private String outsider;

    @BeforeClass
    public void grantRoles() {
        KeycloakAdmin admin = env().admin();
        admin.grantClientRole(REALM, "session-api-viewer", RADIUS_CLIENT, VIEW);
        admin.grantClientRole(REALM, "session-api-manager", RADIUS_CLIENT, MANAGE);
        viewer = token("session-api-viewer");
        manager = token("session-api-manager");
        outsider = token("session-api-none");
    }

    private String token(String clientId) {
        return env().admin().serviceAccountToken(REALM, clientId,
                clientId + "-secret-0123456789");
    }

    private HttpResponse<String> call(String method, String path, String token) {
        return env().admin().call(method, API + path, token);
    }

    /** Sends an Accounting Start for alice and returns {framedIp, calledStationId}. */
    private String[] startSession() {
        String station = "it-" + UUID.randomUUID().toString().substring(0, 8);
        String framedIp = "10.9." + (int) (Math.random() * 250) + "."
                + (1 + (int) (Math.random() * 250));
        String[] octets = framedIp.split("\\.");
        byte[] ip = new byte[4];
        for (int i = 0; i < 4; i++) {
            ip[i] = (byte) Integer.parseInt(octets[i]);
        }
        Reply reply = env().accountingClient().sendAccountingRequest(
                accountingRecord(ALICE, START, UUID.randomUUID().toString(),
                        classOfALogin(ALICE, ALICE_PASSWORD))
                        .add(FRAMED_IP_ADDRESS, ip).add(CALLED_STATION_ID, station));
        assertNotNull(reply, "no Accounting-Response");
        assertEquals(reply.code(), ACCOUNTING_RESPONSE);
        return new String[]{framedIp, station};
    }

    @Test
    public void importedRadiusClientHasTheApiRoles() {
        List<String> roles = env().admin().clientRoleNames(REALM, RADIUS_CLIENT);
        assertTrue(roles.contains(VIEW) && roles.contains(MANAGE), "roles: " + roles);
    }

    @Test
    public void newRadiusClientGetsTheApiRoles() {
        KeycloakAdmin admin = env().admin();
        // sorts after radius-nas, so the server keeps using radius-nas while this one exists
        String clientId = "zz-second-nas";
        ObjectNode client = new ObjectMapper().createObjectNode()
                .put("clientId", clientId).put("protocol", "radius-protocol");
        admin.post("/realms/" + REALM + "/clients", client, 201);
        try {
            List<String> roles = admin.clientRoleNames(REALM, clientId);
            assertTrue(roles.contains(VIEW) && roles.contains(MANAGE), "roles: " + roles);
        } finally {
            admin.delete("/realms/" + REALM + "/clients/" + admin.clientUuid(REALM, clientId));
        }
    }

    @Test
    public void withoutATokenTheApiAnswers401() {
        assertEquals(call("GET", "/info?calledStationId=x", null).statusCode(), 401);
        assertEquals(call("GET", "/users?ip=10.0.0.1&calledStationId=x", null).statusCode(), 401);
        assertEquals(call("POST", "/logout?ip=10.0.0.1&calledStationId=x", null).statusCode(),
                401);
    }

    @Test
    public void aTokenWithoutTheClientRoleIsForbidden() {
        assertEquals(call("GET", "/info?calledStationId=x", outsider).statusCode(), 403);
        assertEquals(call("GET", "/users?ip=10.0.0.1&calledStationId=x", outsider).statusCode(),
                403);
        assertEquals(call("POST", "/logout?ip=10.0.0.1&calledStationId=x", outsider)
                .statusCode(), 403);
    }

    @Test
    public void infoNeverContainsTheSharedSecret() {
        String[] session = startSession();
        HttpResponse<String> response = call("GET", "/info?calledStationId=" + session[1],
                viewer);
        assertEquals(response.statusCode(), 200, response.body());
        assertFalse(response.body().contains(RadiusIntegrationEnvironment.SHARED_SECRET),
                "the shared secret is in the answer");
        JsonNode info = KeycloakAdmin.json(response.body());
        assertFalse(info.has("secret"), response.body());
        assertTrue(info.get("udpRadius").asBoolean());
        assertEquals(info.get("activeSessions").size(), 1, response.body());
        assertEquals(info.get("activeSessions").get(0).get("userName").asText(), ALICE);
    }

    @Test
    public void infoIsPaged() {
        String[] session = startSession();
        String query = "/info?calledStationId=" + session[1];
        assertEquals(KeycloakAdmin.json(call("GET", query + "&first=0&max=1", viewer).body())
                .get("activeSessions").size(), 1);
        assertEquals(KeycloakAdmin.json(call("GET", query + "&first=1&max=1", viewer).body())
                .get("activeSessions").size(), 0);
    }

    @Test
    public void viewerSeesTheUserOfASession() {
        String[] session = startSession();
        HttpResponse<String> response = call("GET", "/users?ip=" + session[0]
                + "&calledStationId=" + session[1], viewer);
        assertEquals(response.statusCode(), 200, response.body());
        JsonNode user = KeycloakAdmin.json(response.body());
        assertEquals(user.get("userName").asText(), ALICE);
        assertEquals(user.get("framedIp").asText(), session[0]);
        assertTrue(user.get("groups").toString().contains("staff"), response.body());
    }

    @Test
    public void logoutIsNotReachableWithGet() {
        String[] session = startSession();
        int before = env().admin().sessionCount(REALM, ALICE);
        int status = call("GET", "/logout?ip=" + session[0] + "&calledStationId=" + session[1],
                manager).statusCode();
        assertTrue(status == 405 || status == 404, "a GET must not reach logout: " + status);
        assertEquals(env().admin().sessionCount(REALM, ALICE), before);
    }

    @Test
    public void viewerMayNotEndASessionButAManagerMay() {
        String[] session = startSession();
        String logout = "/logout?ip=" + session[0] + "&calledStationId=" + session[1];
        int before = env().admin().sessionCount(REALM, ALICE);

        assertEquals(call("POST", logout, viewer).statusCode(), 403);
        assertEquals(env().admin().sessionCount(REALM, ALICE), before);

        HttpResponse<String> response = call("POST", logout, manager);
        assertEquals(response.statusCode(), 200, response.body());
        assertEquals(env().admin().sessionCount(REALM, ALICE), before - 1,
                "the Keycloak session of the RADIUS session should be gone");
    }

    /**
     * A realm exported from this version lists the two API roles of its RADIUS client. Such a
     * file must import again, with each role once: a backup that cannot be restored is no
     * backup.
     */
    @Test
    public void realmWithTheApiRolesInItsFileCanBeImported() {
        KeycloakAdmin admin = env().admin();
        String realm = "imported-" + System.nanoTime();
        ObjectMapper json = new ObjectMapper();
        // disabled: the other tests must not see a third realm with a RADIUS client
        ObjectNode representation = json.createObjectNode().put("realm", realm)
                .put("enabled", false);
        representation.putArray("clients").addObject()
                .put("clientId", RADIUS_CLIENT).put("protocol", "radius-protocol");
        ArrayNode roles = representation.putObject("roles").putObject("client")
                .putArray(RADIUS_CLIENT);
        // with ids, as an export writes them
        roles.addObject().put("id", UUID.randomUUID().toString()).put("name", VIEW)
                .put("description", "from the file");
        roles.addObject().put("id", UUID.randomUUID().toString()).put("name", MANAGE)
                .put("description", "from the file");
        roles.addObject().put("id", UUID.randomUUID().toString())
                .put("name", "a-role-of-the-operator");
        admin.post("/realms", representation, 201);
        try {
            List<String> imported = admin.clientRoleNames(realm, RADIUS_CLIENT);
            assertEquals(imported.stream().filter(VIEW::equals).count(), 1, "roles: " + imported);
            assertEquals(imported.stream().filter(MANAGE::equals).count(), 1,
                    "roles: " + imported);
            assertTrue(imported.contains("a-role-of-the-operator"), "roles: " + imported);
        } finally {
            admin.delete("/realms/" + realm);
        }
    }

    /** A file without the roles, as exported from version 1.x, gets them on import. */
    @Test
    public void realmWithoutTheApiRolesInItsFileGetsThem() {
        KeycloakAdmin admin = env().admin();
        String realm = "imported-" + System.nanoTime();
        ObjectNode representation = new ObjectMapper().createObjectNode().put("realm", realm)
                .put("enabled", false);
        representation.putArray("clients").addObject()
                .put("clientId", RADIUS_CLIENT).put("protocol", "radius-protocol");
        admin.post("/realms", representation, 201);
        try {
            List<String> roles = admin.clientRoleNames(realm, RADIUS_CLIENT);
            assertTrue(roles.contains(VIEW) && roles.contains(MANAGE), "roles: " + roles);
        } finally {
            admin.delete("/realms/" + realm);
        }
    }
}
