package com.github.vzakharchenko.radius.load.support;

import com.github.vzakharchenko.radius.it.support.RadiusTestClient;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.MessageAuth;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.Reply;
import com.github.vzakharchenko.radius.it.support.RadiusTestPacket;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.LongAdder;

/**
 * Plays network devices that log users in over RADIUS, each from a socket of its own as a real
 * device does. A device sends a request, waits for the reply, sends the same bytes again when
 * none comes, and starts the next login after a pause. Every reply is checked: it must be
 * authentic, and it must be the right one for the password that was sent.
 */
public final class LoadDriver {

    /**
     * @param accepted true if the password is right, so that only Access-Accept is correct
     */
    public record Device(String user, String password, boolean accepted) {
    }

    /**
     * @param pause    between the end of one login of a device and its next
     * @param timeout  how long a device waits for a reply before it sends the request again
     * @param attempts how often a device sends one request at most
     */
    public record Plan(List<Device> devices, Duration duration, Duration pause,
                       Duration timeout, int attempts) {
    }

    /** What the devices saw. Counted by many threads. */
    public static final class Outcome {
        private final LongAdder rightAccepted = new LongAdder();
        private final LongAdder rightRejected = new LongAdder();
        private final LongAdder wrongAccepted = new LongAdder();
        private final LongAdder wrongRejected = new LongAdder();
        private final LongAdder unanswered = new LongAdder();
        private final LongAdder notAuthentic = new LongAdder();
        private final LongAdder late = new LongAdder();
        private final LongAdder resent = new LongAdder();
        private final LongAdder[] byAttempt = new LongAdder[MOST_ATTEMPTS];
        private final Queue<Long> latencies = new ConcurrentLinkedQueue<>();
        private final Queue<String> failures = new ConcurrentLinkedQueue<>();
        private long nanos;

        private Outcome() {
            Arrays.setAll(byAttempt, attempt -> new LongAdder());
        }

        /** Logins with the right password that got Access-Accept. */
        public long rightAccepted() {
            return rightAccepted.sum();
        }

        /** Logins with the right password that got Access-Reject: a user who is locked out. */
        public long rightRejected() {
            return rightRejected.sum();
        }

        /** Logins with a wrong password that got Access-Accept. One is one too many. */
        public long wrongAccepted() {
            return wrongAccepted.sum();
        }

        public long wrongRejected() {
            return wrongRejected.sum();
        }

        /** Logins that got no reply, after every attempt. */
        public long unanswered() {
            return unanswered.sum();
        }

        /** Replies whose authenticator or Message-Authenticator does not fit the request. */
        public long notAuthentic() {
            return notAuthentic.sum();
        }

        /** Replies to a login the device had given up: work nobody waited for. */
        public long late() {
            return late.sum();
        }

        /** Requests that were sent again because no reply came in time. */
        public long resent() {
            return resent.sum();
        }

        public long answered() {
            return rightAccepted() + rightRejected() + wrongAccepted() + wrongRejected();
        }

        /**
         * @param attempt 1 for the first time a request was sent
         * @return the logins whose reply came while the device waited after that attempt
         */
        public long answeredOnAttempt(int attempt) {
            return byAttempt[Math.min(attempt, MOST_ATTEMPTS) - 1].sum();
        }

        /** Sockets that failed and other faults of the driver itself. */
        public List<String> failures() {
            return List.copyOf(failures);
        }

        public double seconds() {
            return nanos / (double) TimeUnit.SECONDS.toNanos(1);
        }

        /**
         * @param share between 0 and 1: 0.95 for the 95th percentile
         * @return that percentile of the time between the first send and the reply, in
         * milliseconds; 0 if nothing was answered
         */
        public double latencyMillis(double share) {
            long[] sorted = latencies.stream().mapToLong(Long::longValue).sorted().toArray();
            if (sorted.length == 0) {
                return 0;
            }
            int index = (int) Math.min(sorted.length - 1L, Math.round(share * sorted.length));
            return sorted[index] / (double) TimeUnit.MILLISECONDS.toNanos(1);
        }

        /** The numbers of the run, for the report. */
        public Map<String, Object> numbers() {
            Map<String, Object> numbers = new LinkedHashMap<>();
            numbers.put("seconds", round(seconds()));
            numbers.put("answered", answered());
            numbers.put("answeredPerSecond", round(answered() / Math.max(seconds(), 0.001)));
            numbers.put("rightPasswordAccepted", rightAccepted());
            numbers.put("rightPasswordRejected", rightRejected());
            numbers.put("wrongPasswordAccepted", wrongAccepted());
            numbers.put("wrongPasswordRejected", wrongRejected());
            for (int attempt = 2; attempt <= MOST_ATTEMPTS; attempt++) {
                if (answeredOnAttempt(attempt) > 0) {
                    numbers.put("answeredOnAttempt" + attempt, answeredOnAttempt(attempt));
                }
            }
            numbers.put("unanswered", unanswered());
            numbers.put("resent", resent());
            numbers.put("lateReplies", late());
            numbers.put("repliesNotAuthentic", notAuthentic());
            numbers.put("latencyMillisP50", round(latencyMillis(0.50)));
            numbers.put("latencyMillisP95", round(latencyMillis(0.95)));
            numbers.put("latencyMillisP99", round(latencyMillis(0.99)));
            numbers.put("latencyMillisMax", round(latencyMillis(1.0)));
            numbers.put("driverFailures", failures.size());
            return numbers;
        }

        private static double round(double value) {
            return Math.round(value * 10) / 10.0;
        }
    }

    /** Requests a device gave up, kept to recognise a reply that still comes for one. */
    private static final int REMEMBERED = 16;
    /** Replies after a later attempt than this are counted with it. */
    private static final int MOST_ATTEMPTS = 8;
    private static final int BUFFER = 4096;

    private final InetSocketAddress server;
    private final RadiusTestClient codec;

    /**
     * @param sharedSecret the secret of the devices
     */
    public LoadDriver(String host, int port, String sharedSecret) {
        this.server = new InetSocketAddress(host, port);
        this.codec = new RadiusTestClient(host, port, sharedSecret);
    }

    /** Runs the devices of the plan for its duration and returns what they saw. */
    public Outcome run(Plan plan) {
        Outcome outcome = new Outcome();
        long started = System.nanoTime();
        long end = started + plan.duration().toNanos();
        try (ExecutorService devices = Executors.newVirtualThreadPerTaskExecutor()) {
            for (Device device : plan.devices()) {
                devices.execute(() -> play(device, plan, end, outcome));
            }
        }
        outcome.nanos = System.nanoTime() - started;
        return outcome;
    }

    private void play(Device device, Plan plan, long end, Outcome outcome) {
        Deque<byte[]> givenUp = new ArrayDeque<>();
        try (DatagramSocket socket = new DatagramSocket()) {
            // at least one login, however short the plan
            do {
                login(socket, device, plan, givenUp, outcome);
                Thread.sleep(plan.pause());
            } while (System.nanoTime() < end);
        } catch (IOException | RuntimeException e) {
            outcome.failures.add(device.user() + ": " + e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void login(DatagramSocket socket, Device device, Plan plan, Deque<byte[]> givenUp,
                       Outcome outcome) throws IOException {
        RadiusTestPacket request = codec.papRequest(device.user(), device.password());
        byte[] wire = codec.encodeAccessRequest(request, MessageAuth.VALID);
        long started = System.nanoTime();
        Reply reply = null;
        int attempt = 0;
        while (attempt < plan.attempts() && reply == null) {
            if (attempt > 0) {
                outcome.resent.increment();
            }
            socket.send(new DatagramPacket(wire, wire.length, server));
            reply = receive(socket, request, plan.timeout(), givenUp, outcome);
            attempt++;
        }
        if (reply == null) {
            outcome.unanswered.increment();
            givenUp.addLast(request.authenticator());
            if (givenUp.size() > REMEMBERED) {
                givenUp.removeFirst();
            }
            return;
        }
        outcome.latencies.add(System.nanoTime() - started);
        outcome.byAttempt[Math.min(attempt, MOST_ATTEMPTS) - 1].increment();
        count(device, reply, outcome);
    }

    /** @return the authentic reply to the request, or null if none came in time */
    private Reply receive(DatagramSocket socket, RadiusTestPacket request, Duration timeout,
                          Deque<byte[]> givenUp, Outcome outcome) throws IOException {
        long deadline = System.nanoTime() + timeout.toNanos();
        byte[] buffer = new byte[BUFFER];
        while (true) {
            long left = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
            if (left <= 0) {
                return null;
            }
            socket.setSoTimeout((int) left);
            DatagramPacket received = new DatagramPacket(buffer, buffer.length);
            try {
                socket.receive(received);
            } catch (SocketTimeoutException e) {
                return null;
            }
            byte[] datagram = Arrays.copyOf(buffer, received.getLength());
            Reply reply = authentic(datagram, request.authenticator());
            if (reply != null && reply.packet().identifier() == request.identifier()) {
                return reply;
            }
            // not the reply to this request: the late reply to one that was given up, or a fake
            if (givenUp.stream().anyMatch(earlier -> authentic(datagram, earlier) != null)) {
                outcome.late.increment();
            } else {
                outcome.notAuthentic.increment();
            }
        }
    }

    /** @return the reply if it is authentic for a request with that authenticator */
    private Reply authentic(byte[] datagram, byte[] requestAuthenticator) {
        if (datagram.length < RadiusTestPacket.HEADER_LENGTH) {
            return null;
        }
        try {
            Reply reply = codec.verify(datagram, datagram.length, requestAuthenticator);
            // since BlastRADIUS every reply to an Access-Request is signed, so both must fit
            return reply.authenticatorValid()
                    && Boolean.TRUE.equals(reply.messageAuthenticatorValid()) ? reply : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static void count(Device device, Reply reply, Outcome outcome) {
        boolean accept = reply.code() == RadiusTestPacket.ACCESS_ACCEPT;
        if (device.accepted()) {
            (accept ? outcome.rightAccepted : outcome.rightRejected).increment();
        } else {
            (accept ? outcome.wrongAccepted : outcome.wrongRejected).increment();
        }
    }
}
