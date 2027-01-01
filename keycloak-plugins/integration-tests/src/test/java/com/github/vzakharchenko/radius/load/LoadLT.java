package com.github.vzakharchenko.radius.load;

import com.github.vzakharchenko.radius.it.support.LogSecrets;
import com.github.vzakharchenko.radius.load.support.LoadDriver;
import com.github.vzakharchenko.radius.load.support.LoadDriver.Device;
import com.github.vzakharchenko.radius.load.support.LoadDriver.Outcome;
import com.github.vzakharchenko.radius.load.support.LoadDriver.Plan;
import com.github.vzakharchenko.radius.load.support.LoadEnvironment;
import com.github.vzakharchenko.radius.load.support.LoadRealm;
import com.github.vzakharchenko.radius.load.support.MetricsSnapshot;
import org.testng.annotations.AfterSuite;
import org.testng.annotations.BeforeSuite;
import org.testng.annotations.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

/**
 * The plugin under load, in Keycloak as it runs in production (see {@link LoadEnvironment}).
 * Run with {@code -Pload}; needs Docker.
 *
 * <p>The tests judge behaviour, not speed: every reply must be right, and a server that gets
 * more than it can handle must drop requests, stay reachable and recover. That holds on any
 * machine, so these tests can run in CI. The numbers they measure are in
 * {@code target/load-report.json}; they only mean something on hardware that is named.
 *
 * <p>Sizes come from system properties, so the same tests serve a short run in CI and a long
 * one on a machine of your own: {@code load.users}, {@code load.keycloak.cpus},
 * {@code load.keycloak.memoryMb}, {@code load.steady.devices}, {@code load.steady.seconds},
 * {@code load.steady.pauseMillis}, {@code load.overload.devices},
 * {@code load.overload.seconds} and {@code load.recovery.seconds}.
 */
public class LoadLT {

    private static final String RESPONSES = "keycloak_radius_responses_total";
    private static final String ACCEPT = "type=\"access_accept\"";
    private static final String REJECT = "type=\"access_reject\"";
    private static final String DROPPED = "keycloak_radius_requests_dropped_total";
    private static final String UNANSWERED = "keycloak_radius_requests_unanswered_total";
    private static final String REFUSED = "keycloak_radius_packets_refused_total";
    private static final String HANDLED = "keycloak_radius_requests_handling_seconds_count";
    private static final String WAITED = "keycloak_radius_requests_wait_seconds_count";
    private static final String WAITING = "keycloak_radius_requests_waiting";
    private static final String BUSY = "keycloak_radius_handlers_busy";
    /** One device in this many plays an intruder: a user of the realm with a wrong password. */
    private static final int INTRUDER_EVERY = 6;
    private static final Duration PROBE_TIMEOUT = Duration.ofSeconds(5);
    private static final Pattern RADCLIENT_ACCEPTED = Pattern.compile("Accepted\\s*:\\s*(\\d+)");
    private static final Pattern RADCLIENT_REJECTED = Pattern.compile("Rejected\\s*:\\s*(\\d+)");
    private static final Pattern RADCLIENT_LOST = Pattern.compile("Lost\\s*:\\s*(\\d+)");

    @BeforeSuite(alwaysRun = true)
    public void startEnvironment() {
        LoadEnvironment.get();
    }

    @AfterSuite(alwaysRun = true)
    public void stopEnvironment() {
        LoadEnvironment.shutdown();
    }

    private static LoadEnvironment env() {
        return LoadEnvironment.get();
    }

    /**
     * Devices with users of the realm. Every {@value #INTRUDER_EVERY}th plays an intruder: it
     * sends a wrong password, for a user that no other device logs in.
     */
    private static List<Device> devices(int count) {
        LogSecrets.sent("wrong password sent by the intruders", LoadRealm.WRONG_PASSWORD);
        int right = LoadRealm.rightUsers(env().users());
        int intruders = LoadRealm.intruderUsers(env().users());
        List<Device> devices = new ArrayList<>(count);
        for (int number = 0; number < count; number++) {
            boolean intruder = number % INTRUDER_EVERY == INTRUDER_EVERY - 1;
            devices.add(intruder
                    ? new Device(LoadRealm.user(right + number % intruders),
                    LoadRealm.WRONG_PASSWORD, false)
                    : new Device(LoadRealm.user(number % right), LoadRealm.PASSWORD, true));
        }
        return devices;
    }

    private static double delta(MetricsSnapshot before, MetricsSnapshot after, String name,
                                String... labels) {
        return after.sum(name, labels) - before.sum(name, labels);
    }

    /**
     * A load the server can carry: every login gets the right, authentic reply, nothing is
     * dropped, and the meters of the plugin count what the devices saw.
     */
    @Test(priority = 1)
    public void steadyLoadIsAnsweredCompletelyAndCorrectly() {
        Plan plan = new Plan(devices(Integer.getInteger("load.steady.devices", 24)),
                Duration.ofSeconds(Integer.getInteger("load.steady.seconds", 30)),
                Duration.ofMillis(Integer.getInteger("load.steady.pauseMillis", 250)),
                Duration.ofSeconds(3), 3);
        MetricsSnapshot before = env().metrics();
        Outcome outcome = env().driver().run(plan);
        MetricsSnapshot after = env().metrics();

        Map<String, Object> numbers = outcome.numbers();
        numbers.put("devices", plan.devices().size());
        numbers.put("dropped", delta(before, after, DROPPED));
        env().report("steady", numbers);

        assertEquals(outcome.failures(), List.of(), "faults of the driver");
        assertEquals(outcome.wrongAccepted(), 0, "wrong passwords that were accepted");
        assertEquals(outcome.rightRejected(), 0, "right passwords that were rejected");
        assertEquals(outcome.notAuthentic(), 0, "replies that are not authentic");
        assertEquals(outcome.unanswered(), 0, "logins without a reply; " + numbers);
        assertTrue(outcome.rightAccepted() > 0 && outcome.wrongRejected() > 0,
                "the run accepted and rejected nothing: " + numbers);

        counted(delta(before, after, RESPONSES, ACCEPT), outcome.rightAccepted(), outcome,
                "Access-Accepts counted by the plugin");
        counted(delta(before, after, RESPONSES, REJECT), outcome.wrongRejected(), outcome,
                "Access-Rejects counted by the plugin");
        counted(delta(before, after, HANDLED), outcome.answered(), outcome,
                "requests a handler worked on");
        counted(delta(before, after, WAITED), outcome.answered(), outcome,
                "requests that got a handler");
        assertEquals(delta(before, after, DROPPED), 0.0, 0.0, "requests dropped");
        assertEquals(delta(before, after, UNANSWERED), 0.0, 0.0, "requests without a reply");
        assertEquals(delta(before, after, REFUSED), 0.0, 0.0, "packets refused");
        assertTrue(after.has(WAITING) && after.has(BUSY),
                "the queue and the handlers are on the metrics endpoint");
    }

    /**
     * The plugin counted what the devices saw. A request that a device sent again because the
     * reply was slow may have been counted twice by the server, and once by the device.
     */
    private static void counted(double byThePlugin, long byTheDevices, Outcome outcome,
                                String what) {
        assertTrue(byThePlugin >= byTheDevices && byThePlugin <= byTheDevices + outcome.resent(),
                what + ": " + byThePlugin + ", the devices saw " + byTheDevices + " and sent "
                        + outcome.resent() + " requests again");
    }

    /**
     * The same answers from another RADIUS implementation, on the Docker network: FreeRADIUS'
     * radclient logs every user in once, a few of them with a wrong password.
     */
    @Test(priority = 2)
    public void radclientGetsTheSameAnswers() {
        int rightUsers = LoadRealm.rightUsers(env().users());
        int right = Math.min(rightUsers, Integer.getInteger("load.radclient.logins", 100));
        int wrong = Math.min(LoadRealm.intruderUsers(env().users()), right / INTRUDER_EVERY + 1);
        int logins = right + wrong;
        List<String> requests = new ArrayList<>(logins);
        for (int number = 0; number < right; number++) {
            requests.add(radclientLogin(LoadRealm.user(number), LoadRealm.PASSWORD));
        }
        for (int number = 0; number < wrong; number++) {
            requests.add(radclientLogin(LoadRealm.user(rightUsers + number),
                    LoadRealm.WRONG_PASSWORD));
        }
        String output = env().radclient(requests, 20);
        String summary = output.substring(Math.max(0, output.lastIndexOf("Packet summary")));

        Map<String, Object> numbers = new LinkedHashMap<>();
        numbers.put("logins", logins);
        numbers.put("accepted", number(RADCLIENT_ACCEPTED, summary));
        numbers.put("rejected", number(RADCLIENT_REJECTED, summary));
        numbers.put("lost", number(RADCLIENT_LOST, summary));
        env().report("radclient", numbers);

        String tail = output.substring(Math.max(0, output.length() - 1500));
        assertEquals(number(RADCLIENT_ACCEPTED, summary), right, tail);
        assertEquals(number(RADCLIENT_REJECTED, summary), wrong, tail);
        assertEquals(number(RADCLIENT_LOST, summary), 0, tail);
    }

    private static String radclientLogin(String user, String password) {
        LogSecrets.sent("password sent by radclient", password);
        return "User-Name = \"" + user + "\"\nUser-Password = \"" + password + "\"";
    }

    private static int number(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? Integer.parseInt(matcher.group(1)) : -1;
    }

    /**
     * More than the server can handle: it drops requests instead of taking them all on, no
     * wrong password gets in, Keycloak itself stays reachable, and when the flood stops the
     * queue is empty again and a login is answered as before.
     */
    @Test(priority = 3)
    public void overloadIsShedAndTheServerRecovers() throws InterruptedException {
        int handlers = Math.max(8, env().cpus() * 4);
        int devices = Integer.getInteger("load.overload.devices", handlers * 33 * 4);
        Plan plan = new Plan(devices(devices),
                Duration.ofSeconds(Integer.getInteger("load.overload.seconds", 30)),
                Duration.ZERO, Duration.ofSeconds(2), 1);
        MetricsSnapshot before = env().metrics();
        Probe probe = new Probe();
        Thread probing = Thread.ofPlatform().name("load-probe").start(probe);
        Outcome outcome;
        try {
            outcome = env().driver().run(plan);
        } finally {
            probe.stop.set(true);
            probing.join(TimeUnit.SECONDS.toMillis(30));
        }
        MetricsSnapshot after = env().metrics();
        double recoverySeconds = secondsUntilRecovered();

        Map<String, Object> numbers = outcome.numbers();
        numbers.put("devices", devices);
        numbers.put("droppedQueueFull", delta(before, after, DROPPED, "reason=\"queue_full\""));
        numbers.put("droppedWaitedTooLong",
                delta(before, after, DROPPED, "reason=\"waited_too_long\""));
        numbers.put("keycloakProbes", probe.probes);
        numbers.put("keycloakProbeFailures", probe.failures.size());
        numbers.put("keycloakProbeSlowestMillis", probe.slowestMillis);
        numbers.put("recoverySeconds", recoverySeconds);
        env().report("overload", numbers);

        assertEquals(outcome.failures(), List.of(), "faults of the driver");
        assertTrue(delta(before, after, DROPPED) > 0, "the server was not saturated, so this "
                + "run shows nothing; raise load.overload.devices. " + numbers);
        assertEquals(outcome.wrongAccepted(), 0, "wrong passwords that were accepted");
        assertEquals(outcome.notAuthentic(), 0, "replies that are not authentic");
        assertEquals(outcome.rightRejected(), 0, "right passwords that were rejected");
        assertTrue(outcome.rightAccepted() > 0, "no login was answered at all: " + numbers);
        assertEquals(probe.failures, List.of(), "Keycloak did not answer within "
                + PROBE_TIMEOUT.toSeconds() + " seconds during the flood");
        assertTrue(recoverySeconds >= 0, "the server did not recover within "
                + Integer.getInteger("load.recovery.seconds", 30) + " seconds: " + numbers);
    }

    /** Asks Keycloak itself for a page and for its readiness, once a second. */
    private static final class Probe implements Runnable {
        private final AtomicBoolean stop = new AtomicBoolean();
        private final List<String> failures = new ArrayList<>();
        private int probes;
        private long slowestMillis;

        @Override
        public void run() {
            while (!stop.get()) {
                for (String url : List.of(env().realmUrl(), env().readyUrl())) {
                    long started = System.nanoTime();
                    try {
                        int status = env().get(url, PROBE_TIMEOUT).statusCode();
                        if (status != 200) {
                            failures.add(url + " answered " + status);
                        }
                    } catch (IllegalStateException e) {
                        failures.add(e.getMessage());
                    }
                    probes++;
                    slowestMillis = Math.max(slowestMillis,
                            TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
                }
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    /**
     * @return the seconds until the queue was empty, no handler was busy and one login was
     * accepted within its first timeout; -1 if that did not happen in time
     */
    private static double secondsUntilRecovered() throws InterruptedException {
        long started = System.nanoTime();
        long end = started + TimeUnit.SECONDS.toNanos(
                Integer.getInteger("load.recovery.seconds", 30));
        Plan oneLogin = new Plan(List.of(new Device(LoadRealm.user(0), LoadRealm.PASSWORD, true)),
                Duration.ofMillis(1), Duration.ofMillis(1), Duration.ofSeconds(3), 1);
        while (System.nanoTime() < end) {
            MetricsSnapshot now = env().metrics();
            if (now.sum(WAITING) == 0 && now.sum(BUSY) == 0
                    && env().driver().run(oneLogin).rightAccepted() >= 1) {
                return Math.round((System.nanoTime() - started) / 1e8) / 10.0;
            }
            Thread.sleep(500);
        }
        return -1;
    }
}
