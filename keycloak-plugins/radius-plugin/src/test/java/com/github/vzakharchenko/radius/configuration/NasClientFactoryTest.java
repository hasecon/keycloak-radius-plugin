package com.github.vzakharchenko.radius.configuration;

import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.models.file.RadiusClientModel;
import com.github.vzakharchenko.radius.models.file.RadiusConfigModel;
import com.github.vzakharchenko.radius.radius.handlers.protocols.ProtocolType;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.net.InetAddress;
import java.util.List;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.expectThrows;

public class NasClientFactoryTest {

    private static final String GOOD_SECRET = "Xk2-vLq9_Tz7.Rm4wB8n";

    private RadiusConfigModel config;
    private RadiusClientModel client;

    @BeforeMethod
    public void beforeMethod() {
        client = new RadiusClientModel();
        client.setName("switch-1");
        client.setAddresses(List.of("10.0.0.0/24"));
        client.setSharedSecret(GOOD_SECRET);
        config = new RadiusConfigModel();
        config.setClients(List.of(client));
    }

    private NasClient single() {
        List<NasClient> clients = NasClientFactory.create(config);
        assertEquals(clients.size(), 1);
        return clients.getFirst();
    }

    @Test
    public void defaultsAreTheSafeOnes() {
        NasClient nasClient = single();
        assertEquals(nasClient.getName(), "switch-1");
        assertTrue(nasClient.isRequireMessageAuthenticator());
        assertTrue(nasClient.allowsProtocol(ProtocolType.PAP));
        assertFalse(nasClient.allowsProtocol(ProtocolType.CHAP));
        assertFalse(nasClient.allowsProtocol(ProtocolType.MSCHAPV2));
        assertTrue(nasClient.allowsRealm("any-realm"));
        assertNull(nasClient.defaultRealm());
        assertNull(nasClient.getCoaAddress());
        assertFalse(nasClient.toString().contains(GOOD_SECRET));
    }

    @Test
    public void realmsAndProtocolsRestrict() {
        client.setRealms(List.of("Office"));
        client.setProtocols(List.of("pap", " MSCHAPv2 "));
        client.setCoaAddress("10.0.0.5");
        NasClient nasClient = single();
        assertTrue(nasClient.allowsRealm("Office"));
        // as in Keycloak: "office" may be another realm
        assertFalse(nasClient.allowsRealm("office"));
        assertFalse(nasClient.allowsRealm("master"));
        assertFalse(nasClient.allowsRealm(null));
        assertEquals(nasClient.defaultRealm(), "Office");
        assertTrue(nasClient.allowsProtocol(ProtocolType.MSCHAPV2));
        assertFalse(nasClient.allowsProtocol(ProtocolType.CHAP));
        assertEquals(nasClient.getCoaAddress(), "10.0.0.5");
    }

    @Test
    public void longestPrefixDecides() throws Exception {
        RadiusClientModel specific = new RadiusClientModel();
        specific.setName("core-router");
        specific.setAddresses(List.of("10.0.0.7"));
        specific.setSharedSecret(GOOD_SECRET + "-other");
        config.setClients(List.of(client, specific));
        List<NasClient> clients = NasClientFactory.create(config);
        InetAddress router = InetAddress.getByName("10.0.0.7");
        assertEquals(clients.get(0).match(router), 24);
        assertEquals(clients.get(1).match(router), 32);
        assertEquals(clients.get(1).match(InetAddress.getByName("10.0.0.8")), -1);
    }

    @DataProvider
    public Object[][] weakSecrets() {
        return new Object[][]{
                {null, "is missing"}, {"   ", "is missing"},
                {"secret", "well-known default"}, {"RADSEC", "well-known default"},
                {"testing123", "well-known default"},
                {"0123456789abcdef", "well-known default"},
                {"Short1!Secret", "shorter than 16"},
                {"REPLACE-WITH-A-RANDOM-SECRET", "placeholder from an example"},
                {"please-Change-Me-0123456789", "placeholder from an example"},
                {"aaaaaaaaaaaaaaaaaaaa", "repeats the same few characters"}};
    }

    /** H14: weak secrets stop the server, and the message never repeats the secret. */
    @Test(dataProvider = "weakSecrets")
    public void weakSecretsAreRefused(String secret, String expected) {
        client.setSharedSecret(secret);
        IllegalStateException e = expectThrows(IllegalStateException.class,
                () -> NasClientFactory.create(config));
        assertTrue(e.getMessage().contains(expected), e.getMessage());
        assertTrue(e.getMessage().contains("switch-1"), e.getMessage());
        if (secret != null && secret.length() > 6 && !secret.isBlank()) {
            assertFalse(e.getMessage().contains(secret), e.getMessage());
        }
    }

    @Test
    public void acceptableSecret() {
        assertNull(SecretPolicy.problem(GOOD_SECRET));
        assertNotNull(SecretPolicy.problem("x"));
    }

    @DataProvider
    public Object[][] brokenClients() {
        return new Object[][]{
                {"addresses", null, "has no \"addresses\""},
                {"addresses", List.of("nas.example.org"), "host names are not allowed"},
                {"protocols", List.of("EAP"), "unknown protocol"},
                {"coa", "10.0.0.0/24", "one literal IP address"},
                {"coa", "nas.example.org", "one literal IP address"}};
    }

    @Test(dataProvider = "brokenClients")
    @SuppressWarnings("unchecked")
    public void brokenClientsAreRefused(String field, Object value, String expected) {
        switch (field) {
            case "addresses" -> client.setAddresses((List<String>) value);
            case "protocols" -> client.setProtocols((List<String>) value);
            default -> client.setCoaAddress((String) value);
        }
        IllegalStateException e = expectThrows(IllegalStateException.class,
                () -> NasClientFactory.create(config));
        assertTrue(e.getMessage().contains(expected), e.getMessage());
    }

    @Test
    public void duplicateNamesAndAddressesAreRefused() {
        RadiusClientModel twin = new RadiusClientModel();
        twin.setName("SWITCH-1");
        twin.setAddresses(List.of("10.9.0.0/24"));
        twin.setSharedSecret(GOOD_SECRET);
        config.setClients(List.of(client, twin));
        assertTrue(expectThrows(IllegalStateException.class,
                () -> NasClientFactory.create(config)).getMessage().contains("are named"));
        twin.setName("switch-2");
        twin.setAddresses(List.of("10.0.0.99/24"));
        config.setClients(List.of(client, twin));
        assertTrue(expectThrows(IllegalStateException.class,
                () -> NasClientFactory.create(config)).getMessage()
                .contains("more than one client"));
    }

    @Test
    public void unnamedClientGetsANumber() {
        client.setName(" ");
        assertEquals(single().getName(), "client-1");
    }

    @Test
    public void allowAnyClientNeedsAGoodSecretToo() {
        config.setClients(null);
        config.setAllowAnyClient(true);
        config.setSharedSecret("secret");
        expectThrows(IllegalStateException.class, () -> NasClientFactory.create(config));
        config.setSharedSecret(GOOD_SECRET);
        assertEquals(single().getName(), NasClientFactory.ANY_CLIENT);
    }

    @Test
    public void globalSecretIsIgnoredNextToClients() {
        config.setSharedSecret("secret");
        assertEquals(single().getName(), "switch-1");
    }
}
