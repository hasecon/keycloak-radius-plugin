package com.github.vzakharchenko.radius.load.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.vzakharchenko.radius.it.support.ContainerLogCheck;
import com.github.vzakharchenko.radius.it.support.KeycloakRadiusContainer;
import com.github.vzakharchenko.radius.it.support.LogSecrets;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.utility.DockerImageName;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Keycloak as it runs in production, for the load tests: started with {@code start}, on
 * PostgreSQL, with the log at INFO, metrics switched on and a fixed share of processor and
 * memory. The integration tests run Keycloak in development mode on H2 with every log line
 * the plugin can write; that is right for them and wrong for a measurement.
 *
 * <p>Next to Keycloak run two containers with FreeRADIUS' tools. One is a device like the
 * driver. The other is a stranger: {@code radius.config} lists every address but its own, so
 * what it sends comes from a sender the server does not know.
 *
 * <p>One node. A cluster is not covered here.
 */
public final class LoadEnvironment {

    public static final String SHARED_SECRET = "load-shared-secret-0123456789";

    private static final int MANAGEMENT_PORT = 9000;
    private static final String NETTY_USED = "netty_allocator_memory_used";
    private static final String DATABASE = "keycloak";
    private static final String DATABASE_PASSWORD = "load-database-Password-1";
    private static final String DATABASE_ALIAS = "postgres";
    private static final String RADCLIENT_FILE = "/tmp/load-requests.txt";
    private static final String STRANGER_SCRIPT = "/tmp/stranger.pl";
    private static final String HEAP = "jvm_memory_used_bytes";
    private static final String WAITING = "keycloak_radius_requests_waiting";
    private static final String BUSY = "keycloak_radius_handlers_busy";
    private static final Pattern STRANGER_RESULT = Pattern.compile(
            "sent=(\\d+) failed=(\\d+) replies=(\\d+)");
    private static final Pattern ANONYMOUS_MEMORY = Pattern.compile("(?m)^anon (\\d+)$");
    private static final int ADDRESS_BITS = 32;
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
    private final GenericContainer<?> stranger;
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
        // FreeRADIUS is not started: the containers are the home of radclient and of Perl
        radclient = tools();
        radclient.start();
        stranger = tools().withCopyToContainer(
                Transferable.of(resource("/load/stranger.pl")), STRANGER_SCRIPT);
        stranger.start();
        keycloak = keycloak(radiusConfig(address(stranger)));
        keycloak.start();
        report.put("keycloakImage", property("it.keycloak.image"));
        report.put("keycloakCpus", cpus);
        report.put("keycloakMemoryMb", memoryMb);
        report.put("database", property("load.postgres.image"));
        report.put("users", users);
        report.put("driverProcessors", Runtime.getRuntime().availableProcessors());
    }

    private GenericContainer<?> tools() {
        return new GenericContainer<>(DockerImageName.parse(property("it.freeradius.image")))
                .withNetwork(network)
                .withCreateContainerCmdModifier(cmd -> cmd.withEntrypoint("sleep")
                        .withCmd("infinity"));
    }

    /** @return the address of a container on the network of the run */
    private static String address(GenericContainer<?> container) {
        return container.getContainerInfo().getNetworkSettings().getNetworks().values()
                .iterator().next().getIpAddress();
    }

    /**
     * One client for all devices of the run, wherever they send from; only the stranger is
     * not among its addresses.
     */
    private static String radiusConfig(String strangerAddress) {
        ObjectNode config = JSON.createObjectNode()
                .put("authPort", KeycloakRadiusContainer.AUTH_PORT)
                .put("accountPort", KeycloakRadiusContainer.ACCOUNTING_PORT)
                .put("useUdpRadius", true);
        ObjectNode client = config.putArray("clients").addObject().put("name", "load-driver");
        ArrayNode addresses = client.putArray("addresses");
        everyAddressBut(strangerAddress).forEach(addresses::add);
        client.put("sharedSecret", SHARED_SECRET);
        // a device that names no realm logs in to the first
        client.putArray("realms").add(LoadRealm.NAME).add(LoadRealm.STRICT);
        return config.toPrettyString();
    }

    /**
     * @param excluded an IPv4 address
     * @return the ranges that together hold every IPv4 address but that one: for every bit of
     * the address, the range of the addresses that differ from it in that bit first
     */
    static List<String> everyAddressBut(String excluded) {
        int address;
        try {
            address = ByteBuffer.wrap(InetAddress.getByName(excluded).getAddress()).getInt();
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException(excluded + " is no IPv4 address", e);
        }
        List<String> ranges = new ArrayList<>(ADDRESS_BITS);
        for (int prefix = 1; prefix <= ADDRESS_BITS; prefix++) {
            int bit = 1 << ADDRESS_BITS - prefix;
            // the other value of this bit, and nothing after it
            int network = (address ^ bit) & -bit;
            ranges.add((network >>> 24) + "." + (network >>> 16 & 0xff) + "."
                    + (network >>> 8 & 0xff) + "." + (network & 0xff) + "/" + prefix);
        }
        return ranges;
    }

    private KeycloakRadiusContainer keycloak(String radiusConfig) {
        KeycloakRadiusContainer container = new KeycloakRadiusContainer(
                property("it.keycloak.image"), Path.of(property("it.providers.dir")),
                radiusConfig, List.of())
                .withRealm("realm-radius-load.json", LoadRealm.json(users))
                .withRealm("realm-radius-load-strict.json", LoadRealm.strictJson())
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
                stopping.stranger.stop();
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

    /** Where the devices send their Access-Requests, for a test that sends packets itself. */
    public InetSocketAddress radiusAddress() {
        return new InetSocketAddress(keycloak.getHost(),
                keycloak.mappedUdpPort(KeycloakRadiusContainer.AUTH_PORT));
    }

    /** What the metrics endpoint of Keycloak shows now. */
    public MetricsSnapshot metrics() {
        return metrics(Duration.ofSeconds(10));
    }

    /**
     * @throws IllegalStateException if the endpoint does not answer in time, or not with 200
     */
    public MetricsSnapshot metrics(Duration timeout) {
        HttpResponse<String> response = get(managementUrl("/metrics"), timeout);
        if (response.statusCode() != 200) {
            throw new IllegalStateException("the metrics endpoint answers "
                    + response.statusCode());
        }
        return MetricsSnapshot.parse(response.body());
    }

    /**
     * What Keycloak holds on to at this moment. Call it when no device is at work: it makes
     * the Java machine collect its garbage first, so that the heap holds only what is still in
     * use. A number that keeps rising from one call to the next is a leak.
     *
     * @param heapAfterGc   bytes of the Java heap in use after a full collection
     * @param nettyPooled   bytes the pooled buffer allocators of Netty have taken from the
     *                      system, to hand out again and again
     * @param nettyPinned   bytes of those that buffers hold right now
     * @param nettyUnpooled bytes of buffers outside the pools that were made and not given
     *                      back. Netty counts them down when a buffer is released, not when
     *                      the collector frees it: code that never releases such buffers
     *                      makes this number rise for ever, with no memory behind it
     * @param processMemory bytes of memory of all processes in the container, files not
     *                      counted: heap, buffers, stacks and the Java machine itself
     * @param threads       live threads of the Java machine
     * @param openFiles     open files and sockets of the Java machine
     */
    public record Vitals(long heapAfterGc, long nettyPooled, long nettyPinned,
                         long nettyUnpooled, long processMemory, int threads,
                         int openFiles) {

        /** The numbers for the report, memory in MiB. */
        public Map<String, Object> numbers() {
            Map<String, Object> numbers = new LinkedHashMap<>();
            numbers.put("heapAfterGcMb", mebibytes(heapAfterGc));
            numbers.put("nettyPooledMb", mebibytes(nettyPooled));
            numbers.put("nettyPinnedMb", mebibytes(nettyPinned));
            numbers.put("nettyUnpooledMb", mebibytes(nettyUnpooled));
            numbers.put("processMemoryMb", mebibytes(processMemory));
            numbers.put("threads", threads);
            numbers.put("openFiles", openFiles);
            return numbers;
        }

        public static double mebibytes(long bytes) {
            return Math.round(bytes * 10.0 / MEBIBYTE) / 10.0;
        }
    }

    /** See {@link Vitals}. */
    public Vitals vitals() {
        // Keycloak is the first process of its container
        exec(keycloak, "jcmd", "1", "GC.run");
        MetricsSnapshot now = metrics();
        if (!now.has(HEAP)) {
            throw new IllegalStateException("the metrics endpoint does not show " + HEAP);
        }
        Matcher anonymous = ANONYMOUS_MEMORY.matcher(
                exec(keycloak, "cat", "/sys/fs/cgroup/memory.stat"));
        return new Vitals((long) now.sum(HEAP, "area=\"heap\""),
                (long) now.sum(NETTY_USED, "allocator_type=\"PooledByteBufAllocator\""),
                (long) now.sum("netty_allocator_memory_pinned"),
                (long) now.sum(NETTY_USED, "allocator_type=\"UnpooledByteBufAllocator\""),
                anonymous.find() ? Long.parseLong(anonymous.group(1)) : -1,
                (int) now.sum("jvm_threads_live_threads"),
                (int) now.sum("process_files_open_files"));
    }

    /** @return the number of lines Keycloak has logged so far */
    public long logLines() {
        return keycloak.getLogs().lines().count();
    }

    /** @return what Keycloak logged after its first so many lines */
    public Stream<String> logAfter(long lines) {
        return keycloak.getLogs().lines().skip(lines);
    }

    /**
     * @param limitSeconds how long the server may take
     * @return the seconds until the queue was empty, no handler was busy and one login was
     * accepted within its first timeout; -1 if that did not happen in time
     */
    public double secondsUntilRecovered(int limitSeconds) throws InterruptedException {
        long started = System.nanoTime();
        long end = started + TimeUnit.SECONDS.toNanos(limitSeconds);
        LoadDriver.Plan oneLogin = new LoadDriver.Plan(List.of(new LoadDriver.Device(
                LoadRealm.user(0), LoadRealm.PASSWORD, true)), Duration.ofMillis(1),
                Duration.ofMillis(1), Duration.ofSeconds(3), 1);
        while (System.nanoTime() < end) {
            MetricsSnapshot now = metrics();
            if (now.sum(WAITING) == 0 && now.sum(BUSY) == 0
                    && driver().run(oneLogin).rightAccepted() >= 1) {
                return Math.round((System.nanoTime() - started) / 1e8) / 10.0;
            }
            Thread.sleep(500);
        }
        return -1;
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

    /**
     * What the stranger sent and got back.
     *
     * @param sent    datagrams the stranger sent
     * @param replies datagrams that came back to it
     */
    public record Strange(long sent, long replies) {
    }

    /**
     * Sends one packet over and over from the container whose address the server does not
     * know, from several ports, and waits two seconds for replies.
     *
     * @param packet    what to send, to the port for Access-Requests
     * @param perSecond datagrams a second
     */
    public Strange strangerSends(byte[] packet, int perSecond, int seconds) {
        String output = exec(stranger, "perl", STRANGER_SCRIPT,
                KeycloakRadiusContainer.NETWORK_ALIAS,
                String.valueOf(KeycloakRadiusContainer.AUTH_PORT),
                HexFormat.of().formatHex(packet), String.valueOf(perSecond),
                String.valueOf(seconds));
        Matcher result = STRANGER_RESULT.matcher(output);
        if (!result.find() || !"0".equals(result.group(2))) {
            throw new IllegalStateException("the stranger could not send: " + output);
        }
        return new Strange(Long.parseLong(result.group(1)), Long.parseLong(result.group(3)));
    }

    /**
     * @return what the command printed
     * @throws IllegalStateException if it failed
     */
    private static String exec(GenericContainer<?> container, String... command) {
        try {
            ExecResult result = container.execInContainer(command);
            if (result.getExitCode() != 0) {
                throw new IllegalStateException(command[0] + " failed with "
                        + result.getExitCode() + ": " + result.getStdout() + result.getStderr());
            }
            return result.getStdout();
        } catch (IOException e) {
            throw new IllegalStateException(command[0] + " failed", e);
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
