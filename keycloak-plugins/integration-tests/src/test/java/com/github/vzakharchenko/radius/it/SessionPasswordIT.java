package com.github.vzakharchenko.radius.it;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.vzakharchenko.radius.it.support.RadiusIntegrationEnvironment;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.MessageAuth;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.Reply;
import org.testng.annotations.Test;

import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.ACCESS_ACCEPT;
import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.ACCESS_REJECT;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertTrue;

/**
 * The "Radius Session Password Mapper" (H9): a web application receives a one-time RADIUS
 * password for the logged-in user. It belongs in the ID token, which is meant for that
 * application, and never in the access token, which is sent on to other services.
 */
public class SessionPasswordIT extends AbstractRadiusIT {

    private static final String REALM = RadiusIntegrationEnvironment.REALM_2;
    private static final String QUINN = "quinn";
    private static final ObjectMapper JSON = new ObjectMapper();

    private static JsonNode claims(String jwt) throws Exception {
        String payload = jwt.split("\\.")[1];
        return JSON.readTree(new String(Base64.getUrlDecoder().decode(payload),
                StandardCharsets.UTF_8));
    }

    private JsonNode tokens() throws Exception {
        HttpResponse<String> response = env().admin()
                .passwordGrant(REALM, "it-portal", QUINN, "quinn-Password-1");
        assertEquals(response.statusCode(), 200, response.body());
        return JSON.readTree(response.body());
    }

    private Reply radiusLogin(String password) {
        RadiusTestClient client = env().authClient();
        return client.sendAccessRequest(client.papRequest(QUINN + "@" + REALM, password),
                MessageAuth.VALID);
    }

    @Test
    public void sessionPasswordIsInTheIdTokenAndNotInTheAccessToken() throws Exception {
        JsonNode tokens = tokens();
        JsonNode idToken = claims(tokens.get("id_token").asText());
        JsonNode accessToken = claims(tokens.get("access_token").asText());
        assertTrue(idToken.hasNonNull("s"), "the ID token carries no session password: "
                + idToken);
        assertFalse(accessToken.has("s"), "the access token carries the RADIUS session "
                + "password");
    }

    @Test
    public void sessionPasswordWorksOnceForRadius() throws Exception {
        String password = claims(tokens().get("id_token").asText()).get("s").asText();
        assertTrue(password.length() >= 16, "session password is too short to be a secret");

        Reply first = radiusLogin(password);
        assertNotNull(first, "no answer");
        assertEquals(first.code(), ACCESS_ACCEPT);

        Reply second = radiusLogin(password);
        assertNotNull(second, "no answer");
        assertEquals(second.code(), ACCESS_REJECT, "a one-time password was accepted twice");
    }
}
