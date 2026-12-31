package com.github.vzakharchenko.radius.configuration;

import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.models.RadSecClient;
import com.github.vzakharchenko.radius.models.RadSecSettings;
import com.github.vzakharchenko.radius.models.file.RadSecClientModel;
import com.github.vzakharchenko.radius.models.file.RadSecSettingsModel;
import com.github.vzakharchenko.radius.radius.handlers.protocols.ProtocolType;
import com.github.vzakharchenko.radius.test.ModelBuilder;
import org.testng.annotations.Test;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

public class RadSecFactoryTest {

    private static final String PRINT =
            "CF:DA:DA:A8:80:12:8B:34:2C:78:76:B7:F9:AC:99:9B:F2:86:2E:42:9F:FB:0F:48:74:8C:26:06:83:BC:4C:2B";

    private static RadSecClientModel client(String name, String subject) {
        RadSecClientModel client = new RadSecClientModel();
        client.setName(name);
        client.setSubjects(subject == null ? null : List.of(subject));
        client.setRealms(List.of("my-realm"));
        return client;
    }

    private static RadSecSettingsModel model(RadSecClientModel... clients) {
        RadSecSettingsModel model = new RadSecSettingsModel();
        model.setUseRadSec(true);
        model.setCertificate("server.pem");
        model.setPrivateKey("server.key");
        model.setTrustedCertificates("ca.pem");
        model.setClients(new ArrayList<>(List.of(clients)));
        return model;
    }

    private static RadSecSettings create(RadSecSettingsModel model) {
        return RadSecFactory.create(model, List.of(ModelBuilder.ipClient()));
    }

    private static void refused(RadSecSettingsModel model, String because) {
        try {
            create(model);
        } catch (IllegalStateException e) {
            assertTrue(e.getMessage().contains(because), e.getMessage());
            return;
        }
        throw new AssertionError("accepted, expected a refusal because: " + because);
    }

    @Test
    public void withoutASectionRadSecIsOff() {
        assertFalse(create(null).isUseRadSec());
        assertFalse(create(new RadSecSettingsModel()).isUseRadSec());
    }

    @Test
    public void defaults() {
        RadSecSettings settings = create(model(client("wlc", "wlc.example.org")));
        assertTrue(settings.isUseRadSec());
        assertEquals(settings.getPort(), 2083);
        assertEquals(settings.getIdleTimeoutSeconds(), 120);
        assertEquals(settings.getMaxConnections(), 256);
        assertEquals(settings.getTrustedCertificates(), "ca.pem");
        NasClient client = settings.getClients().get(0).getNasClient();
        assertEquals(client.getName(), "wlc");
        assertEquals(client.getSecret(), RadSecSettings.FIXED_SECRET);
        assertTrue(client.isAccounting());
        assertFalse(client.isRequireMessageAuthenticator());
        assertTrue(client.allowsProtocol(ProtocolType.PAP));
        assertFalse(client.allowsProtocol(ProtocolType.MSCHAPV2));
    }

    /** The fixed, public secret of RFC 6614 never opens the UDP listener. */
    @Test
    public void radSecClientMatchesNoAddress() throws UnknownHostException {
        NasClient client = create(model(client("wlc", "wlc.example.org"))).getClients().get(0)
                .getNasClient();
        assertTrue(client.getAddresses().isEmpty());
        assertTrue(client.match(InetAddress.getByName("192.0.2.1")) < 0);
    }

    @Test
    public void clientIsFoundByNameOrFingerprint() {
        RadSecClientModel byPrint = client("ap", null);
        byPrint.setFingerprints(List.of(PRINT));
        RadSecSettings settings = create(model(client("wlc", "WLC.example.org"), byPrint));
        RadSecClient wlc = settings.findClient(List.of("other", "wlc.EXAMPLE.org"), "00");
        assertNotNull(wlc);
        assertEquals(wlc.getNasClient().getName(), "wlc");
        RadSecClient ap = settings.findClient(List.of("unlisted"),
                PRINT.replace(":", "").toLowerCase());
        assertNotNull(ap);
        assertEquals(ap.getNasClient().getName(), "ap");
        assertNull(settings.findClient(List.of("unlisted"), "00"));
    }

    @Test
    public void realmsAndProtocolsOfAClient() {
        RadSecClientModel wlc = client("wlc", "wlc.example.org");
        wlc.setRealms(List.of("campus"));
        wlc.setProtocols(List.of("pap", "MSCHAPV2"));
        wlc.setRequireMessageAuthenticator(true);
        wlc.setAccounting(false);
        NasClient client = create(model(wlc)).getClients().get(0).getNasClient();
        assertTrue(client.allowsRealm("campus"));
        assertFalse(client.allowsRealm("other"));
        assertTrue(client.allowsProtocol(ProtocolType.MSCHAPV2));
        assertTrue(client.isRequireMessageAuthenticator());
        assertFalse(client.isAccounting());
    }

    /** K5: with RadSec on, a CA and a list of devices are not optional. */
    @Test
    public void caFileIsRequired() {
        RadSecSettingsModel model = model(client("wlc", "wlc.example.org"));
        model.setTrustedCertificates(" ");
        refused(model, "\"trustedCertificates\" is required");
    }

    @Test
    public void atLeastOneClientIsRequired() {
        refused(model(), "no devices are listed");
    }

    @Test
    public void clientNeedsAnIdentity() {
        refused(model(client("wlc", null)), "neither \"subjects\" nor \"fingerprints\"");
    }

    @Test
    public void wildcardSubjectIsRefused() {
        refused(model(client("wlc", "*.example.org")), "without wildcards");
    }

    @Test
    public void malformedFingerprintIsRefused() {
        RadSecClientModel client = client("wlc", null);
        client.setFingerprints(List.of("AB:CD"));
        refused(model(client), "not a SHA-256 fingerprint");
    }

    @Test
    public void identityCannotBelongToTwoClients() {
        refused(model(client("a", "wlc.example.org"), client("b", "WLC.example.org")),
                "listed for more than one client");
    }

    @Test
    public void namesAreUniqueAcrossUdpAndRadSec() {
        refused(model(client("a", "a.example.org"), client("A", "b.example.org")),
                "two clients are named");
        refused(model(client("ip-client", "a.example.org")), "two clients are named");
    }

    @Test
    public void certificateAndKeyAreRequired() {
        RadSecSettingsModel model = model(client("wlc", "wlc.example.org"));
        model.setPrivateKey("");
        refused(model, "\"certificate\" and \"privateKey\" are required");
    }

    @Test
    public void limitsMustMakeSense() {
        RadSecSettingsModel model = model(client("wlc", "wlc.example.org"));
        model.setPort(70_000);
        refused(model, "\"port\"");
        model.setPort(2083);
        model.setIdleTimeoutSeconds(0);
        refused(model, "\"idleTimeoutSeconds\"");
        model.setIdleTimeoutSeconds(60);
        model.setMaxConnections(0);
        refused(model, "\"maxConnections\"");
    }

    /** As for a UDP client: no realms is no longer every realm. */
    @Test
    public void clientWithoutRealmsIsRefused() {
        RadSecClientModel wlc = client("wlc", "wlc.example.org");
        wlc.setRealms(null);
        refused(model(wlc), "has no \"realms\"");
        wlc.setRealms(List.of("*"));
        assertTrue(create(model(wlc)).getClients().get(0).getNasClient().allowsAnyRealm());
    }

    @Test
    public void unnamedClientGetsAName() {
        assertEquals(create(model(client(null, "wlc.example.org"))).getClients().get(0)
                .getNasClient().getName(), "radsec-client-1");
    }

    @Test
    public void unknownProtocolIsRefused() {
        RadSecClientModel wlc = client("wlc", "wlc.example.org");
        wlc.setProtocols(List.of("EAP"));
        refused(model(wlc), "unknown protocol");
    }

    /**
     * Java spells the address in a certificate out in full ("2001:db8:0:0:0:0:0:1"); an
     * operator writes "2001:db8::1". Both are the same device.
     */
    @Test
    public void ipAddressOfACertificateMatchesInAnySpelling() {
        RadSecSettings settings = create(model(client("v6", "2001:DB8::1"),
                client("v4", "192.0.2.7")));
        RadSecClient v6 = settings.findClient(List.of("2001:db8:0:0:0:0:0:1"), "00");
        assertNotNull(v6);
        assertEquals(v6.getNasClient().getName(), "v6");
        assertNotNull(settings.findClient(List.of("2001:0db8:0000:0000:0000:0000:0000:0001"),
                "00"));
        assertEquals(settings.findClient(List.of("192.0.2.7"), "00").getNasClient().getName(),
                "v4");
        assertNull(settings.findClient(List.of("2001:db8:0:0:0:0:0:2"), "00"));
    }
}
