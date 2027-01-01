package com.github.vzakharchenko.radius.load;

import com.github.vzakharchenko.radius.load.support.LoadDriver.Outcome;
import com.github.vzakharchenko.radius.load.support.LoadDriver.Plan;
import com.github.vzakharchenko.radius.load.support.LoadEnvironment;
import com.github.vzakharchenko.radius.load.support.LoadEnvironment.Vitals;
import com.github.vzakharchenko.radius.load.support.MetricsSnapshot;
import com.github.vzakharchenko.radius.load.support.ServerWatch;
import org.testng.annotations.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.github.vzakharchenko.radius.load.support.Meters.DROPPED;
import static com.github.vzakharchenko.radius.load.support.Meters.REFUSED;
import static com.github.vzakharchenko.radius.load.support.Meters.UNANSWERED;
import static com.github.vzakharchenko.radius.load.support.Meters.WAITED;
import static com.github.vzakharchenko.radius.load.support.Meters.WAITED_SECONDS;
import static com.github.vzakharchenko.radius.load.support.Meters.delta;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

/**
 * A long run under a load the server can carry, to find what a short run cannot: memory,
 * threads or files that are never given back, a queue that creeps up, replies that get slower
 * as the hours pass. Run with {@code -Pweekly}; needs Docker (see {@link LoadEnvironment}).
 *
 * <p>The run is cut into parts. During a part the devices log users in, as in the steady
 * scenario of {@link LoadLT}. Between two parts nothing is sent, the Java machine of Keycloak
 * collects its garbage, and what it still holds is measured. So the run ends with a series of
 * measurements, and it is the series that is judged: the last part against the first, never a
 * number against a limit that only holds on one machine.
 *
 * <p>Sizes: {@code load.soak.minutes}, {@code load.soak.parts},
 * {@code load.soak.warmupSeconds}, {@code load.soak.devices}, {@code load.soak.pauseMillis},
 * {@code load.soak.heapGrowthMb} and {@code load.soak.slowdown}.
 */
public class SoakWT extends LoadTestBase {

    private static final int MINUTES = Integer.getInteger("load.soak.minutes", 60);
    private static final int PARTS = Math.max(3, Integer.getInteger("load.soak.parts", 12));
    /** Before the first measurement: caches fill and the Java machine compiles. */
    private static final int WARMUP_SECONDS = Integer.getInteger("load.soak.warmupSeconds", 120);
    private static final int DEVICES = Integer.getInteger("load.soak.devices", 16);
    private static final int PAUSE_MILLIS = Integer.getInteger("load.soak.pauseMillis", 250);
    /** What the heap may hold more at the end than after the warm-up, after a collection. */
    private static final int HEAP_GROWTH_MB = Integer.getInteger("load.soak.heapGrowthMb", 64);
    /** How many times slower the last third of the run may be than the first. */
    private static final int SLOWDOWN = Integer.getInteger("load.soak.slowdown", 3);
    /** Under this a reply is quick, however it compares. */
    private static final double QUICK_MILLIS = 100;
    private static final int MORE_THREADS = 32;
    private static final int MORE_FILES = 64;
    private static final long MEBIBYTE = 1024L * 1024L;

    /** One part of the run: what the devices saw, and what the server held afterwards. */
    private record Part(Outcome devices, ServerWatch watch, double dropped, double unanswered,
                        double refused, double meanWaitMillis, Vitals vitals) {

        Map<String, Object> numbers(double minute) {
            Map<String, Object> numbers = new LinkedHashMap<>();
            numbers.put("untilMinute", minute);
            numbers.put("answered", devices.answered());
            numbers.put("answeredPerSecond",
                    Math.round(10 * devices.answered() / Math.max(devices.seconds(), 0.001))
                            / 10.0);
            numbers.put("unanswered", devices.unanswered());
            numbers.put("resent", devices.resent());
            numbers.put("latencyMillisP50", round(devices.latencyMillis(0.50)));
            numbers.put("latencyMillisP95", round(devices.latencyMillis(0.95)));
            numbers.put("latencyMillisP99", round(devices.latencyMillis(0.99)));
            numbers.put("longestQueue", watch.mostWaiting());
            numbers.put("meanWaitForAHandlerMillis", round(meanWaitMillis));
            numbers.put("keycloakProbeSlowestMillis", watch.slowestMillis());
            numbers.putAll(vitals.numbers());
            return numbers;
        }
    }

    private static double round(double value) {
        return Math.round(value * 10) / 10.0;
    }

    private static Plan plan(int seconds) {
        return new Plan(devices(DEVICES), Duration.ofSeconds(seconds),
                Duration.ofMillis(PAUSE_MILLIS), Duration.ofSeconds(3), 3);
    }

    @Test
    public void aLongRunLeavesTheServerAsItWas() throws InterruptedException {
        int partSeconds = Math.max(10, MINUTES * 60 / PARTS);
        Outcome warmup = env().driver().run(plan(WARMUP_SECONDS));
        assertTrue(warmup.rightAccepted() > 0 && warmup.unanswered() == 0,
                "the server does not carry this load to begin with: " + warmup.numbers());
        Vitals start = env().vitals();

        List<Part> parts = new ArrayList<>(PARTS);
        List<String> faults = new ArrayList<>();
        for (int number = 1; number <= PARTS && faults.isEmpty(); number++) {
            Part part = part(partSeconds);
            parts.add(part);
            faults.addAll(faults(part, "part " + number));
        }
        double recoverySeconds = env().secondsUntilRecovered(
                Integer.getInteger("load.recovery.seconds", 30));
        Vitals end = parts.get(parts.size() - 1).vitals();
        double slowdown = slowdown(parts);

        Map<String, Object> numbers = new LinkedHashMap<>();
        numbers.put("minutes", MINUTES);
        numbers.put("devices", DEVICES);
        numbers.put("logins", parts.stream().mapToLong(part -> part.devices().answered()).sum());
        numbers.put("heapGrowthMb", Vitals.mebibytes(end.heapAfterGc() - start.heapAfterGc()));
        numbers.put("nettyPinnedGrowthMb",
                Vitals.mebibytes(end.nettyPinned() - start.nettyPinned()));
        numbers.put("nettyUnpooledGrowthMb",
                Vitals.mebibytes(end.nettyUnpooled() - start.nettyUnpooled()));
        numbers.put("threadsAdded", end.threads() - start.threads());
        numbers.put("filesAdded", end.openFiles() - start.openFiles());
        numbers.put("lastThirdSlowerThanFirst", round(slowdown));
        numbers.put("recoverySeconds", recoverySeconds);
        numbers.put("afterWarmup", start.numbers());
        List<Map<String, Object>> series = new ArrayList<>(parts.size());
        for (int number = 0; number < parts.size(); number++) {
            series.add(parts.get(number).numbers(round((number + 1) * partSeconds / 60.0)));
        }
        numbers.put("parts", series);
        env().report("soak", numbers);

        assertEquals(faults, List.of(), "what went wrong during the run");
        assertTrue(end.heapAfterGc() - start.heapAfterGc() <= HEAP_GROWTH_MB * MEBIBYTE,
                "after a collection the heap holds " + numbers.get("heapGrowthMb") + " MiB more "
                        + "than after the warm-up; " + HEAP_GROWTH_MB + " are allowed");
        assertTrue(end.nettyPinned() - start.nettyPinned() <= HEAP_GROWTH_MB * MEBIBYTE,
                "buffers of Netty hold " + numbers.get("nettyPinnedGrowthMb") + " MiB more than "
                        + "after the warm-up, with no device at work");
        assertTrue(end.nettyUnpooled() - start.nettyUnpooled() <= HEAP_GROWTH_MB * MEBIBYTE,
                "Netty counts " + numbers.get("nettyUnpooledGrowthMb") + " MiB more of buffers "
                        + "that were made and never released than after the warm-up");
        assertTrue(end.threads() <= start.threads() + MORE_THREADS, "the run left "
                + numbers.get("threadsAdded") + " threads more than it began with");
        assertTrue(end.openFiles() <= start.openFiles() + MORE_FILES, "the run left "
                + numbers.get("filesAdded") + " open files more than it began with");
        assertTrue(slowdown <= SLOWDOWN, "the last third of the run was " + round(slowdown)
                + " times slower than the first; " + SLOWDOWN + " times is allowed");
        assertTrue(recoverySeconds >= 0, "the handlers were not free after the run");
    }

    private static Part part(int seconds) {
        MetricsSnapshot before = env().metrics();
        ServerWatch watch = ServerWatch.start(env());
        Outcome outcome;
        try {
            outcome = env().driver().run(plan(seconds));
        } finally {
            watch.close();
        }
        MetricsSnapshot after = env().metrics();
        double gotAHandler = delta(before, after, WAITED);
        return new Part(outcome, watch, delta(before, after, DROPPED),
                delta(before, after, UNANSWERED), delta(before, after, REFUSED),
                gotAHandler == 0 ? 0
                        : 1000 * delta(before, after, WAITED_SECONDS) / gotAHandler,
                env().vitals());
    }

    /** What must hold in every part of the run, as in the steady scenario. */
    private static List<String> faults(Part part, String when) {
        Outcome devices = part.devices();
        List<String> faults = new ArrayList<>();
        fault(faults, devices.failures().size(), when, "faults of the driver");
        fault(faults, devices.wrongAccepted(), when, "wrong passwords that were accepted");
        fault(faults, devices.rightRejected(), when, "right passwords that were rejected");
        fault(faults, devices.notAuthentic(), when, "replies that are not authentic");
        fault(faults, devices.unanswered(), when, "logins without a reply");
        fault(faults, part.watch().failures().size(), when, "times Keycloak did not answer");
        fault(faults, part.dropped(), when, "requests dropped");
        fault(faults, part.unanswered(), when, "requests a handler ended without a reply");
        fault(faults, part.refused(), when, "packets refused");
        if (devices.answered() == 0) {
            faults.add(when + ": no login was answered");
        }
        // a device waits for its reply, so more requests than devices cannot wait at once
        if (part.watch().mostWaiting() > DEVICES) {
            faults.add(when + ": " + part.watch().mostWaiting() + " requests waited for a "
                    + "handler, from " + DEVICES + " devices");
        }
        return faults;
    }

    private static void fault(List<String> faults, double count, String when, String what) {
        if (count > 0) {
            faults.add(when + ": " + (long) count + " " + what);
        }
    }

    /**
     * @return how many times slower the median reply was in the last third of the parts than
     * in the first third; 1 if both were quick
     */
    private static double slowdown(List<Part> parts) {
        int third = Math.max(1, parts.size() / 3);
        double first = median(parts.subList(0, third));
        double last = median(parts.subList(parts.size() - third, parts.size()));
        return last <= QUICK_MILLIS ? 1 : last / Math.max(first, 1);
    }

    /** @return the median, over the parts, of the median time to a reply */
    private static double median(List<Part> parts) {
        double[] medians = parts.stream()
                .mapToDouble(part -> part.devices().latencyMillis(0.50)).sorted().toArray();
        return medians[medians.length / 2];
    }
}
