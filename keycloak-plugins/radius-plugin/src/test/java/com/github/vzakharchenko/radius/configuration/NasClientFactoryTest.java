package com.github.vzakharchenko.radius.configuration;

import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.models.file.RadiusAccessModel;
import com.github.vzakharchenko.radius.models.file.RadiusClientModel;
import com.github.vzakharchenko.radius.models.file.RadiusConfigModel;
import com.github.vzakharchenko.radius.radius.handlers.protocols.ProtocolType;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.net.InetAddress;
import java.util.Arrays;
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
        client.setRealms(List.of("Office"));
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
        assertTrue(nasClient.allowsRealm("Office"));
        assertFalse(nasClient.allowsRealm("any-realm"));
        assertFalse(nasClient.allowsAnyRealm());
        assertNull(nasClient.getCoaAddress());
        assertFalse(nasClient.toString().contains(GOOD_SECRET));
    }

    @Test
    public void realmsAndProtocolsRestrict() {
        client.setRealms(List.of(" Office ", "Branch"));
        client.setProtocols(List.of("pap", " MSCHAPv2 "));
        client.setCoaAddress("10.0.0.5");
        NasClient nasClient = single();
        assertTrue(nasClient.allowsRealm("Office"));
        // as in Keycloak: "office" may be another realm
        assertFalse(nasClient.allowsRealm("office"));
        assertFalse(nasClient.allowsRealm("master"));
        assertFalse(nasClient.allowsRealm(null));
        assertTrue(nasClient.allowsRealm("Branch"));
        assertEquals(nasClient.defaultRealm(), "Office");
        assertTrue(nasClient.allowsProtocol(ProtocolType.MSCHAPV2));
        assertFalse(nasClient.allowsProtocol(ProtocolType.CHAP));
        assertEquals(nasClient.getCoaAddress(), "10.0.0.5");
    }

    @DataProvider
    public Object[][] missingRealms() {
        return new Object[][]{
                {null, "has no \"realms\""}, {List.of(), "has no \"realms\""},
                {List.of("Office", " "), "an empty realm name"},
                {Arrays.asList("Office", null), "an empty realm name"}};
    }

    /**
     * A client without realms used to reach every realm, also the master realm and realms
     * that were added later. That has to be asked for now.
     */
    @Test(dataProvider = "missingRealms")
    public void clientWithoutRealmsIsRefused(List<String> realms, String expected) {
        client.setRealms(realms);
        IllegalStateException e = expectThrows(IllegalStateException.class,
                () -> NasClientFactory.create(config));
        assertTrue(e.getMessage().contains(expected), e.getMessage());
        assertTrue(e.getMessage().contains("switch-1"), e.getMessage());
    }

    @Test
    public void everyRealmIsAnExplicitChoice() {
        client.setRealms(List.of("*"));
        NasClient nasClient = single();
        assertTrue(nasClient.allowsAnyRealm());
        assertTrue(nasClient.allowsRealm("any-realm"));
        assertTrue(nasClient.allowsRealm("master"));
        assertFalse(nasClient.allowsRealm(null));
        assertNull(nasClient.defaultRealm(), "the request or Keycloak decides");

        client.setRealms(List.of("*", "Office"));
        nasClient = single();
        assertTrue(nasClient.allowsRealm("master"));
        assertEquals(nasClient.defaultRealm(), "Office");
    }

    /** A client that is built without realms may use none: nothing is open by omission. */
    @Test
    public void clientBuiltWithoutRealmsMayUseNone() {
        NasClient bare = NasClient.builder("bare").secret(GOOD_SECRET).build();
        assertFalse(bare.allowsRealm("Office"));
        assertFalse(bare.allowsRealm("master"));
        assertFalse(bare.allowsAnyRealm());
        assertNull(bare.defaultRealm());
    }

    /** The two ways of 1.x to admit devices know no realms; they keep reaching every realm. */
    @Test
    public void legacyEntriesAreNotBoundToRealms() {
        RadiusAccessModel access = new RadiusAccessModel();
        access.setIp("192.0.2.77");
        access.setSharedSecret(GOOD_SECRET + "-legacy");
        config.setRadiusIpAccess(List.of(access));
        config.setAllowAnyClient(true);
        config.setSharedSecret(GOOD_SECRET + "-global");
        List<NasClient> clients = NasClientFactory.create(config);
        assertEquals(clients.size(), 3);
        assertFalse(clients.get(0).allowsAnyRealm());
        assertTrue(clients.get(1).allowsAnyRealm());
        assertTrue(clients.get(2).allowsAnyRealm());
    }

    @Test
    public void longestPrefixDecides() throws Exception {
        RadiusClientModel specific = new RadiusClientModel();
        specific.setRealms(List.of("Office"));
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
        twin.setRealms(List.of("Office"));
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
