package com.github.vzakharchenko.radius.configuration;

import com.github.vzakharchenko.radius.password.CredentialCipher;
import com.github.vzakharchenko.radius.models.CoASettings;
import com.github.vzakharchenko.radius.models.RadiusServerSettings;
import com.github.vzakharchenko.radius.models.file.CoASettingsModel;
import com.github.vzakharchenko.radius.models.file.RadiusConfigModel;
import com.github.vzakharchenko.radius.radius.handlers.protocols.ProtocolType;
import org.jboss.logging.Logger;
import org.keycloak.util.JsonSerialization;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.time.format.DateTimeParseException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Locale;
import java.util.Set;

import static com.github.vzakharchenko.radius.radius.handlers.protocols.ProtocolType.CHAP;
import static com.github.vzakharchenko.radius.radius.handlers.protocols.ProtocolType.MSCHAPV2;
import static com.github.vzakharchenko.radius.radius.handlers.protocols.ProtocolType.PAP;

public class FileRadiusConfiguration implements IRadiusConfiguration {
    private static final Logger LOGGER = Logger.getLogger(FileRadiusConfiguration.class);
    public static final String FILE_VARIABLE = "KEYCLOAK_PATH";
    public static final String FILE_CONFIG_VARIABLE = "RADIUS_CONFIG_PATH";
    public static final String CONFIG = "config";

    private RadiusServerSettings radiusSettings;

    protected FileRadiusConfiguration() {
    }

    private File configPath() {
        return System.getenv(FILE_CONFIG_VARIABLE) != null ?
                new File(System.getenv(FILE_CONFIG_VARIABLE)) :
                new File(System.getenv(FILE_VARIABLE) != null ?
                        new File(System.getenv(FILE_VARIABLE), CONFIG).getAbsolutePath() : CONFIG);
    }

    @Override
    public RadiusServerSettings getRadiusSettings() {
        if (radiusSettings == null) {
            Path file = configPath().toPath().resolve("radius.config");
            if (!Files.exists(file)) {
                throw new IllegalStateException(file.toAbsolutePath() + " does not exist");
            }
            warnAboutPermissions(file);

            try (InputStream fileInputStream = Files.newInputStream(file)) {
                RadiusConfigModel configModel = JsonSerialization
                        .readValue(fileInputStream, RadiusConfigModel.class);
                radiusSettings = transform(configModel);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }
        return radiusSettings;
    }

    /**
     * The file holds the shared secrets, and whoever can change it decides which devices are
     * trusted. A file that every account can read, or that others than its owner can write,
     * is reported; where the file system has no such permissions nothing is checked.
     */
    /* default */ static boolean warnAboutPermissions(Path file) {
        try {
            Set<PosixFilePermission> permissions = Files.getPosixFilePermissions(file);
            boolean open = permissions.contains(PosixFilePermission.OTHERS_READ)
                    || permissions.contains(PosixFilePermission.OTHERS_WRITE)
                    || permissions.contains(PosixFilePermission.GROUP_WRITE);
            if (open) {
                LOGGER.warnf("%s holds the shared secrets and has the permissions %s: every "
                        + "account can read it, or others than its owner can change it. Give "
                        + "it to the account Keycloak runs as, with mode 600 (or 640 for a "
                        + "group of its own).", file.toAbsolutePath(),
                        PosixFilePermissions.toString(permissions));
            }
            return open;
        } catch (UnsupportedOperationException | IOException e) {
            LOGGER.debug("the permissions of radius.config cannot be read", e);
            return false;
        }
    }

    // use for testing only
    public void setRadiusSettings(RadiusServerSettings radiusSettings) {
        this.radiusSettings = radiusSettings;
    }

    private CoASettings transform(CoASettingsModel coASettingsModel) {
        CoASettings coASettings = new CoASettings();
        if (coASettingsModel != null) {
            coASettings.setCoaPort(coASettingsModel.getPort());
            coASettings.setUseCoAPackage(coASettingsModel.isUseCoA());
            coASettings.setRetention(retention(coASettingsModel.getRetention()));
        }
        return coASettings;
    }

    private static Duration retention(String value) {
        if (value == null || value.isBlank()) {
            return CoASettings.DEFAULT_RETENTION;
        }
        try {
            return Duration.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalStateException("radius.config: \"coa.retention\" must be an "
                    + "ISO-8601 duration such as \"P30D\"", e);
        }
    }

    private RadiusServerSettings transform(RadiusConfigModel configModel) {
        RadiusServerSettings radiusServerSettings = new RadiusServerSettings();
        radiusServerSettings.setAccountPort(configModel.getAccountPort());
        radiusServerSettings.setAuthPort(configModel.getAuthPort());
        radiusServerSettings.setNumberThreads(configModel.getNumberThreads());
        radiusServerSettings.setCoASettings(transform(configModel.getCoa()));
        radiusServerSettings.setUseUdpRadius(configModel.isUseUdpRadius());
        radiusServerSettings.setExternalDictionary(configModel.getExternalDictionary());

        transformOtpWithoutPassword(configModel, radiusServerSettings);
        bruteForceDetection(configModel, radiusServerSettings);
        radiusServerSettings.setNasClients(NasClientFactory.create(configModel));
        radiusServerSettings.setUpstreams(UpstreamFactory.create(configModel));
        radiusServerSettings.setRadSecSettings(RadSecFactory.create(configModel.getRadsec(),
                radiusServerSettings.getNasClients()));
        radiusServerSettings.setCredentialKey(CredentialCipher.key(
                configModel.getCredentialEncryptionKey(),
                System.getenv(CredentialCipher.ENVIRONMENT_VARIABLE)));
        requireKeyForLegacyProtocols(radiusServerSettings);
        if (configModel.isUseUdpRadius() && radiusServerSettings.getNasClients().isEmpty()) {
            throw new IllegalStateException("radius.config: no RADIUS clients are configured. "
                    + "List the devices that may connect under \"clients\".");
        }
        return radiusServerSettings;
    }

    private static void bruteForceDetection(RadiusConfigModel configModel,
                                            RadiusServerSettings settings) {
        settings.setRequireBruteForceDetection(configModel.isRequireBruteForceDetection());
        if (!configModel.isRequireBruteForceDetection()) {
            LOGGER.warn("radius.config: \"requireBruteForceDetection\" is off. In a realm "
                    + "without brute force detection, passwords and one-time codes can be "
                    + "guessed over RADIUS without limit.");
        }
    }

    /**
     * CHAP and MSCHAPv2 need a RADIUS password per user that can be read back. Such
     * passwords are only kept encrypted, so allowing these protocols requires the key.
     */
    private static void requireKeyForLegacyProtocols(RadiusServerSettings settings) {
        settings.legacyProtocolClient().filter(name -> settings.getCredentialKey() == null)
                .ifPresent(name -> {
                    throw new IllegalStateException("radius.config: client \"" + name
                            + "\" allows CHAP or MSCHAPv2. These need a RADIUS password for "
                            + "every user that can be read back, and such passwords are "
                            + "only stored encrypted. Set \"credentialEncryptionKey\" (or "
                            + "the environment variable "
                            + CredentialCipher.ENVIRONMENT_VARIABLE + ") to the output of "
                            + "\"openssl rand -base64 32\".");
                });
    }

    @SuppressWarnings("deprecation")
    private static void transformOtpWithoutPassword(RadiusConfigModel configModel,
                                                    RadiusServerSettings radiusServerSettings) {
        Set<String> otpWithoutPassword = configModel.getOtpWithoutPassword();
        if (otpWithoutPassword.isEmpty() && configModel.isOtp()) {
            transformOtpLegacy(radiusServerSettings);
        } else {
            otpWithoutPassword.forEach(val -> {
                try {
                    radiusServerSettings.addOtpWithoutPassword(
                            ProtocolType.valueOf(val.toUpperCase(Locale.ROOT)));
                } catch (IllegalArgumentException e) {
                    LOGGER.errorf("RADIUS configuration \"otpWithoutPassword\" contains " +
                            "unsupported value \"%1$s\", this value is ignored.", val);
                }
            });
            if (configModel.isOtp()) {
                LOGGER.warn("RADIUS configuration \"otp\":true is superseded by " +
                        "\"otpWithoutPassword\" setting, \"otp\" is ignored.");
            }
        }
    }

    private static void transformOtpLegacy(RadiusServerSettings radiusServerSettings) {
        // legacy support for pre 1.4.13 configuration
        LOGGER.warnf("RADIUS configuration \"otp\":true is superseded by " + //
                        "\"otpWithoutPassword\" setting, please update your configuration. " + //
                        "Instead \"otpWithoutPassword\":[\"%1$s\", \"%2$s\"] is used, " + //
                        "not \"%3$s\".",
                CHAP.name(), MSCHAPV2.name(), PAP.name());
        radiusServerSettings.addOtpWithoutPassword(CHAP);
        radiusServerSettings.addOtpWithoutPassword(MSCHAPV2);
    }
}
