package com.github.vzakharchenko.radius.configuration;

import com.github.vzakharchenko.radius.test.ModelBuilder;
import com.github.vzakharchenko.radius.models.file.RadiusClientModel;
import com.github.vzakharchenko.radius.models.RadiusServerSettings;
import com.github.vzakharchenko.radius.models.file.CoASettingsModel;
import com.github.vzakharchenko.radius.models.file.RadSecSettingsModel;
import com.github.vzakharchenko.radius.models.file.RadiusAccessModel;
import com.github.vzakharchenko.radius.models.file.RadiusConfigModel;
import com.github.vzakharchenko.radius.radius.handlers.protocols.ProtocolType;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import org.apache.commons.io.FileUtils;
import org.keycloak.util.JsonSerialization;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.charset.Charset;
import java.util.List;
import java.util.Set;

import static org.testng.Assert.assertNull;
import static org.testng.Assert.*;
import static uk.org.webcompere.systemstubs.SystemStubs.withEnvironmentVariable;

public class FileRadiusConfigurationTest extends AbstractRadiusTest {
    private final FileRadiusConfiguration radiusConfiguration = new FileRadiusConfiguration();
    private final File config = new File("config", "radius.config");

    private static final String GLOBAL_SECRET = "global-Shared-Secret-0123";
    private static final String IP_SECRET = "per-address-Secret-4567";

    private RadiusConfigModel radiusConfigModel;

    @BeforeMethod
    public void beforeMethod() throws IOException {
        radiusConfigModel = new RadiusConfigModel();
        radiusConfigModel.setAuthPort(1813);
        radiusConfigModel.setSharedSecret(GLOBAL_SECRET);
        radiusConfigModel.setAllowAnyClient(true);
        radiusConfigModel.setNumberThreads(19);
        radiusConfigModel.setUseUdpRadius(true);
        radiusConfigModel.setOtpWithoutPassword(Set.of("CHAP", "MSCHAPV2", "PAP"));
        RadiusAccessModel radiusAccessModel = new RadiusAccessModel();
        radiusAccessModel.setIp("192.0.2.7");
        radiusAccessModel.setSharedSecret(IP_SECRET);
        radiusConfigModel.setRadiusIpAccess(List.of(radiusAccessModel));
        CoASettingsModel coASettingsModel = new CoASettingsModel();
        coASettingsModel.setPort(1000);
        coASettingsModel.setUseCoA(true);
        radiusConfigModel.setCoa(coASettingsModel);
        writeModelAndRestSettings();
    }

    @AfterMethod
    public void afterMethods() {
        FileUtils.deleteQuietly(config);
    }



    private void writeModelAndRestSettings() throws IOException {
        FileUtils.write(config,
                JsonSerialization.writeValueAsPrettyString(radiusConfigModel),
                Charset.defaultCharset());
        radiusConfiguration.setRadiusSettings(null);
    }
    private RadiusServerSettings writeModelAndGetSettings() throws IOException {
        writeModelAndRestSettings();
        return radiusConfiguration.getRadiusSettings();
    }

    @Test
    public void testMethods() {
        RadiusServerSettings radiusSettings = radiusConfiguration.getRadiusSettings();
        assertNotNull(radiusSettings);
        assertEquals(radiusSettings.getAccountPort(), 1813);
    }

    @Test
    public void testMethodsEnvs() throws Exception {
        withEnvironmentVariable(FileRadiusConfiguration.FILE_VARIABLE, ".")
                .execute(() -> {
                    assertEquals(System.getenv(FileRadiusConfiguration.FILE_VARIABLE), ".");
                    RadiusServerSettings radiusSettings = radiusConfiguration.getRadiusSettings();
                    assertNotNull(radiusSettings);
                    assertEquals(radiusSettings.getAccountPort(), 1813);
                });

    }

    @Test
    public void testRadiusEnvs() throws Exception {
        withEnvironmentVariable(FileRadiusConfiguration.FILE_CONFIG_VARIABLE, "./config")
                .execute(() -> {
                    assertEquals(System.getenv(FileRadiusConfiguration.FILE_CONFIG_VARIABLE),
                            "./config");
                    RadiusServerSettings radiusSettings = radiusConfiguration.getRadiusSettings();
                    assertNotNull(radiusSettings);
                    assertEquals(radiusSettings.getAccountPort(), 1813);
                });

    }

    @Test
    public void testMethods2() {
        RadiusServerSettings radiusSettings = radiusConfiguration.getRadiusSettings();
        assertNotNull(radiusSettings);
        assertEquals(radiusSettings.getAccountPort(), 1813);
    }

    @Test
    public void testRadSecConfigurationDefaultFalse() throws IOException {
        radiusConfigModel.setRadsec(new RadSecSettingsModel());
        RadiusServerSettings radiusSettings = writeModelAndGetSettings();
        assertNotNull(radiusSettings);
        assertFalse(radiusSettings.getRadSecSettings().isUseRadSec());
    }

    @Test
    public void testRadSecConfigurationTrue() throws IOException {
        RadSecSettingsModel radsec = new RadSecSettingsModel();
        radsec.setUseRadSec(true);
        radsec.setCertificate("server.pem");
        radsec.setPrivateKey("server.key");
        radsec.setTrustedCertificates("ca.pem");
        com.github.vzakharchenko.radius.models.file.RadSecClientModel device =
                new com.github.vzakharchenko.radius.models.file.RadSecClientModel();
        device.setName("wlc");
        device.setSubjects(java.util.List.of("wlc.example.org"));
        device.setRealms(java.util.List.of("my-realm"));
        radsec.getClients().add(device);
        radiusConfigModel.setRadsec(radsec);
        RadiusServerSettings radiusSettings = writeModelAndGetSettings();
        assertNotNull(radiusSettings);
        assertTrue(radiusSettings.getRadSecSettings().isUseRadSec());
        assertEquals(radiusSettings.getRadSecSettings().getClients().size(), 1);
    }

    /** K5: RadSec without a CA and a list of devices is refused, not started open. */
    @Test(expectedExceptions = IllegalStateException.class)
    public void radSecWithoutClientsIsRefused() throws IOException {
        RadSecSettingsModel radsec = new RadSecSettingsModel();
        radsec.setUseRadSec(true);
        radiusConfigModel.setRadsec(radsec);
        writeModelAndGetSettings();
    }

    @Test
    public void testRadSecConfigurationNull() throws IOException {
        radiusConfigModel.setRadsec(null);
        RadiusServerSettings radiusSettings = writeModelAndGetSettings();
        assertNotNull(radiusSettings);
        assertFalse(radiusSettings.getRadSecSettings().isUseRadSec());
    }

    @Test
    public void testCoaConfigurationNull() throws IOException {
        radiusConfigModel.setCoa(null);
        RadiusServerSettings radiusSettings = writeModelAndGetSettings();
        assertNotNull(radiusSettings);
        assertFalse(radiusSettings.getCoASettings().isUseCoAPackage());
    }

    @Test(expectedExceptions = IllegalStateException.class)
    public void testMethodsDoesNotExists() {
        FileUtils.deleteQuietly(config);
        radiusConfiguration.getRadiusSettings();
    }

    @Test(expectedExceptions = IllegalStateException.class)
    public void testMethodsWrongStructure() throws IOException {
        FileUtils.deleteQuietly(config);
        FileUtils.write(config, "test", Charset.defaultCharset());
        radiusConfiguration.getRadiusSettings();
    }

    @Test
    public void testOtpWithoutPasswordOnAll() {
        RadiusServerSettings radiusSettings = radiusConfiguration.getRadiusSettings();
        assertNotNull(radiusSettings);
        assertTrue(radiusSettings.isOtpWithoutPassword(ProtocolType.CHAP));
        assertTrue(radiusSettings.isOtpWithoutPassword(ProtocolType.MSCHAPV2));
        assertTrue(radiusSettings.isOtpWithoutPassword(ProtocolType.PAP));
    }

    @Test
    public void testOtpWithoutPasswordOnChap() throws IOException {
        radiusConfigModel.setOtpWithoutPassword(Set.of("CHAP"));
        RadiusServerSettings radiusSettings = writeModelAndGetSettings();
        assertNotNull(radiusSettings);
        assertTrue(radiusSettings.isOtpWithoutPassword(ProtocolType.CHAP));
        assertFalse(radiusSettings.isOtpWithoutPassword(ProtocolType.MSCHAPV2));
        assertFalse(radiusSettings.isOtpWithoutPassword(ProtocolType.PAP));
    }

    @Test
    public void testOtpWithoutPasswordOnMsChapV2() throws IOException {
        radiusConfigModel.setOtpWithoutPassword(Set.of("MSCHAPV2"));
        RadiusServerSettings radiusSettings = writeModelAndGetSettings();
        assertNotNull(radiusSettings);
        assertFalse(radiusSettings.isOtpWithoutPassword(ProtocolType.CHAP));
        assertTrue(radiusSettings.isOtpWithoutPassword(ProtocolType.MSCHAPV2));
        assertFalse(radiusSettings.isOtpWithoutPassword(ProtocolType.PAP));
    }

    @Test
    public void testOtpWithoutPasswordOnPAP() throws IOException {
        radiusConfigModel.setOtpWithoutPassword(Set.of("PAP"));
        RadiusServerSettings radiusSettings = writeModelAndGetSettings();
        assertNotNull(radiusSettings);
        assertFalse(radiusSettings.isOtpWithoutPassword(ProtocolType.CHAP));
        assertFalse(radiusSettings.isOtpWithoutPassword(ProtocolType.MSCHAPV2));
        assertTrue(radiusSettings.isOtpWithoutPassword(ProtocolType.PAP));
    }

    @Test
    public void testOtpWithoutPasswordOnChapMsChapV2MixedCase() throws IOException {
        radiusConfigModel.setOtpWithoutPassword(Set.of("chap", "MSChapV2"));
        RadiusServerSettings radiusSettings = writeModelAndGetSettings();
        assertNotNull(radiusSettings);
        assertTrue(radiusSettings.isOtpWithoutPassword(ProtocolType.CHAP));
        assertTrue(radiusSettings.isOtpWithoutPassword(ProtocolType.MSCHAPV2));
        assertFalse(radiusSettings.isOtpWithoutPassword(ProtocolType.PAP));
    }

    @Test
    public void testOtpWithoutPasswordOWrongProtocol() throws IOException {
        // this test logs an ERROR about an invalid protocol setting
        radiusConfigModel.setOtpWithoutPassword(Set.of("chap", "foo"));
        RadiusServerSettings radiusSettings = writeModelAndGetSettings();
        assertNotNull(radiusSettings);
        assertTrue(radiusSettings.isOtpWithoutPassword(ProtocolType.CHAP));
        assertFalse(radiusSettings.isOtpWithoutPassword(ProtocolType.MSCHAPV2));
        assertFalse(radiusSettings.isOtpWithoutPassword(ProtocolType.PAP));
    }

    @Test
    public void testOtpWithoutPasswordLegacyOff() throws IOException {
        radiusConfigModel.setOtpWithoutPassword(null);
        RadiusServerSettings radiusSettings = writeModelAndGetSettings();
        assertNotNull(radiusSettings);
        assertFalse(radiusSettings.isOtpWithoutPassword(ProtocolType.CHAP));
        assertFalse(radiusSettings.isOtpWithoutPassword(ProtocolType.MSCHAPV2));
        assertFalse(radiusSettings.isOtpWithoutPassword(ProtocolType.PAP));
    }

    @Test
    public void testOtpWithoutPasswordOff() throws IOException {
        radiusConfigModel.setOtpWithoutPassword(null);
        RadiusServerSettings radiusSettings = writeModelAndGetSettings();
        assertNotNull(radiusSettings);
        assertFalse(radiusSettings.isOtpWithoutPassword(ProtocolType.CHAP));
        assertFalse(radiusSettings.isOtpWithoutPassword(ProtocolType.MSCHAPV2));
        assertFalse(radiusSettings.isOtpWithoutPassword(ProtocolType.PAP));
    }

    @Test
    @SuppressWarnings("deprecation")
    public void testOtpWithoutPasswordLegacyOn() throws IOException {
        // this test logs a WARNing about legacy otp setting
        radiusConfigModel.setOtpWithoutPassword(null);
        radiusConfigModel.setOtp(true);
        RadiusServerSettings radiusSettings = writeModelAndGetSettings();
        assertNotNull(radiusSettings);
        assertTrue(radiusSettings.isOtpWithoutPassword(ProtocolType.CHAP));
        assertTrue(radiusSettings.isOtpWithoutPassword(ProtocolType.MSCHAPV2));
        assertFalse(radiusSettings.isOtpWithoutPassword(ProtocolType.PAP));
    }

    @Test
    public void legacySettingsBecomeClients() throws Exception {
        RadiusServerSettings settings = radiusConfiguration.getRadiusSettings();
        assertEquals(settings.findNasClient(InetAddress.getByName("192.0.2.7")).getSecret(),
                IP_SECRET);
        assertEquals(settings.findNasClient(InetAddress.getByName("198.51.100.1")).getSecret(),
                GLOBAL_SECRET);
        assertEquals(settings.findNasClient(InetAddress.getByName("2001:db8::1")).getSecret(),
                GLOBAL_SECRET);
    }

    /** H14: the secret from the old example configuration must stop the server. */
    @Test(expectedExceptions = IllegalStateException.class,
            expectedExceptionsMessageRegExp = ".*well-known default.*")
    public void wellKnownSecretIsRefused() throws IOException {
        radiusConfigModel.setSharedSecret("secret");
        writeModelAndGetSettings();
    }

    /** H10: without allowAnyClient the global secret no longer admits every address. */
    @Test(expectedExceptions = IllegalStateException.class,
            expectedExceptionsMessageRegExp = ".*no longer admits every address.*")
    public void globalSecretAloneIsRefused() throws IOException {
        radiusConfigModel.setAllowAnyClient(false);
        radiusConfigModel.setRadiusIpAccess(null);
        writeModelAndGetSettings();
    }

    @Test(expectedExceptions = IllegalStateException.class,
            expectedExceptionsMessageRegExp = ".*no RADIUS clients are configured.*")
    public void udpWithoutClientsIsRefused() throws IOException {
        radiusConfigModel.setAllowAnyClient(false);
        radiusConfigModel.setSharedSecret(null);
        radiusConfigModel.setRadiusIpAccess(null);
        writeModelAndGetSettings();
    }

    /** A realm without brute force detection is refused, unless the file says otherwise. */
    @Test
    public void bruteForceDetectionIsRequiredUnlessSwitchedOff() throws IOException {
        assertTrue(writeModelAndGetSettings().isRequireBruteForceDetection());
        radiusConfigModel.setRequireBruteForceDetection(false);
        assertFalse(writeModelAndGetSettings().isRequireBruteForceDetection());
    }

    private static boolean reported(java.nio.file.Path file, String mode) throws IOException {
        java.nio.file.Files.setPosixFilePermissions(file,
                java.nio.file.attribute.PosixFilePermissions.fromString(mode));
        return FileRadiusConfiguration.warnAboutPermissions(file);
    }

    /** The file holds the shared secrets; one that every account can read is reported. */
    @Test
    public void configurationThatOthersCanReadOrChangeIsReported() throws IOException {
        java.nio.file.Path file = java.nio.file.Files.createTempFile("radius", ".config");
        try {
            assertFalse(reported(file, "rw-------"));
            assertFalse(reported(file, "rw-r-----"), "a group of its own may read it");
            assertTrue(reported(file, "rw-r--r--"));
            assertTrue(reported(file, "rw-rw----"));
            assertTrue(reported(file, "rw-----w-"));
        } finally {
            java.nio.file.Files.deleteIfExists(file);
        }
        assertFalse(FileRadiusConfiguration.warnAboutPermissions(file), "no file, no report");
    }

    private RadiusClientModel legacyProtocolClient() {
        RadiusClientModel client = new RadiusClientModel();
        client.setName("old-switch");
        client.setAddresses(List.of("192.0.2.50"));
        client.setSharedSecret("old-switch-Secret-8901");
        client.setProtocols(List.of("PAP", "MSCHAPV2"));
        client.setRealms(List.of("my-realm"));
        return client;
    }

    /** H15: a RADIUS password that can be read back is only kept encrypted. */
    @Test(expectedExceptions = IllegalStateException.class,
            expectedExceptionsMessageRegExp = ".*old-switch.*credentialEncryptionKey.*")
    public void legacyProtocolWithoutCredentialKeyIsRefused() throws IOException {
        radiusConfigModel.setClients(List.of(legacyProtocolClient()));
        writeModelAndGetSettings();
    }

    @Test
    public void legacyProtocolWithCredentialKeyStarts() throws IOException {
        radiusConfigModel.setClients(List.of(legacyProtocolClient()));
        radiusConfigModel.setCredentialEncryptionKey(ModelBuilder.CREDENTIAL_KEY);
        RadiusServerSettings settings = writeModelAndGetSettings();
        assertNotNull(settings.getCredentialKey());
        assertEquals(settings.legacyProtocolClient().orElseThrow(), "old-switch");
    }

    @Test
    public void papOnlyNeedsNoCredentialKey() {
        RadiusServerSettings settings = radiusConfiguration.getRadiusSettings();
        assertNull(settings.getCredentialKey());
        assertTrue(settings.legacyProtocolClient().isEmpty());
    }

    @Test(expectedExceptions = IllegalStateException.class,
            expectedExceptionsMessageRegExp = ".*must be 32 bytes in Base64.*")
    public void malformedCredentialKeyIsRefused() throws IOException {
        radiusConfigModel.setCredentialEncryptionKey("too-short");
        writeModelAndGetSettings();
    }
}
