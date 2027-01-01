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
        private final LongAdder repeated = new LongAdder();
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

        /**
         * Replies that fit no request of the device: the authenticator or Message-Authenticator
         * is wrong, or it is a second, different reply to a request that was answered.
         */
        public long notAuthentic() {
            return notAuthentic.sum();
        }

        /** Replies to a login the device had given up: work nobody waited for. */
        public long late() {
            return late.sum();
        }

        /**
         * Replies a device got a second time, byte for byte: it had sent the request again
         * while the first reply was on its way, and the server answered the copy from its
         * cache.
         */
        public long repeated() {
            return repeated.sum();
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
            numbers.put("repeatedReplies", repeated());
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

    /** Requests a device is done with, kept to recognise a reply that still comes for one. */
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
        Deque<Done> done = new ArrayDeque<>();
        try (DatagramSocket socket = new DatagramSocket()) {
            // at least one login, however short the plan
            do {
                login(socket, device, plan, done, outcome);
                Thread.sleep(plan.pause());
            } while (System.nanoTime() < end);
        } catch (IOException | RuntimeException e) {
            outcome.failures.add(device.user() + ": " + e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void login(DatagramSocket socket, Device device, Plan plan, Deque<Done> done,
                       Outcome outcome) throws IOException {
        RadiusTestPacket request = codec.papRequest(device.user(), device.password());
        byte[] wire = codec.encodeAccessRequest(request, MessageAuth.VALID);
        long started = System.nanoTime();
        Received received = null;
        int attempt = 0;
        while (attempt < plan.attempts() && received == null) {
            if (attempt > 0) {
                outcome.resent.increment();
            }
            socket.send(new DatagramPacket(wire, wire.length, server));
            received = receive(socket, request, plan.timeout(), done, outcome);
            attempt++;
        }
        long nanos = System.nanoTime() - started;
        done.addLast(new Done(request.authenticator(),
                received == null ? null : received.datagram()));
        if (done.size() > REMEMBERED) {
            done.removeFirst();
        }
        if (received == null) {
            outcome.unanswered.increment();
            return;
        }
        outcome.latencies.add(nanos);
        outcome.byAttempt[Math.min(attempt, MOST_ATTEMPTS) - 1].increment();
        count(device, received.reply(), outcome);
    }

    /** @return the authentic reply to the request, or null if none came in time */
    private Received receive(DatagramSocket socket, RadiusTestPacket request,
                             Duration timeout, Deque<Done> done, Outcome outcome)
            throws IOException {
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
                return new Received(reply, datagram);
            }
            stray(datagram, done, outcome);
        }
    }

    /**
     * Counts a reply that is not the reply to the request the device waits for: the late
     * reply to a request it gave up, the reply it already has to a request it sent twice, or
     * one that fits nothing.
     */
    private void stray(byte[] datagram, Deque<Done> done, Outcome outcome) {
        for (Done earlier : done) {
            if (authentic(datagram, earlier.authenticator()) == null) {
                continue;
            }
            if (earlier.reply() == null) {
                outcome.late.increment();
                return;
            }
            if (Arrays.equals(earlier.reply(), datagram)) {
                outcome.repeated.increment();
                return;
            }
        }
        outcome.notAuthentic.increment();
    }

    /** A request a device is done with: given up, or answered with that datagram. */
    private record Done(byte[] authenticator, byte[] reply) {
    }

    private record Received(Reply reply, byte[] datagram) {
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
