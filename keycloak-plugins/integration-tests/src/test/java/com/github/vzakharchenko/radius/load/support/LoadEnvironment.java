package com.github.vzakharchenko.radius.load.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.github.vzakharchenko.radius.it.support.ContainerLogCheck;
import com.github.vzakharchenko.radius.it.support.KeycloakRadiusContainer;
import com.github.vzakharchenko.radius.it.support.LogSecrets;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.utility.DockerImageName;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Keycloak as it runs in production, for the load tests: started with {@code start}, on
 * PostgreSQL, with the log at INFO, metrics switched on and a fixed share of processor and
 * memory. The integration tests run Keycloak in development mode on H2 with every log line
 * the plugin can write; that is right for them and wrong for a measurement.
 *
 * <p>One node. A cluster is not covered here.
 */
public final class LoadEnvironment {

    public static final String SHARED_SECRET = "load-shared-secret-0123456789";

    private static final int MANAGEMENT_PORT = 9000;
    private static final String DATABASE = "keycloak";
    private static final String DATABASE_PASSWORD = "load-database-Password-1";
    private static final String DATABASE_ALIAS = "postgres";
    private static final String RADCLIENT_FILE = "/tmp/load-requests.txt";
    private static final long MEBIBYTE = 1024L * 1024L;
    private static final long NANO_CPUS = 1_000_000_000L;
    /**
     * What Keycloak prints outside its log format when it is started with {@code start}: it
     * first builds itself with the providers, and it warns that the test reaches it over HTTP.
     * None of it holds a value from a packet.
     */
    private static final Pattern BUILD_OUTPUT = Pattern.compile("^(Updating the configuration "
            + "and installing your custom providers.*|Changes detected in configuration\\. "
            + "Updating the server image\\.|Server configuration updated and .*|"
            + "\\tkc\\.sh show-config|Next time.* --optimized .*|"
            + "WARNING: With HTTPS not enabled, .*|"
            + "\\d{4}-\\d{2}-\\d{2} [\\d:,]+ WARNING +\\[io\\.opentelemetry\\.usage] .*)$");
    private static final ObjectMapper JSON = new ObjectMapper()
            .enable(SerializationFeature.INDENT_OUTPUT);

    private static LoadEnvironment instance;

    private final Network network = Network.newNetwork();
    private final GenericContainer<?> postgres;
    private final GenericContainer<?> radclient;
    private final KeycloakRadiusContainer keycloak;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5)).build();
    private final Map<String, Object> report = new LinkedHashMap<>();
    private final int cpus = Integer.getInteger("load.keycloak.cpus", 2);
    private final int memoryMb = Integer.getInteger("load.keycloak.memoryMb", 2048);
    private final int users = Integer.getInteger("load.users", 200);

    private LoadEnvironment() {
        postgres = new GenericContainer<>(DockerImageName.parse(property("load.postgres.image")))
                .withNetwork(network)
                .withNetworkAliases(DATABASE_ALIAS)
                .withEnv("POSTGRES_DB", DATABASE)
                .withEnv("POSTGRES_USER", DATABASE)
                .withEnv("POSTGRES_PASSWORD",
                        LogSecrets.sent("password of the database", DATABASE_PASSWORD))
                // the image starts PostgreSQL twice: once to initialise, once for good
                .waitingFor(Wait.forLogMessage(".*database system is ready to accept "
                        + "connections.*", 2).withStartupTimeout(Duration.ofMinutes(2)));
        postgres.start();
        // FreeRADIUS is not started: the container is the home of radclient
        radclient = new GenericContainer<>(DockerImageName.parse(property("it.freeradius.image")))
                .withNetwork(network)
                .withCreateContainerCmdModifier(cmd -> cmd.withEntrypoint("sleep")
                        .withCmd("infinity"));
        radclient.start();
        keycloak = keycloak();
        keycloak.start();
        report.put("keycloakImage", property("it.keycloak.image"));
        report.put("keycloakCpus", cpus);
        report.put("keycloakMemoryMb", memoryMb);
        report.put("database", property("load.postgres.image"));
        report.put("users", users);
        report.put("driverProcessors", Runtime.getRuntime().availableProcessors());
    }

    private KeycloakRadiusContainer keycloak() {
        KeycloakRadiusContainer container = new KeycloakRadiusContainer(
                property("it.keycloak.image"), Path.of(property("it.providers.dir")),
                resource("/load/radius.config"), List.of())
                .withRealm("realm-radius-load.json", LoadRealm.json(users))
                .withNetwork(network)
                .withEnv("KC_LOG_LEVEL", "INFO")
                .withEnv("KC_DB", "postgres")
                .withEnv("KC_DB_URL", "jdbc:postgresql://" + DATABASE_ALIAS + "/" + DATABASE)
                .withEnv("KC_DB_USERNAME", DATABASE)
                .withEnv("KC_DB_PASSWORD", DATABASE_PASSWORD)
                .withEnv("KC_HTTP_ENABLED", "true")
                .withEnv("KC_HOSTNAME_STRICT", "false")
                .withEnv("KC_CACHE", "local")
                .withEnv("KC_METRICS_ENABLED", "true")
                .withEnv("KC_HEALTH_ENABLED", "true")
                .withCommand("start", "--import-realm")
                // started with start, Keycloak listens before it has set up the database and
                // imported the realm; the run begins when the realm answers
                .waitingFor(Wait.forHttp("/realms/" + LoadRealm.NAME)
                        .forPort(KeycloakRadiusContainer.HTTP_PORT).forStatusCode(200)
                        .withStartupTimeout(Duration.ofMinutes(5)))
                .withCreateContainerCmdModifier(cmd -> cmd.getHostConfig()
                        .withNanoCPUs(cpus * NANO_CPUS)
                        .withMemory(memoryMb * MEBIBYTE));
        container.addExposedPort(MANAGEMENT_PORT);
        LogSecrets.sent("shared secret of the load devices", SHARED_SECRET);
        return container;
    }

    public static synchronized LoadEnvironment get() {
        if (instance == null) {
            instance = new LoadEnvironment();
        }
        return instance;
    }

    /**
     * Stops the containers, writes the report and reads the log Keycloak wrote under load.
     *
     * @throws AssertionError if the log holds what it should not, see {@link ContainerLogCheck}
     */
    public static synchronized void shutdown() {
        if (instance != null) {
            LoadEnvironment stopping = instance;
            instance = null;
            String log;
            try {
                log = stopping.keycloak.getLogs();
                stopping.save("keycloak-load.log", log);
                stopping.save("load-report.json", stopping.reportJson());
            } finally {
                stopping.keycloak.stop();
                stopping.radclient.stop();
                stopping.postgres.stop();
                stopping.network.close();
            }
            stopping.checkLog(log);
        }
    }

    private void checkLog(String log) {
        StringBuilder records = new StringBuilder(log.length());
        log.lines().filter(line -> !BUILD_OUTPUT.matcher(line).matches())
                .forEach(line -> records.append(line).append('\n'));
        ContainerLogCheck.Result result = ContainerLogCheck.of(records.toString(),
                LogSecrets.all(), false);
        save("keycloak-load-log-check.txt", result.report());
        if (!result.clean()) {
            throw new AssertionError("The Keycloak log of the load run (keycloak-load.log)"
                    + " holds what it should not.\n" + result.report());
        }
    }

    /** The number of processors Keycloak may use; the plugin sizes its handlers by it. */
    public int cpus() {
        return cpus;
    }

    public int users() {
        return users;
    }

    /** Devices that reach Keycloak from the machine of the test run, through Docker. */
    public LoadDriver driver() {
        return new LoadDriver(keycloak.getHost(),
                keycloak.mappedUdpPort(KeycloakRadiusContainer.AUTH_PORT), SHARED_SECRET);
    }

    /** What the metrics endpoint of Keycloak shows now. */
    public MetricsSnapshot metrics() {
        HttpResponse<String> response = get(managementUrl("/metrics"), Duration.ofSeconds(10));
        if (response.statusCode() != 200) {
            throw new IllegalStateException("the metrics endpoint answers "
                    + response.statusCode());
        }
        return MetricsSnapshot.parse(response.body());
    }

    /** A page of the realm: answered by Keycloak itself, with the database behind it. */
    public String realmUrl() {
        return keycloak.baseUrl() + "/realms/" + LoadRealm.NAME;
    }

    /** The readiness check of Keycloak. */
    public String readyUrl() {
        return managementUrl("/health/ready");
    }

    private String managementUrl(String path) {
        return "http://" + keycloak.getHost() + ":" + keycloak.getMappedPort(MANAGEMENT_PORT)
                + path;
    }

    /**
     * @return the answer
     * @throws IllegalStateException if none came within the timeout
     */
    public HttpResponse<String> get(String url, Duration timeout) {
        try {
            return http.send(HttpRequest.newBuilder(URI.create(url)).timeout(timeout)
                    .GET().build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new IllegalStateException("no answer from " + url + ": " + e, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    /**
     * Logs users in with FreeRADIUS' radclient, over the Docker network: another RADIUS
     * implementation than the driver, and no port mapping in between.
     *
     * @param requests  the attribute list of every login
     * @param perSecond the number of requests radclient sends a second
     * @return the output of radclient, with its summary
     */
    public String radclient(List<String> requests, int perSecond) {
        String secret = LogSecrets.sent("shared secret used by radclient", SHARED_SECRET);
        try {
            radclient.copyFileToContainer(Transferable.of(
                    String.join("\n\n", requests) + "\n"), RADCLIENT_FILE);
            return radclient.execInContainer("sh", "-c", "radclient -x -s -t 3 -r 3 -p 16 -n "
                    + perSecond + " -f " + RADCLIENT_FILE + " "
                    + KeycloakRadiusContainer.NETWORK_ALIAS + ":"
                    + KeycloakRadiusContainer.AUTH_PORT + " auth '" + secret + "' 2>&1")
                    .getStdout();
        } catch (IOException e) {
            throw new IllegalStateException("radclient failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    /** Adds the numbers of a scenario to the report of the run. */
    public void report(String scenario, Map<String, Object> numbers) {
        report.put(scenario, numbers);
    }

    private String reportJson() {
        try {
            return JSON.writeValueAsString(report) + "\n";
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void save(String file, String content) {
        String dir = System.getProperty("it.logs.dir");
        if (dir != null) {
            try {
                Files.writeString(Path.of(dir, file), content);
            } catch (IOException | RuntimeException e) {
                System.err.println("could not save " + file + ": " + e);
            }
        }
    }

    private static String resource(String name) {
        try (InputStream stream = LoadEnvironment.class.getResourceAsStream(name)) {
            if (stream == null) {
                throw new IllegalStateException(name + " is not on the classpath");
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String property(String name) {
        String value = System.getProperty(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("system property " + name + " is not set;"
                    + " run the load tests through Maven (-Pload)");
        }
        return value;
    }
}
