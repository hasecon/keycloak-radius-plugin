package com.github.vzakharchenko.radius.it.support;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One Keycloak for the whole test run, plus a FreeRADIUS container (upstream and radclient). */
public final class RadiusIntegrationEnvironment {

    public static final String REALM = "radius-it";
    public static final String REALM_2 = "radius-it-2";
    /** Secret of the client "it-test-client": every address but the FreeRADIUS container. */
    public static final String SHARED_SECRET = "it-shared-secret-0123456789";
    /**
     * The secret Keycloak and the FreeRADIUS container share, in both directions: the client
     * "it-radclient" (realm radius-it only), the upstream server and the Disconnect-Requests.
     */
    public static final String RADCLIENT_SECRET = "upstream-secret-0123456789";
    /** FreeRADIUS: the upstream server of the proxy tests, and the home of radclient. */
    public static final String UPSTREAM_ALIAS = "upstream";

    private static final Pattern RADCLIENT_PASSWORD = Pattern.compile(
            "User-Password\\s*=\\s*\"?([^,\"]+)");
    private static final String LOG_CHECK_REPORT = "keycloak-log-check.txt";

    private static RadiusIntegrationEnvironment instance;

    private final Network network = Network.newNetwork();
    private final KeycloakRadiusContainer keycloak;
    private final GenericContainer<?> upstream;
    private final KeycloakAdmin admin;

    private RadiusIntegrationEnvironment() {
        upstream = freeRadius(network, UPSTREAM_ALIAS);
        // FreeRADIUS first: its address is a RADIUS client of its own in radius.config
        upstream.start();
        keycloak = new KeycloakRadiusContainer(property("it.keycloak.image"),
                Path.of(property("it.providers.dir")), radiusConfig()).withNetwork(network);
        keycloak.start();
        admin = new KeycloakAdmin(keycloak.baseUrl(), KeycloakRadiusContainer.ADMIN_USER,
                KeycloakRadiusContainer.ADMIN_PASSWORD);
    }

    /**
     * FreeRADIUS as the counterpart of Keycloak: upstream server, device that listens for
     * Disconnect-Requests (resources/upstream), and the home of radclient.
     *
     * @param alias the name of the container on the network
     */
    /* default */ static GenericContainer<?> freeRadius(Network network, String alias) {
        return new GenericContainer<>(DockerImageName.parse(property("it.freeradius.image")))
                .withNetwork(network)
                .withNetworkAliases(alias)
                .withCopyFileToContainer(MountableFile.forClasspathResource(
                        "upstream/clients.conf", 0644), "/etc/freeradius/clients.conf")
                .withCopyFileToContainer(MountableFile.forClasspathResource(
                                "upstream/authorize", 0644),
                        "/etc/freeradius/mods-config/files/authorize")
                .withCopyFileToContainer(MountableFile.forClasspathResource(
                        "upstream/coa", 0644), "/etc/freeradius/sites-enabled/coa")
                .withCommand("-X")
                .waitingFor(Wait.forLogMessage(".*Ready to process requests.*", 1)
                        .withStartupTimeout(Duration.ofMinutes(2)));
    }

    /** @return the address of a container on the network of the test run */
    /* default */ static String address(GenericContainer<?> container) {
        return container.getContainerInfo().getNetworkSettings().getNetworks()
                .values().iterator().next().getIpAddress();
    }

    private String radiusConfig() {
        String address = address(upstream);
        try (InputStream template = RadiusIntegrationEnvironment.class
                .getResourceAsStream("/radius.config")) {
            return new String(template.readAllBytes(), StandardCharsets.UTF_8)
                    .replace("@RADCLIENT_ADDRESS@", address);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static synchronized RadiusIntegrationEnvironment get() {
        if (instance == null) {
            instance = new RadiusIntegrationEnvironment();
        }
        return instance;
    }

    /**
     * Stops the containers and reads the log Keycloak wrote during the run.
     *
     * @throws AssertionError if the log holds what it should not, see {@link ContainerLogCheck}
     */
    public static synchronized void shutdown() {
        if (instance != null) {
            RadiusIntegrationEnvironment stopping = instance;
            instance = null;
            String log;
            try {
                log = stopping.saveLogs();
            } finally {
                stopping.upstream.stop();
                stopping.keycloak.stop();
                stopping.network.close();
            }
            checkLog(log);
        }
    }

    private static void checkLog(String log) {
        // with -Dit.test only some of the tests ran, and not every record is to be expected
        boolean wholeRun = System.getProperty("it.test", "").isBlank();
        ContainerLogCheck.Result result = ContainerLogCheck.of(log, LogSecrets.all(), wholeRun);
        String dir = System.getProperty("it.logs.dir");
        if (dir != null) {
            try {
                Files.writeString(Path.of(dir, LOG_CHECK_REPORT), result.report());
            } catch (IOException e) {
                System.err.println("could not save the check of the Keycloak log: " + e);
            }
        }
        if (!result.clean()) {
            throw new AssertionError("The Keycloak log of this run (keycloak-container.log)"
                    + " holds what it should not.\n" + result.report());
        }
    }

    public RadiusTestClient authClient() {
        return new RadiusTestClient(keycloak.getHost(),
                keycloak.mappedUdpPort(KeycloakRadiusContainer.AUTH_PORT), SHARED_SECRET);
    }

    public RadiusTestClient accountingClient() {
        return new RadiusTestClient(keycloak.getHost(),
                keycloak.mappedUdpPort(KeycloakRadiusContainer.ACCOUNTING_PORT), SHARED_SECRET);
    }

    /**
     * Opens a RADIUS over TLS connection to Keycloak.
     *
     * @param identity device, unlisted or untrusted (see resources/radsec), or null to
     *                 connect without a certificate
     */
    public RadSecTestClient radSecClient(String identity) throws IOException {
        return RadSecTestClient.connect(keycloak.getHost(),
                keycloak.getMappedPort(KeycloakRadiusContainer.RADSEC_PORT), identity);
    }

    /** One admin client for the whole run: it keeps its connections and its token. */
    public KeycloakAdmin admin() {
        return admin;
    }

    public String keycloakLogs() {
        return keycloak.getLogs();
    }

    /** The debug output of FreeRADIUS: every packet it received and sent. */
    public String upstreamLogs() {
        return upstream.getLogs();
    }

    /**
     * Runs FreeRADIUS' radclient against Keycloak over the Docker network and returns its output.
     * The attribute list is passed on standard input, exactly as an operator would do.
     */
    public String radclient(String attributes, String... options) {
        return radclientAs("auth", RADCLIENT_SECRET, attributes, options);
    }

    /**
     * @param command auth, acct or status
     * @param secret  the shared secret radclient uses
     */
    public synchronized String radclientAs(String command, String secret, String attributes,
                                           String... options) {
        return radclient(upstream, command, secret, attributes, options);
    }

    /**
     * Runs radclient in a FreeRADIUS container against the Keycloak of its network.
     *
     * @param command auth, acct or status
     */
    /* default */ static String radclient(GenericContainer<?> home, String command,
                                          String secret, String attributes,
                                          String... options) {
        int port = "acct".equals(command) ? KeycloakRadiusContainer.ACCOUNTING_PORT
                : KeycloakRadiusContainer.AUTH_PORT;
        LogSecrets.sent("shared secret used by radclient", secret);
        Matcher password = RADCLIENT_PASSWORD.matcher(attributes);
        while (password.find()) {
            LogSecrets.sent("password sent by radclient", password.group(1));
        }
        String shell = "echo '" + attributes + "' | radclient -x -t 3 -r 1 "
                + String.join(" ", options) + " " + KeycloakRadiusContainer.NETWORK_ALIAS + ":"
                + port + " " + command + " '" + secret + "' 2>&1";
        try {
            return home.execInContainer("sh", "-c", shell).getStdout();
        } catch (IOException e) {
            throw new IllegalStateException("radclient failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    /**
     * @return the log of Keycloak
     */
    private String saveLogs() {
        String log = keycloak.getLogs();
        String dir = System.getProperty("it.logs.dir");
        if (dir != null) {
            try {
                Files.writeString(Path.of(dir, "keycloak-container.log"), log);
                Files.writeString(Path.of(dir, "upstream-container.log"), upstream.getLogs());
            } catch (IOException | RuntimeException e) {
                System.err.println("could not save the Keycloak log: " + e);
            }
        }
        return log;
    }

    /* default */ static String property(String name) {
        String value = System.getProperty(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("system property " + name + " is not set;"
                    + " run the integration tests through Maven (-Pit)");
        }
        return value;
    }
}
