package com.github.vzakharchenko.radius.load;

import com.github.vzakharchenko.radius.it.support.KeycloakRadiusContainer;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.MessageAuth;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.Reply;
import com.github.vzakharchenko.radius.it.support.RadiusTestPacket;
import com.github.vzakharchenko.radius.load.support.LoadDriver.Device;
import com.github.vzakharchenko.radius.load.support.LoadDriver.Outcome;
import com.github.vzakharchenko.radius.load.support.LoadDriver.Plan;
import com.github.vzakharchenko.radius.load.support.LoadEnvironment;
import com.github.vzakharchenko.radius.load.support.LoadEnvironment.Strange;
import com.github.vzakharchenko.radius.load.support.LoadEnvironment.Vitals;
import com.github.vzakharchenko.radius.load.support.LoadRealm;
import com.github.vzakharchenko.radius.load.support.MetricsSnapshot;
import com.github.vzakharchenko.radius.load.support.PacketThrower;
import com.github.vzakharchenko.radius.load.support.PacketThrower.Thrown;
import com.github.vzakharchenko.radius.load.support.ServerWatch;
import org.testng.annotations.Test;

import java.net.InetSocketAddress;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.ACCESS_ACCEPT;
import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.ACCESS_REJECT;
import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.USER_NAME;
import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.USER_PASSWORD;
import static com.github.vzakharchenko.radius.load.support.Meters.ACCEPT;
import static com.github.vzakharchenko.radius.load.support.Meters.DROPPED;
import static com.github.vzakharchenko.radius.load.support.Meters.HANDLED;
import static com.github.vzakharchenko.radius.load.support.Meters.REFUSED;
import static com.github.vzakharchenko.radius.load.support.Meters.REJECT;
import static com.github.vzakharchenko.radius.load.support.Meters.RESPONSES;
import static com.github.vzakharchenko.radius.load.support.Meters.UNANSWERED;
import static com.github.vzakharchenko.radius.load.support.Meters.delta;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertTrue;

/**
 * Senders that mean harm, against Keycloak as it runs in production (see
 * {@link LoadEnvironment}). Run with {@code -Pweekly}; needs Docker.
 *
 * <p>Every scenario throws packets at the server that it must not act on, while a few devices
 * go on logging users in. What must hold is behaviour, on any machine: nobody gets in who
 * should not, the other devices get their replies, the packets cost no handler, Keycloak stays
 * reachable, the log is not filled, and afterwards the server holds no more memory or threads
 * than before. The numbers are in {@code target/load-report.json}.
 *
 * <p>Sizes: {@code load.hostile.seconds}, {@code load.hostile.packetsPerSecond},
 * {@code load.hostile.devices} and {@code load.hostile.heapGrowthMb}.
 */
public class HostileWT extends LoadTestBase {

    private static final int SECONDS = Integer.getInteger("load.hostile.seconds", 15);
    private static final int PER_SECOND = Integer.getInteger("load.hostile.packetsPerSecond",
            2000);
    /** Devices that go on logging users in while the packets come. */
    private static final int OTHERS = Integer.getInteger("load.hostile.devices", 8);
    private static final int HEAP_GROWTH_MB = Integer.getInteger("load.hostile.heapGrowthMb",
            64);
    private static final int RECOVERY_SECONDS = Integer.getInteger("load.recovery.seconds", 30);
    private static final int MORE_THREADS = 32;
    /**
     * Lines a flood may add to the log. Refused packets are reported at most 20 times a
     * minute, the rest is counted (DropLog).
     */
    private static final long LOG_LINES = 60;
    /** Ports the packets come from. */
    private static final int SOCKETS = 4;
    /** A flood that reaches the server with fewer of its packets than this shows nothing. */
    private static final double ARRIVED_AT_LEAST = 0.5;
    private static final int GUESSERS = 16;
    /** Guesses that may be checked before the lock holds: the handlers work side by side. */
    private static final int MOST_GUESSES_CHECKED = 100;
    private static final String OTHER_SECRET = "another-shared-secret-9876543210";
    private static final List<String> GUESSES = List.of("guess-Spring-2027-load",
            "guess-Welcome-01-load", "guess-Password-1-load", "guess-Qwerty-123456-load");
    private static final int CHAP_PASSWORD = 3;
    private static final int STATE = 24;
    private static final int VENDOR_SPECIFIC = 26;
    private static final int CHAP_CHALLENGE = 60;
    private static final int EAP_MESSAGE = 79;
    private static final int STATUS_SERVER = 12;
    private static final int LONGEST_PACKET = 4096;
    private static final int LONGEST_VALUE = 253;
    private static final int LONGEST_ATTRIBUTE = LONGEST_VALUE + 2;
    /** Type and length, the vendor, type and length of its attribute, and one byte of it. */
    private static final int SHORTEST_VENDOR_ATTRIBUTE = 9;
    /** The attribute the client adds when it signs the request. */
    private static final int MESSAGE_AUTHENTICATOR_LENGTH = 18;
    /** The enterprise number that RFC 5612 keeps for examples. */
    private static final byte[] EXAMPLE_VENDOR = {0, 0, 0x7d, (byte) 0xd9};
    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * What happened while packets were thrown at the server.
     *
     * @param attack what the attack returns
     * @param others what the devices saw that went on logging users in
     * @param after  the meters when the attack ended
     */
    private record Siege<T>(T attack, Outcome others, ServerWatch watch, MetricsSnapshot before,
                            MetricsSnapshot after, Vitals vitalsBefore, Vitals vitalsAfter,
                            long logLines, double recoverySeconds) {

        double rose(String name, String... labels) {
            return delta(before, after, name, labels);
        }

        Map<String, Object> numbers() {
            Map<String, Object> numbers = new LinkedHashMap<>();
            numbers.put("refused", rose(REFUSED));
            numbers.put("handled", rose(HANDLED));
            numbers.put("logLines", logLines);
            numbers.put("keycloakProbes", watch.rounds());
            numbers.put("keycloakProbeFailures", watch.failures().size());
            numbers.put("keycloakProbeSlowestMillis", watch.slowestMillis());
            numbers.put("mostWaiting", watch.mostWaiting());
            numbers.put("recoverySeconds", recoverySeconds);
            numbers.put("before", vitalsBefore.numbers());
            numbers.put("after", vitalsAfter.numbers());
            numbers.put("otherDevices", others.numbers());
            return numbers;
        }
    }

    private static RadiusTestClient codec() {
        InetSocketAddress server = env().radiusAddress();
        return new RadiusTestClient(server.getHostString(), server.getPort(),
                LoadEnvironment.SHARED_SECRET).timeoutMillis(3000);
    }

    private static PacketThrower thrower() {
        return new PacketThrower(env().radiusAddress());
    }

    /**
     * Runs the attack while other devices log users in, and measures the server before and
     * after.
     */
    private static <T> Siege<T> under(List<Device> others, Callable<T> attack)
            throws Exception {
        Vitals vitalsBefore = env().vitals();
        long linesBefore = env().logLines();
        Plan plan = new Plan(others, Duration.ofSeconds(SECONDS), Duration.ofMillis(250),
                Duration.ofSeconds(3), 3);
        MetricsSnapshot before = env().metrics();
        ServerWatch watch = ServerWatch.start(env());
        T result;
        Outcome outcome;
        try (ExecutorService side = Executors.newSingleThreadExecutor()) {
            Future<Outcome> devices = side.submit(() -> env().driver().run(plan));
            result = attack.call();
            outcome = devices.get();
        } finally {
            watch.close();
        }
        MetricsSnapshot after = env().metrics();
        double recoverySeconds = env().secondsUntilRecovered(RECOVERY_SECONDS);
        return new Siege<>(result, outcome, watch, before, after, vitalsBefore, env().vitals(),
                env().logLines() - linesBefore, recoverySeconds);
    }

    /**
     * What holds after every attack: the other devices were served, the server stayed
     * reachable, and it is afterwards as it was before.
     *
     * @param handledForTheAttack requests of the attack that a handler may have worked on
     * @param logLines            lines the attack may have added to the log, or -1 if every
     *                            request of the attack is an event that Keycloak logs
     */
    private static void unharmed(Siege<?> siege, long handledForTheAttack, long logLines,
                                 Map<String, Object> numbers) {
        Outcome others = siege.others();
        assertEquals(others.failures(), List.of(), "faults of the driver");
        assertEquals(others.wrongAccepted(), 0, "wrong passwords that were accepted");
        assertEquals(others.rightRejected(), 0, "right passwords that were rejected");
        assertEquals(others.notAuthentic(), 0, "replies that are not authentic");
        assertEquals(others.unanswered(), 0, "logins of the other devices without a reply; "
                + numbers);
        assertTrue(others.rightAccepted() > 0, "the other devices logged nobody in: " + numbers);
        assertEquals(siege.watch().failures(), List.of(), "Keycloak did not answer within "
                + ServerWatch.TIMEOUT.toSeconds() + " seconds during the attack");
        long sentByTheOthers = others.answered() + others.unanswered() + others.resent();
        assertTrue(siege.rose(HANDLED) <= sentByTheOthers + handledForTheAttack,
                "handlers worked on " + siege.rose(HANDLED) + " requests; the other devices sent "
                        + sentByTheOthers + " and the attack may cost " + handledForTheAttack);
        assertEquals(siege.rose(DROPPED), 0.0, 0.0, "requests dropped: " + numbers);
        assertTrue(siege.recoverySeconds() >= 0, "the handlers were not free again within "
                + RECOVERY_SECONDS + " seconds: " + numbers);
        if (logLines >= 0) {
            // a login with a wrong password of the other devices is an event, and a line
            assertTrue(siege.logLines() <= others.wrongRejected() + logLines, "the attack "
                    + "filled the log: " + siege.logLines() + " lines, " + numbers);
        }
        sameSize(siege.vitalsBefore(), siege.vitalsAfter(), numbers);
    }

    private static void sameSize(Vitals before, Vitals after, Map<String, Object> numbers) {
        assertTrue(after.heapAfterGc() - before.heapAfterGc() <= HEAP_GROWTH_MB * 1024L * 1024L,
                "the heap grew by more than " + HEAP_GROWTH_MB + " MiB: " + numbers);
        assertTrue(after.threads() <= before.threads() + MORE_THREADS,
                "more than " + MORE_THREADS + " threads were added: " + numbers);
    }

    /** The packets of a flood reached the server, and it refused each of them. */
    private static void refused(Siege<?> siege, long sent, Map<String, Object> numbers) {
        assertTrue(siege.rose(REFUSED) >= sent * ARRIVED_AT_LEAST, "fewer than half of the "
                + sent + " packets were refused, so this run shows nothing: " + numbers);
        assertTrue(siege.rose(REFUSED) <= sent, "more packets were refused than the " + sent
                + " of the attack, so a packet of another device was refused: " + numbers);
    }

    /**
     * A sender that is not listed in radius.config sends a request that is right in every
     * other way: the shared secret, the Message-Authenticator, the user and the password. It
     * gets no reply at all, and the request costs no handler.
     */
    @Test(priority = 1)
    public void packetsOfAnUnknownSenderAreIgnored() throws Exception {
        RadiusTestClient codec = codec();
        RadiusTestPacket request = codec.papRequest(LoadRealm.user(0), LoadRealm.PASSWORD);
        byte[] wire = codec.encodeAccessRequest(request, MessageAuth.VALID);
        Siege<Strange> siege = under(devices(OTHERS),
                () -> env().strangerSends(wire, PER_SECOND, SECONDS));
        // the same bytes, from an address the server knows
        Reply fromADevice = codec.sendRaw(wire, request.authenticator());

        Map<String, Object> numbers = siege.numbers();
        numbers.put("sent", siege.attack().sent());
        numbers.put("replies", siege.attack().replies());
        env().report("hostileUnknownSender", numbers);

        assertEquals(siege.attack().replies(), 0, "replies to a sender that is not listed");
        refused(siege, siege.attack().sent(), numbers);
        unharmed(siege, 0, LOG_LINES, numbers);
        assertNotNull(fromADevice, "the packet of the stranger is one a device gets a reply to");
        assertEquals(fromADevice.code(), ACCESS_ACCEPT, "from a device it is a right login");
    }

    /**
     * Packets that are no RADIUS, or no request this port takes, from an address the server
     * knows: cut off, with lengths that do not fit, with codes of replies, without
     * Message-Authenticator, and noise. None gets a reply or a handler.
     */
    @Test(priority = 2)
    public void malformedPacketsAreIgnored() throws Exception {
        List<byte[]> packets = malformed();
        Siege<Thrown> siege = under(devices(OTHERS),
                () -> thrower().send(packets, SOCKETS, PER_SECOND, SECONDS));

        Map<String, Object> numbers = siege.numbers();
        numbers.put("kinds", packets.size());
        numbers.put("sent", siege.attack().sent());
        numbers.put("replies", siege.attack().replies().size());
        env().report("hostileMalformed", numbers);

        assertEquals(siege.attack().replies().size(), 0, "replies to malformed packets");
        refused(siege, siege.attack().sent(), numbers);
        unharmed(siege, 0, LOG_LINES, numbers);
    }

    private static List<byte[]> malformed() {
        RadiusTestClient codec = codec();
        RadiusTestPacket request = codec.papRequest(LoadRealm.user(1), LoadRealm.PASSWORD);
        byte[] good = codec.encodeAccessRequest(request, MessageAuth.VALID);
        List<byte[]> packets = new ArrayList<>();
        packets.add(new byte[0]);
        packets.add(new byte[]{1});
        // cut off in the header, and in the attributes
        packets.add(Arrays.copyOf(good, RadiusTestPacket.HEADER_LENGTH - 1));
        packets.add(Arrays.copyOf(good, good.length - 7));
        // a length that is no length of a RADIUS packet
        packets.add(withLength(good, 0));
        packets.add(withLength(good, RadiusTestPacket.HEADER_LENGTH - 1));
        packets.add(withLength(Arrays.copyOf(good, 2 * LONGEST_PACKET), 2 * LONGEST_PACKET));
        // a first attribute without a length, and one that runs past the end
        packets.add(withByte(good, RadiusTestPacket.HEADER_LENGTH + 1, 0));
        packets.add(withByte(good, RadiusTestPacket.HEADER_LENGTH + 1, 1));
        packets.add(withByte(good, RadiusTestPacket.HEADER_LENGTH + 1, 255));
        // half an attribute after the last
        packets.add(withLength(Arrays.copyOf(good, good.length + 1), good.length + 1));
        // replies, accounting on the port for logins, codes that do not exist, and a
        // Status-Server whose Message-Authenticator was made for another packet
        for (int code : new int[]{0, ACCESS_ACCEPT, ACCESS_REJECT,
                RadiusTestPacket.ACCOUNTING_REQUEST, RadiusTestPacket.ACCESS_CHALLENGE,
                STATUS_SERVER, 255}) {
            packets.add(withByte(good, 0, code));
        }
        // a request as it was right before BlastRADIUS
        packets.add(codec.encodeAccessRequest(request, MessageAuth.ABSENT));
        packets.add(noise(64));
        packets.add(noise(LONGEST_PACKET));
        return packets;
    }

    private static byte[] withByte(byte[] packet, int index, int value) {
        byte[] changed = packet.clone();
        changed[index] = (byte) value;
        return changed;
    }

    private static byte[] withLength(byte[] packet, int length) {
        return withByte(withByte(packet, 2, length >>> 8), 3, length);
    }

    private static byte[] noise(int length) {
        byte[] bytes = new byte[length];
        RANDOM.nextBytes(bytes);
        return bytes;
    }

    /** What the server may answer to a request. */
    private enum Answer { NO_ACCEPT, ANY, ACCEPT }

    private record Senseless(String what, RadiusTestPacket request, Answer answer) {
    }

    /**
     * Requests of a device the server knows, signed as they must be, that make no sense or
     * ask for what the device may not have. The server rejects them or stays silent; it never
     * accepts, it writes no error (the check of the log at the end of the run), and no handler
     * is left busy. The longest request RADIUS allows is not senseless, and is accepted.
     */
    @Test(priority = 3)
    public void senselessRequestsOfAKnownDeviceAreNotAccepted() throws Exception {
        RadiusTestClient codec = codec();
        Map<String, Object> answers = new LinkedHashMap<>();
        List<String> wrong = new ArrayList<>();
        for (Senseless request : senseless(codec)) {
            Reply reply = codec.sendAccessRequest(request.request(), MessageAuth.VALID);
            answers.put(request.what(), reply == null ? "no reply" : "code " + reply.code());
            if (!fits(reply, request.answer())) {
                wrong.add(request.what() + ": " + answers.get(request.what()));
            }
        }
        double recoverySeconds = env().secondsUntilRecovered(RECOVERY_SECONDS);
        answers.put("recoverySeconds", recoverySeconds);
        env().report("hostileSenseless", answers);

        assertEquals(wrong, List.of(), "requests that got another answer than they may");
        assertTrue(recoverySeconds >= 0, "the handlers were not free again within "
                + RECOVERY_SECONDS + " seconds");
    }

    private static boolean fits(Reply reply, Answer answer) {
        if (reply == null) {
            return answer != Answer.ACCEPT;
        }
        boolean authentic = reply.authenticatorValid()
                && Boolean.TRUE.equals(reply.messageAuthenticatorValid());
        return authentic && switch (answer) {
            case ACCEPT -> reply.code() == ACCESS_ACCEPT;
            case NO_ACCEPT -> reply.code() == ACCESS_REJECT;
            case ANY -> true;
        };
    }

    private static List<Senseless> senseless(RadiusTestClient codec) {
        String user = LoadRealm.user(2);
        List<Senseless> requests = new ArrayList<>();
        requests.add(new Senseless("no User-Name",
                replaced(pap(codec, user), USER_NAME), Answer.NO_ACCEPT));
        requests.add(new Senseless("an empty User-Name",
                replaced(pap(codec, user), USER_NAME, new byte[0]), Answer.NO_ACCEPT));
        requests.add(new Senseless("no password",
                replaced(pap(codec, user), USER_PASSWORD), Answer.NO_ACCEPT));
        requests.add(new Senseless("a User-Password of 5 bytes",
                replaced(pap(codec, user), USER_PASSWORD, noise(5)), Answer.NO_ACCEPT));
        requests.add(new Senseless("a User-Password of 240 bytes of noise",
                replaced(pap(codec, user), USER_PASSWORD, noise(240)), Answer.NO_ACCEPT));
        requests.add(new Senseless("two passwords, the second one noise",
                pap(codec, user).add(USER_PASSWORD, noise(16)), Answer.ANY));
        requests.add(new Senseless("a user that does not exist",
                pap(codec, "nobody-of-this-realm"), Answer.NO_ACCEPT));
        requests.add(new Senseless("a user of a realm that does not exist",
                pap(codec, user + "@no-such-realm"), Answer.NO_ACCEPT));
        requests.add(new Senseless("a realm without a user",
                pap(codec, "@" + LoadRealm.STRICT), Answer.NO_ACCEPT));
        requests.add(new Senseless("the admin of the master realm, which the device may "
                + "not use", codec.papRequest(KeycloakRadiusContainer.ADMIN_USER + "@master",
                KeycloakRadiusContainer.ADMIN_PASSWORD), Answer.NO_ACCEPT));
        requests.add(new Senseless("a User-Name of 253 bytes",
                pap(codec, "u".repeat(LONGEST_VALUE)), Answer.NO_ACCEPT));
        requests.add(new Senseless("a User-Name that is no text",
                replaced(pap(codec, user), USER_NAME, new byte[]{'l', 'o', 'a', 'd', 0,
                        (byte) 0xff, (byte) 0xfe, '\n', 0x1b, '[', '3', '1', 'm'}),
                Answer.NO_ACCEPT));
        requests.add(new Senseless("a CHAP password, from a device that may only use PAP",
                replaced(pap(codec, user), USER_PASSWORD).add(CHAP_PASSWORD, noise(17))
                        .add(CHAP_CHALLENGE, noise(16)), Answer.NO_ACCEPT));
        requests.add(new Senseless("an EAP message",
                replaced(pap(codec, user), USER_PASSWORD).add(EAP_MESSAGE, noise(10)),
                Answer.NO_ACCEPT));
        requests.add(new Senseless("a State the server never gave",
                pap(codec, user).add(STATE, noise(32)), Answer.ANY));
        requests.add(new Senseless("a vendor attribute too short to name a vendor",
                pap(codec, user).add(VENDOR_SPECIFIC, noise(2)), Answer.ANY));
        requests.add(new Senseless("the longest request RADIUS allows, 4096 bytes",
                longest(pap(codec, user)), Answer.ACCEPT));
        return requests;
    }

    private static RadiusTestPacket pap(RadiusTestClient codec, String user) {
        return codec.papRequest(user, LoadRealm.PASSWORD);
    }

    /** @return the request with the attributes of that type replaced by the given values */
    private static RadiusTestPacket replaced(RadiusTestPacket request, int type,
                                             byte[]... values) {
        RadiusTestPacket copy = new RadiusTestPacket(request.code(), request.identifier())
                .authenticator(request.authenticator());
        request.attributes().stream().filter(attribute -> attribute.type() != type)
                .forEach(attribute -> copy.add(attribute.type(), attribute.value()));
        for (byte[] value : values) {
            copy.add(type, value);
        }
        return copy;
    }

    /**
     * @return the request filled up to 4096 bytes on the wire with attributes of a vendor
     * the server does not know, as a device may add them
     */
    private static RadiusTestPacket longest(RadiusTestPacket request) {
        int left = LONGEST_PACKET - request.encode().length - MESSAGE_AUTHENTICATOR_LENGTH;
        while (left > 0) {
            int attribute = Math.min(LONGEST_ATTRIBUTE, left);
            if (left - attribute > 0 && left - attribute < SHORTEST_VENDOR_ATTRIBUTE) {
                // leave room for one more attribute
                attribute -= SHORTEST_VENDOR_ATTRIBUTE;
            }
            byte[] value = new byte[attribute - 2];
            System.arraycopy(EXAMPLE_VENDOR, 0, value, 0, EXAMPLE_VENDOR.length);
            value[EXAMPLE_VENDOR.length] = 1;
            value[EXAMPLE_VENDOR.length + 1] = (byte) (value.length - EXAMPLE_VENDOR.length);
            Arrays.fill(value, EXAMPLE_VENDOR.length + 2, value.length, (byte) 'x');
            request.add(VENDOR_SPECIFIC, value);
            left -= attribute;
        }
        return request;
    }

    /**
     * Requests whose Message-Authenticator is wrong, as a sender makes them who does not know
     * the shared secret: with a wrong password, with the right password, and signed with
     * another secret. None gets a reply, and none counts as a failed login: the user they
     * name is not locked out.
     */
    @Test(priority = 4)
    public void requestsWithAWrongMessageAuthenticatorLockNobodyOut() throws Exception {
        String user = LoadRealm.strictUser(0);
        RadiusTestClient codec = codec();
        RadiusTestClient otherSecret = codec.withSecret(OTHER_SECRET);
        List<byte[]> packets = new ArrayList<>();
        // more of each than the realm allows failed logins
        for (int number = 0; number < 4 * LoadRealm.STRICT_FAILURES; number++) {
            packets.add(codec.encodeAccessRequest(codec.papRequest(user,
                    GUESSES.get(number % GUESSES.size())), MessageAuth.INVALID));
            packets.add(codec.encodeAccessRequest(codec.papRequest(user, LoadRealm.PASSWORD),
                    MessageAuth.INVALID));
            packets.add(otherSecret.encodeAccessRequest(otherSecret.papRequest(user,
                    LoadRealm.PASSWORD), MessageAuth.VALID));
        }
        Siege<Thrown> siege = under(devices(OTHERS),
                () -> thrower().send(packets, SOCKETS, PER_SECOND, SECONDS));
        Reply owner = codec.sendAccessRequest(codec.papRequest(user, LoadRealm.PASSWORD),
                MessageAuth.VALID);

        Map<String, Object> numbers = siege.numbers();
        numbers.put("sent", siege.attack().sent());
        numbers.put("replies", siege.attack().replies().size());
        env().report("hostileWrongMessageAuthenticator", numbers);

        assertEquals(siege.attack().replies().size(), 0,
                "replies to requests with a wrong Message-Authenticator");
        refused(siege, siege.attack().sent(), numbers);
        unharmed(siege, 0, LOG_LINES, numbers);
        assertNotNull(owner, "no reply to the user the forged requests named");
        assertEquals(owner.code(), ACCESS_ACCEPT, "forged requests locked the user out");
    }

    /**
     * One request, sent over and over from the same port: the server works on it once and
     * answers every copy with the reply it gave. A wrong password that is repeated a thousand
     * times is one failed login, not a thousand: the user is not locked out.
     */
    @Test(priority = 5)
    public void aRequestThatIsRepeatedIsHandledOnce() {
        RadiusTestClient codec = codec();
        Map<String, Object> numbers = new LinkedHashMap<>();
        repeated(codec, LoadRealm.strictUser(1), LoadRealm.PASSWORD, ACCESS_ACCEPT, ACCEPT,
                numbers);
        String guessed = LoadRealm.strictUser(2);
        repeated(codec, guessed, GUESSES.get(0), ACCESS_REJECT, REJECT, numbers);
        env().report("hostileRepeated", numbers);

        Reply owner = codec.sendAccessRequest(codec.papRequest(guessed, LoadRealm.PASSWORD),
                MessageAuth.VALID);
        assertNotNull(owner, "no reply to the user whose wrong password was repeated");
        assertEquals(owner.code(), ACCESS_ACCEPT, "a repeated request counted as more than one "
                + "failed login, and locked the user out");
    }

    private static void repeated(RadiusTestClient codec, String user, String password,
                                 int code, String label, Map<String, Object> numbers) {
        RadiusTestPacket request = codec.papRequest(user, password);
        byte[] wire = codec.encodeAccessRequest(request, MessageAuth.VALID);
        MetricsSnapshot before = env().metrics();
        Thrown thrown = thrower().send(List.of(wire), 1, PER_SECOND, Math.min(SECONDS, 5));
        MetricsSnapshot after = env().metrics();
        numbers.put("sentCode" + code, thrown.sent());
        numbers.put("repliesCode" + code, thrown.replies().size());
        numbers.put("handledCode" + code, delta(before, after, HANDLED));

        assertTrue(!thrown.replies().isEmpty(), "no reply to a request sent " + thrown.sent()
                + " times");
        for (byte[] reply : thrown.replies()) {
            assertEquals(reply, thrown.replies().get(0), "the copies got different replies");
        }
        byte[] first = thrown.replies().get(0);
        Reply reply = codec.verify(first, first.length, request.authenticator());
        assertTrue(reply.authenticatorValid()
                && Boolean.TRUE.equals(reply.messageAuthenticatorValid()), "not authentic");
        assertEquals(reply.code(), code, "the reply to the repeated request");
        assertEquals(delta(before, after, HANDLED), 1.0, 0.0, "requests a handler worked on, "
                + "for one request sent " + thrown.sent() + " times");
        assertEquals(delta(before, after, RESPONSES, label), 1.0, 0.0, "replies a handler made");
        assertEquals(delta(before, after, REFUSED), 0.0, 0.0, "packets refused");
        assertEquals(delta(before, after, UNANSWERED), 0.0, 0.0, "requests without a reply");
    }

    /**
     * Many devices guess the password of one user, in a realm that locks a user out after
     * {@value LoadRealm#STRICT_FAILURES} failed logins. No guess gets in, only a few are
     * checked at all, the user is locked out for the right password too, the other users of
     * the realm log in as before, and when the lock has run out the user gets in again.
     */
    @Test(priority = 6)
    public void guessesLockOneUserOutAndNobodyElse() throws Exception {
        String victim = LoadRealm.strictUser(3);
        RadiusTestClient codec = codec();
        List<Device> guessers = new ArrayList<>(GUESSERS);
        for (int number = 0; number < GUESSERS; number++) {
            guessers.add(new Device(victim, GUESSES.get(number % GUESSES.size()), false));
        }
        List<Device> others = new ArrayList<>(OTHERS);
        for (int number = 0; number < OTHERS; number++) {
            others.add(new Device(LoadRealm.strictUser(10 + number), LoadRealm.PASSWORD, true));
        }
        Plan guessing = new Plan(guessers, Duration.ofSeconds(SECONDS), Duration.ZERO,
                Duration.ofSeconds(3), 3);
        long linesBefore = env().logLines();
        Reply[] owner = new Reply[1];
        Siege<Outcome> siege = under(others, () -> {
            Outcome guesses = env().driver().run(guessing);
            // at once, while the lock holds: the right password
            owner[0] = codec.sendAccessRequest(codec.papRequest(victim, LoadRealm.PASSWORD),
                    MessageAuth.VALID);
            return guesses;
        });
        long checked = guessesChecked(linesBefore, LoadRealm.user(3));
        double lockedSeconds = secondsUntilAccepted(codec, victim);

        Map<String, Object> numbers = siege.numbers();
        numbers.put("guesses", siege.attack().answered());
        numbers.put("guessesAccepted", siege.attack().wrongAccepted());
        numbers.put("guessesChecked", checked);
        numbers.put("guessesUnanswered", siege.attack().unanswered());
        numbers.put("secondsUntilTheUserGotInAgain", lockedSeconds);
        env().report("hostileGuesses", numbers);

        assertEquals(siege.attack().failures(), List.of(), "faults of the driver");
        assertEquals(siege.attack().wrongAccepted(), 0, "guesses that were accepted");
        assertEquals(siege.attack().notAuthentic(), 0, "replies that are not authentic");
        assertTrue(siege.attack().wrongRejected() > LoadRealm.STRICT_FAILURES,
                "too few guesses to lock the user out: " + numbers);
        assertTrue(checked >= LoadRealm.STRICT_FAILURES && checked <= MOST_GUESSES_CHECKED,
                checked + " guesses were checked against the password, of "
                        + siege.attack().answered() + "; the realm allows "
                        + LoadRealm.STRICT_FAILURES);
        assertNotNull(owner[0], "no reply to the right password of the locked user");
        assertEquals(owner[0].code(), ACCESS_REJECT, "the user was not locked out");
        long sentByTheGuessers = siege.attack().answered() + siege.attack().unanswered()
                + siege.attack().resent() + 1;
        unharmed(siege, sentByTheGuessers, -1, numbers);
        assertTrue(lockedSeconds >= 0, "the user did not get in again within "
                + (LoadRealm.STRICT_LOCK_SECONDS + RECOVERY_SECONDS) + " seconds");
    }

    /**
     * @return the guesses for that user that Keycloak checked against the password since the
     * log had that many lines: each is an event with the error invalid_user_credentials
     */
    private static long guessesChecked(long linesBefore, String user) {
        Pattern checked = Pattern.compile("type=\"LOGIN_ERROR\".*realmName=\""
                + LoadRealm.STRICT + "\".*error=\"invalid_user_credentials\".*"
                + "Access-Reject for " + Pattern.quote(user) + "(@[^:\"]*)?:");
        return env().logAfter(linesBefore).filter(line -> checked.matcher(line).find()).count();
    }

    /** @return the seconds until the right password was accepted, or -1 */
    private static double secondsUntilAccepted(RadiusTestClient codec, String user)
            throws InterruptedException {
        long started = System.nanoTime();
        long end = started + TimeUnit.SECONDS.toNanos(
                LoadRealm.STRICT_LOCK_SECONDS + RECOVERY_SECONDS);
        while (System.nanoTime() < end) {
            Reply reply = codec.sendAccessRequest(codec.papRequest(user, LoadRealm.PASSWORD),
                    MessageAuth.VALID);
            if (reply != null && reply.code() == ACCESS_ACCEPT) {
                return Math.round((System.nanoTime() - started) / 1e8) / 10.0;
            }
            Thread.sleep(2000);
        }
        return -1;
    }
}
