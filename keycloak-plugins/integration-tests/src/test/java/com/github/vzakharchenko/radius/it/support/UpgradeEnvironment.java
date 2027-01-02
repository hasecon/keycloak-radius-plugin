package com.github.vzakharchenko.radius.it.support;

import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

/**
 * The Keycloak of this build on a database that version 1.x of the plugin has used: the
 * upgrade an operator does. PostgreSQL is loaded with resources/upgrade/keycloak-1x.sql (its
 * README tells how 1.x filled it), Keycloak gets a radius.config as UPGRADING.md asks for,
 * and FreeRADIUS is the device 1.x knew as {@link #DEVICE_NAME_OF_1X}.
 *
 * <p>Keycloak also upgrades its own tables here, from 26.5.4. One node, PostgreSQL only.
 */
public final class UpgradeEnvironment implements AutoCloseable {

    /** The example realm that 1.x came with. */
    public static final String REALM = "Radius-Realm-example";
    /** How 1.x recorded the device of a session: under the name reverse DNS gave. */
    public static final String DEVICE_NAME_OF_1X = "nas.radius1x";
    /** The client in radius.config that the device is now. */
    public static final String DEVICE = "office-nas";
    public static final String DEVICE_SECRET = RadiusIntegrationEnvironment.RADCLIENT_SECRET;
    /** The one shared secret of 1.x, stored with every session; nothing uses it any more. */
    public static final String SECRET_OF_1X = "secret-of-1x-0123456789";

    private static final String DATABASE = "keycloak";
    private static final String DATABASE_PASSWORD = "upgrade-database-Password-1";
    private static final String DATABASE_ALIAS = "postgres";
    private static final String DUMP = "upgrade/keycloak-1x.sql";
    private static final String LOG = "keycloak-upgrade.log";
    /**
     * The retention is longer than the tests take, so no session that ends during them is
     * removed, and shorter than the age of the session that ended under 1.x.
     */
    private static final String RADIUS_CONFIG = """
            {
              "authPort": 1812,
              "accountPort": 1813,
              "useUdpRadius": true,
              "clients": [
                {
                  "name": "%s",
                  "addresses": ["%s"],
                  "sharedSecret": "%s",
                  "realms": ["%s"]
                }
              ],
              "coa": {
                "port": 3799,
                "useCoA": true,
                "retention": "PT10M"
              }
            }
            """;

    private final Network network = Network.newNetwork();
    private final GenericContainer<?> postgres;
    private final GenericContainer<?> device;
    private final KeycloakRadiusContainer keycloak;
    private final KeycloakAdmin admin;

    /**
     * Starts the containers; Keycloak migrates the database while it starts.
     *
     * @throws RuntimeException if Keycloak does not come up on the database of 1.x; its log
     *                          is then in the directory of the test logs
     */
    public UpgradeEnvironment() {
        postgres = new GenericContainer<>(DockerImageName.parse(
                RadiusIntegrationEnvironment.property("load.postgres.image")))
                .withNetwork(network)
                .withNetworkAliases(DATABASE_ALIAS)
                .withEnv("POSTGRES_DB", DATABASE)
                .withEnv("POSTGRES_USER", DATABASE)
                .withEnv("POSTGRES_PASSWORD",
                        LogSecrets.sent("password of the database", DATABASE_PASSWORD))
                // the image runs what it finds here once, before PostgreSQL starts for good
                .withCopyFileToContainer(MountableFile.forClasspathResource(DUMP, 0644),
                        "/docker-entrypoint-initdb.d/keycloak-1x.sql")
                .waitingFor(Wait.forLogMessage(".*database system is ready to accept "
                        + "connections.*", 2).withStartupTimeout(Duration.ofMinutes(2)));
        device = RadiusIntegrationEnvironment.freeRadius(network, DEVICE_NAME_OF_1X);
        LogSecrets.sent("shared secret of 1.x", SECRET_OF_1X);
        try {
            postgres.start();
            // the device first: radius.config names its address
            device.start();
            keycloak = keycloak(RADIUS_CONFIG.formatted(DEVICE,
                    RadiusIntegrationEnvironment.address(device), DEVICE_SECRET, REALM));
            start(keycloak);
        } catch (RuntimeException e) {
            stopContainers(null);
            throw e;
        }
        admin = new KeycloakAdmin(keycloak.baseUrl(), KeycloakRadiusContainer.ADMIN_USER,
                KeycloakRadiusContainer.ADMIN_PASSWORD);
    }

    private KeycloakRadiusContainer keycloak(String radiusConfig) {
        return new KeycloakRadiusContainer(
                RadiusIntegrationEnvironment.property("it.keycloak.image"),
                Path.of(RadiusIntegrationEnvironment.property("it.providers.dir")),
                radiusConfig, List.of())
                .withNetwork(network)
                .withEnv("KC_DB", "postgres")
                .withEnv("KC_DB_URL", "jdbc:postgresql://" + DATABASE_ALIAS + "/" + DATABASE)
                .withEnv("KC_DB_USERNAME", DATABASE)
                .withEnv("KC_DB_PASSWORD", DATABASE_PASSWORD)
                // nothing to import: the realm is in the database
                .withCommand("start-dev")
                .waitingFor(Wait.forHttp("/realms/" + REALM)
                        .forPort(KeycloakRadiusContainer.HTTP_PORT).forStatusCode(200)
                        .withStartupTimeout(Duration.ofMinutes(5)));
    }

    /** A Keycloak that does not start leaves its log behind: it says why. */
    private static void start(KeycloakRadiusContainer container) {
        try {
            container.start();
        } catch (RuntimeException e) {
            save(LOG, container.getContainerId() == null ? "" : container.getLogs());
            container.stop();
            throw e;
        }
    }

    private void stopContainers(KeycloakRadiusContainer running) {
        if (running != null) {
            running.stop();
        }
        device.stop();
        postgres.stop();
        network.close();
    }

    /**
     * Stops the containers and reads the log Keycloak wrote during and after the upgrade.
     *
     * @throws AssertionError if the log holds what it should not, see {@link ContainerLogCheck}
     */
    @Override
    public void close() {
        String log;
        try {
            log = keycloak.getLogs();
            save(LOG, log);
            save("device-upgrade.log", device.getLogs());
        } finally {
            stopContainers(keycloak);
        }
        ContainerLogCheck.Result result = ContainerLogCheck.of(log, LogSecrets.all(), false);
        save("keycloak-upgrade-log-check.txt", result.report());
        if (!result.clean()) {
            throw new AssertionError("The Keycloak log of the upgrade (" + LOG + ") holds"
                    + " what it should not.\n" + result.report());
        }
    }

    private static void save(String file, String content) {
        String dir = System.getProperty("it.logs.dir");
        if (dir != null) {
            try {
                Files.writeString(Path.of(dir, file), content);
            } catch (IOException | RuntimeException e) {
                System.err.println("could not save " + file + ": " + e);
            }
        }
    }

    public KeycloakAdmin admin() {
        return admin;
    }

    /** @return the address of the device, as Keycloak sees it */
    public String deviceAddress() {
        return RadiusIntegrationEnvironment.address(device);
    }

    /** The debug output of FreeRADIUS: every packet the device received and sent. */
    public String deviceLogs() {
        return device.getLogs();
    }

    /**
     * The device sends a request with radclient, signed with its secret in radius.config.
     *
     * @param command auth or acct
     * @return the output of radclient
     */
    public String radclient(String command, String attributes) {
        return RadiusIntegrationEnvironment.radclient(device, command, DEVICE_SECRET,
                attributes);
    }

    /**
     * Asks the database, as an operator would with psql.
     *
     * @return the rows, one per line, columns separated by |
     */
    public String sql(String query) {
        try {
            ExecResult result = postgres.execInContainer("psql", "-U", DATABASE, "-d", DATABASE,
                    "-At", "-v", "ON_ERROR_STOP=1", "-c", query);
            if (result.getExitCode() != 0) {
                throw new IllegalStateException("psql failed for \"" + query + "\": "
                        + result.getStderr());
            }
            return result.getStdout().strip();
        } catch (IOException e) {
            throw new IllegalStateException("psql failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
