# Load tests

The load tests start Keycloak as it runs in production and play network devices against it.
They answer two questions: does every login still get the right reply when many arrive at
once, and what does the server do when more arrive than it can handle.

```bash
./mvnw -Pload clean install                # whole build, then the load tests (needs Docker)

# only the load tests, against the JARs a previous build installed
./mvnw -f keycloak-plugins/pom.xml -pl integration-tests -Pload -Dfast-build verify
```

A run takes about five minutes. CI runs it on every pull request. Three longer tests run
once a week: see [The weekly run](#the-weekly-run).

## What runs

| Part | How |
|---|---|
| Keycloak | the official image with the JARs of this build, started with `start` (production mode) |
| Database | PostgreSQL |
| Log | INFO, as in production; metrics switched on |
| Limits | 2 processors and 2 GiB for Keycloak, so a run does not depend on the size of the machine |
| Realm | written at the start: one RADIUS client and 200 users, brute force detection on |
| Devices | `LoadDriver`: each device has a socket of its own, waits for its reply, sends a request again when none comes |
| A stranger | a container whose address `radius.config` does not list: it lists every address but that one |

One device in six plays an intruder: it sends a wrong password, for a user that no other
device logs in. Every reply is checked: the Response Authenticator and the
Message-Authenticator must fit the request, and the answer must be the right one for the
password that was sent.

## Scenarios

| Scenario | Load | What must hold |
|---|---|---|
| Steady | 24 devices, a login every 250 ms each, 30 seconds | every login is answered, correctly; nothing is dropped; the [meters](../README.md#metrics) of the plugin count what the devices saw (a request that was sent again may count twice) |
| radclient | about 120 logins with FreeRADIUS' `radclient`, on the Docker network | the same answers from another RADIUS implementation, nothing lost |
| Overload | 1056 devices that log in without a pause, 30 seconds | requests are dropped; no wrong password is accepted and no right one rejected; Keycloak answers a page and its readiness check within 5 seconds, every second; afterwards the queue is empty and a login is accepted again within 30 seconds |

The overload scenario must saturate the server, or it shows nothing: it fails when no request
was dropped. With 2 processors the plugin has 8 handlers and a queue of 256 requests, so
1056 devices are four times what it takes on.

The run ends with the check of the Keycloak log that the integration tests use: no password,
secret or token, no error and no stack trace.

## The weekly run

Three more classes take too long for a pull request. They use the same environment and the
same rule: behaviour is judged, numbers are reported.

```bash
# against the JARs a previous build installed; about 75 minutes
./mvnw -f keycloak-plugins/pom.xml -pl integration-tests -Pweekly -Dfast-build verify

# the same with a soak run of ten minutes
./mvnw -f keycloak-plugins/pom.xml -pl integration-tests -Pweekly -Dfast-build verify \
  -Dload.soak.minutes=10 -Dload.soak.parts=5
```

`.github/workflows/load-weekly.yml` runs them in the night of Saturday to Sunday, and by
hand (*Run workflow*, where the length of the soak run can be set). A run that fails opens
an issue. A pull request that changes these tests runs them too, with a soak run of four
minutes.

### Senders that mean harm (`HostileWT`)

Most scenarios throw packets at the server for 15 seconds, 2000 a second, while eight
devices go on logging users in. For each of those the following must hold:

- the other devices get the right, authentic reply to every login;
- the packets cost no handler: the meter of handled requests counts no more than the other
  devices sent;
- Keycloak answers a page, its readiness check and its metrics within 5 seconds, every
  second;
- the flood adds at most 60 lines to the log;
- afterwards the queue is empty, a login is accepted, and after a garbage collection the
  Java heap holds at most 64 MiB more than before, with at most 32 threads more.

| Scenario | What is sent | What must hold besides |
|---|---|---|
| Unknown sender | a login that is right in everything (secret, Message-Authenticator, user, password), from the container whose address is not listed | no reply; the packets are counted as refused; the same bytes from a listed address are accepted |
| Malformed | 21 kinds of packet from a listed address: cut off, with lengths that do not fit, attributes that run past the end, the codes of replies and of accounting, a request without Message-Authenticator, noise | no reply; counted as refused |
| Senseless | one by one and signed as they must be: no user name, no password, a password of the wrong length, an unknown user or realm, the admin of the master realm, a name that is no text, CHAP and EAP from a device that may only use PAP, and the longest request RADIUS allows (4096 bytes) | Access-Reject or silence, never Access-Accept; the longest request is accepted; no error in the log |
| Wrong Message-Authenticator | logins for one user of a realm that locks a user out after 5 failures: with a wrong password, with the right one, and signed with another secret | no reply; counted as refused; the user logs in at once afterwards: forged packets lock nobody out |
| Repeated | one request, 2000 times a second for 5 seconds from one port; once with the right password, once with a wrong one | a handler works on it once; every copy gets the same reply; the wrong password counts as one failed login, so the user is not locked out |
| Guesses | 16 devices guess the password of one user of that realm, without a pause | no guess is accepted; at most 100 guesses are checked against the password, the others are refused unseen; the right password is refused as well while the lock holds; the other users of the realm log in as before; when the lock (45 seconds) has run out the user gets in again |

The first run of these scenarios found three faults in the plugin: a request of more than
2048 bytes got no answer, and a name with a NUL character or a request with EAP ended in an
error with a stack trace in the log. They are L7 to L9 in the
[list of findings](security/asvs-5.0-l2.md#findings-of-the-20-code-review).

### Overload from devices that send again (`RetransmitWT`)

The overload scenario above plays devices that give up after two seconds. That shows that
the server sheds load, and it showed something else: most replies came when the device had
stopped waiting, so most of the work was for nobody. Real devices wait longer and send a
request again. This test measures the same overload from 1056 devices that wait 3 seconds,
and then 5 seconds, for a reply and send a request three times in all, for 60 seconds each.

What must hold is what holds in the overload scenario. The report has the numbers that
matter for the length of the queue (`QUEUE_LENGTH` and `MAX_WAIT_MILLIS` in
`RequestExecutor`): on which attempt a login was answered, how many logins were given up,
the replies that came too late, the share of the handled requests whose reply reached a
device that still waited, and the mean wait for a handler.

When the wait for a handler is about as long as a device waits, a reply and the second copy
of its request cross now and then. The server answers the copy from its cache, so the device
gets the same reply twice; the driver counts those as `repeatedReplies`, and only when the
second one equals the first byte for byte. Anything else that fits no request of the device
fails the test.

### A soak run (`SoakWT`)

An hour of the steady load, from 16 devices, to find what half a minute cannot show: memory,
threads or files that are not given back, a queue that creeps up, replies that get slower.

The hour is cut into 12 parts. Between two parts nothing is sent, the Java machine of
Keycloak collects its garbage (`jcmd 1 GC.run`), and what it still holds is measured. The
report has the whole series. What must hold:

| | |
|---|---|
| Every part | as in the steady scenario: every login answered, correctly and authentically; nothing dropped or refused; Keycloak reachable; never more requests waiting than there are devices |
| Heap | after a collection it holds at most 64 MiB more at the end than after the warm-up of two minutes. With about 100,000 logins in the hour that finds a leak of some hundreds of bytes a login |
| Buffers | the buffers of Netty that are in use with no device at work did not grow by more than that, and neither did its count of buffers outside the pools that were made and never released |
| Threads and files | at most 32 threads and 64 open files more than after the warm-up |
| Time to a reply | the median in the last third of the run is at most 3 times that of the first third, or under 100 ms |

The limit on memory of the container (2 GiB) is kept by Docker: a Keycloak that outgrows it
is stopped, and the run fails. A pooled or direct buffer of Netty that is never released is
reported by Netty itself as an error, for a sample of the buffers, when the collector finds
it; the check of the log at the end of the run fails on it.

A heap buffer outside the pools is not reported: the collector frees it. But Netty counts it
until it is released, so code that never releases such buffers makes
`netty_allocator_memory_used` of the unpooled allocator rise for ever, with no memory behind
it. The first run of an hour showed that: the RADIUS library left about 570 bytes a login on
that count, 113 MiB in the hour, while heap and process memory stayed level. The plugin now
writes packets itself (`PacketBytes`), and the report has the count apart
(`nettyUnpooledMb`) from the memory of the pools (`nettyPooledMb`).

## The numbers

`keycloak-plugins/integration-tests/target/load-report.json` holds the numbers of the run:
replies a second, the time to a reply (median, 95th and 99th percentile, slowest), requests
sent again, late replies, dropped requests, and how long the recovery took; of the weekly
run also what Keycloak held before and after every attack and after every part of the soak
run. CI shows the report in the summary of the job and keeps it, with the Keycloak log, as
an artifact.

The tests do not judge these numbers. On a shared runner they differ from run to run, and
most of the time of a login goes to Keycloak checking the password hash, not to the plugin.
Numbers that say something about the plugin need a machine that is named and does nothing
else.

## Sizes

System properties change the size of a run, for a longer one on a machine of your own:

| Property | Default | |
|---|---|---|
| `load.users` | 200 | users of the realm |
| `load.keycloak.cpus` | 2 | processors for Keycloak |
| `load.keycloak.memoryMb` | 2048 | memory for Keycloak |
| `load.steady.devices` | 24 | |
| `load.steady.seconds` | 30 | |
| `load.steady.pauseMillis` | 250 | pause of a device between two logins |
| `load.radclient.logins` | 100 | logins with the right password; one in six is added with a wrong one |
| `load.overload.devices` | 1056 | four times the handlers and the queue |
| `load.overload.seconds` | 30 | |
| `load.recovery.seconds` | 30 | how long the server may take to recover |
| `load.hostile.seconds` | 15 | length of a flood |
| `load.hostile.packetsPerSecond` | 2000 | |
| `load.hostile.devices` | 8 | devices that go on logging users in during a flood |
| `load.hostile.heapGrowthMb` | 64 | what the heap may hold more after a flood |
| `load.retransmit.seconds` | 60 | for each of the two timeouts |
| `load.soak.minutes` | 60 | |
| `load.soak.parts` | 12 | measurements in that time; at least 3 |
| `load.soak.warmupSeconds` | 120 | load before the first measurement |
| `load.soak.devices` | 16 | |
| `load.soak.pauseMillis` | 250 | pause of a device between two logins |
| `load.soak.heapGrowthMb` | 64 | what the heap may hold more at the end |
| `load.soak.slowdown` | 3 | how many times slower the last third may be |

```bash
./mvnw -f keycloak-plugins/pom.xml -pl integration-tests -Pload -Dfast-build verify \
  -Dload.keycloak.cpus=4 -Dload.steady.devices=100 -Dload.steady.seconds=300
```

## Not covered

- One Keycloak node; no cluster.
- Logins with PAP only: no accounting, no OTP, no RadSec, no proxy.
- The hostile scenarios send Access-Requests only: senseless accounting requests and
  packets over RadSec are not played.
- No real devices, and the driver reaches Keycloak through a port that Docker publishes.
- One hour is the longest run: nothing is said about days, or about sessions, which a login
  without accounting does not create.
- The floods are paced, at 2000 packets a second: they show that such packets are cheap and
  do no harm, not how many the network or the machine can take. A flood that fills the
  line is stopped in front of the server, not by it.
- The unknown sender has one address; packets with forged sender addresses are not played.
