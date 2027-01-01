package com.github.vzakharchenko.radius.it.support;

import com.github.dockerjava.api.model.ExposedPort;
import com.github.dockerjava.api.model.Ports;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/**
 * The official Keycloak image with the plugin JARs of this build installed, the test realm
 * imported and the RADIUS UDP ports published.
 */
public final class KeycloakRadiusContainer extends GenericContainer<KeycloakRadiusContainer> {

    public static final int HTTP_PORT = 8080;
    public static final int AUTH_PORT = 1812;
    public static final int ACCOUNTING_PORT = 1813;
    public static final int RADSEC_PORT = 2083;
    public static final String ADMIN_USER = "it-admin";
    public static final String ADMIN_PASSWORD = "it-admin-Password-1";
    public static final String NETWORK_ALIAS = "keycloak";

    /**
     * Everything the plugin and its RADIUS library can log. An operator who looks for a
     * fault switches this on, so this is the log that must hold no password, secret or packet;
     * {@link ContainerLogCheck} reads it after the run.
     */
    public static final String LOG_LEVEL = "INFO,com.github.vzakharchenko:TRACE,"
            + "ru.softlinebpo:TRACE,org.tinyradius:TRACE";

    private static final String KC_HOME = "/opt/keycloak";
    private static final String CONFIG_DIR = KC_HOME + "/radius-config";
    private static final String IMPORT_DIR = KC_HOME + "/data/import/";

    /**
     * Keycloak in development mode with the realms of the integration tests.
     *
     * @param radiusConfig the content of radius.config
     */
    public KeycloakRadiusContainer(String image, Path providersDir, String radiusConfig) {
        this(image, providersDir, radiusConfig,
                List.of("realm-radius-it.json", "realm-radius-it-2.json"));
    }

    /**
     * @param radiusConfig   the content of radius.config
     * @param realmResources the realm files on the classpath to import at the start
     */
    public KeycloakRadiusContainer(String image, Path providersDir, String radiusConfig,
                                   List<String> realmResources) {
        super(DockerImageName.parse(image));
        withExposedPorts(HTTP_PORT, RADSEC_PORT);
        withNetworkAliases(NETWORK_ALIAS);
        withEnv("KC_BOOTSTRAP_ADMIN_USERNAME", ADMIN_USER);
        withEnv("KC_BOOTSTRAP_ADMIN_PASSWORD", ADMIN_PASSWORD);
        withEnv("RADIUS_CONFIG_PATH", CONFIG_DIR);
        withEnv("KC_LOG_LEVEL", LOG_LEVEL);
        withCopyToContainer(Transferable.of(radiusConfig), CONFIG_DIR + "/radius.config");
        for (String file : new String[]{"ca.pem", "server.pem", "server.key"}) {
            withCopyFileToContainer(MountableFile.forClasspathResource("radsec/" + file, 0644),
                    CONFIG_DIR + "/radsec/" + file);
        }
        for (String realm : realmResources) {
            withCopyFileToContainer(MountableFile.forClasspathResource(realm),
                    IMPORT_DIR + realm);
        }
        providerJars(providersDir).forEach(jar -> withCopyFileToContainer(
                MountableFile.forHostPath(jar), KC_HOME + "/providers/" + jar.getFileName()));
        withCommand("start-dev", "--import-realm");
        withCreateContainerCmdModifier(cmd -> {
            List<ExposedPort> exposed = new ArrayList<>();
            if (cmd.getExposedPorts() != null) {
                exposed.addAll(Arrays.asList(cmd.getExposedPorts()));
            }
            Ports bindings = cmd.getHostConfig().getPortBindings() == null
                    ? new Ports() : cmd.getHostConfig().getPortBindings();
            for (int port : new int[]{AUTH_PORT, ACCOUNTING_PORT}) {
                exposed.add(ExposedPort.udp(port));
                bindings.bind(ExposedPort.udp(port), Ports.Binding.empty());
            }
            cmd.withExposedPorts(exposed);
            cmd.getHostConfig().withPortBindings(bindings);
        });
        waitingFor(Wait.forLogMessage(".*Listening on:.*", 1)
                .withStartupTimeout(Duration.ofMinutes(5)));
    }

    private static List<Path> providerJars(Path providersDir) {
        try (Stream<Path> files = Files.list(providersDir)) {
            List<Path> jars = files.filter(p -> p.getFileName().toString().endsWith(".jar"))
                    .sorted().toList();
            if (jars.isEmpty()) {
                throw new IllegalStateException("no plugin JARs in " + providersDir);
            }
            return jars;
        } catch (IOException e) {
            throw new UncheckedIOException("cannot list " + providersDir
                    + " (run the build up to pre-integration-test first)", e);
        }
    }

    /** Imports a realm that the test run wrote itself. */
    public KeycloakRadiusContainer withRealm(String fileName, String json) {
        return withCopyToContainer(Transferable.of(json), IMPORT_DIR + fileName);
    }

    /** Host port that Docker mapped to the given UDP port of the container. */
    public int mappedUdpPort(int containerPort) {
        Ports.Binding[] bindings = getContainerInfo().getNetworkSettings().getPorts()
                .getBindings().get(ExposedPort.udp(containerPort));
        if (bindings == null || bindings.length == 0) {
            throw new IllegalStateException("UDP port " + containerPort + " is not published");
        }
        return Integer.parseInt(bindings[0].getHostPortSpec());
    }

    public String baseUrl() {
        return "http://" + getHost() + ":" + getMappedPort(HTTP_PORT);
    }
}
