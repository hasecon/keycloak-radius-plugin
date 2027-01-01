package com.github.vzakharchenko.radius.load;

import com.github.vzakharchenko.radius.load.support.LoadDriver.Outcome;
import com.github.vzakharchenko.radius.load.support.LoadDriver.Plan;
import com.github.vzakharchenko.radius.load.support.LoadEnvironment;
import com.github.vzakharchenko.radius.load.support.MetricsSnapshot;
import com.github.vzakharchenko.radius.load.support.ServerWatch;
import org.testng.annotations.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static com.github.vzakharchenko.radius.load.support.Meters.DROPPED;
import static com.github.vzakharchenko.radius.load.support.Meters.HANDLED;
import static com.github.vzakharchenko.radius.load.support.Meters.QUEUE_FULL;
import static com.github.vzakharchenko.radius.load.support.Meters.WAITED;
import static com.github.vzakharchenko.radius.load.support.Meters.WAITED_SECONDS;
import static com.github.vzakharchenko.radius.load.support.Meters.WAITED_TOO_LONG;
import static com.github.vzakharchenko.radius.load.support.Meters.delta;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

/**
 * More than the server can handle, from devices that behave as devices do: they wait a few
 * seconds for a reply and send the request again, three times in all. Run with
 * {@code -Pweekly}; needs Docker (see {@link LoadEnvironment}).
 *
 * <p>The overload scenario of {@link LoadLT} plays devices that give up after two seconds, and
 * there most of the work of the server was for nobody: the reply came when the device had
 * stopped waiting. This run measures how much of the work reaches a device that still waits,
 * with the queue and the longest wait as they are. It is a measurement: what it must hold is
 * the behaviour of the overload scenario, and its numbers are in
 * {@code target/load-report.json} for whoever weighs the length of the queue.
 *
 * <p>Sizes: {@code load.overload.devices}, {@code load.retransmit.seconds} and
 * {@code load.recovery.seconds}.
 */
public class RetransmitWT extends LoadTestBase {

    private static final int ATTEMPTS = 3;

    @Test(priority = 1)
    public void overloadFromDevicesThatWaitThreeSeconds() throws InterruptedException {
        overload(3);
    }

    @Test(priority = 2)
    public void overloadFromDevicesThatWaitFiveSeconds() throws InterruptedException {
        overload(5);
    }

    private static void overload(int timeoutSeconds) throws InterruptedException {
        int handlers = Math.max(8, env().cpus() * 4);
        int devices = Integer.getInteger("load.overload.devices", handlers * 33 * 4);
        Plan plan = new Plan(devices(devices),
                Duration.ofSeconds(Integer.getInteger("load.retransmit.seconds", 60)),
                Duration.ZERO, Duration.ofSeconds(timeoutSeconds), ATTEMPTS);
        MetricsSnapshot before = env().metrics();
        ServerWatch watch = ServerWatch.start(env());
        Outcome outcome;
        try {
            outcome = env().driver().run(plan);
        } finally {
            watch.close();
        }
        MetricsSnapshot after = env().metrics();
        int recoveryLimit = Integer.getInteger("load.recovery.seconds", 30);
        double recoverySeconds = env().secondsUntilRecovered(recoveryLimit);

        double handled = delta(before, after, HANDLED);
        double gotAHandler = delta(before, after, WAITED);
        Map<String, Object> numbers = outcome.numbers();
        numbers.put("devices", devices);
        numbers.put("timeoutSeconds", timeoutSeconds);
        numbers.put("attempts", ATTEMPTS);
        numbers.put("answeredOnAttempt1", outcome.answeredOnAttempt(1));
        numbers.put("handledByTheServer", handled);
        // the part of the work whose reply reached a device that still waited for it
        numbers.put("workThatReachedADevicePercent",
                handled == 0 ? 0 : Math.round(1000.0 * outcome.answered() / handled) / 10.0);
        numbers.put("meanWaitForAHandlerMillis", gotAHandler == 0 ? 0
                : Math.round(1000 * delta(before, after, WAITED_SECONDS) / gotAHandler));
        numbers.put("longestQueue", watch.mostWaiting());
        numbers.put("droppedQueueFull", delta(before, after, DROPPED, QUEUE_FULL));
        numbers.put("droppedWaitedTooLong", delta(before, after, DROPPED, WAITED_TOO_LONG));
        numbers.put("keycloakProbes", watch.rounds());
        numbers.put("keycloakProbeFailures", watch.failures().size());
        numbers.put("keycloakProbeSlowestMillis", watch.slowestMillis());
        numbers.put("recoverySeconds", recoverySeconds);
        env().report("overloadRetransmit" + timeoutSeconds + "s", numbers);

        assertEquals(outcome.failures(), List.of(), "faults of the driver");
        assertTrue(delta(before, after, DROPPED) > 0, "the server was not saturated, so this "
                + "run shows nothing; raise load.overload.devices. " + numbers);
        assertEquals(outcome.wrongAccepted(), 0, "wrong passwords that were accepted");
        assertEquals(outcome.notAuthentic(), 0, "replies that are not authentic");
        assertEquals(outcome.rightRejected(), 0, "right passwords that were rejected");
        assertTrue(outcome.rightAccepted() > 0, "no login was answered at all: " + numbers);
        assertEquals(watch.failures(), List.of(), "Keycloak did not answer within "
                + ServerWatch.TIMEOUT.toSeconds() + " seconds during the flood");
        assertTrue(recoverySeconds >= 0, "the server did not recover within " + recoveryLimit
                + " seconds: " + numbers);
    }
}
