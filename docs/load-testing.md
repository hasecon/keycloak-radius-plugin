# Load tests

The load tests start Keycloak as it runs in production and play network devices against it.
They answer two questions: does every login still get the right reply when many arrive at
once, and what does the server do when more arrive than it can handle.

```bash
./mvnw -Pload clean install                # whole build, then the load tests (needs Docker)

# only the load tests, against the JARs a previous build installed
./mvnw -f keycloak-plugins/pom.xml -pl integration-tests -Pload -Dfast-build verify
```

A run takes about five minutes. CI runs it on every pull request.

## What runs

| Part | How |
|---|---|
| Keycloak | the official image with the JARs of this build, started with `start` (production mode) |
| Database | PostgreSQL |
| Log | INFO, as in production; metrics switched on |
| Limits | 2 processors and 2 GiB for Keycloak, so a run does not depend on the size of the machine |
| Realm | written at the start: one RADIUS client and 200 users, brute force detection on |
| Devices | `LoadDriver`: each device has a socket of its own, waits for its reply, sends a request again when none comes |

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

## The numbers

`keycloak-plugins/integration-tests/target/load-report.json` holds the numbers of the run:
replies a second, the time to a reply (median, 95th and 99th percentile, slowest), requests
sent again, late replies, dropped requests, and how long the recovery took. CI shows the
report in the summary of the job and keeps it, with the Keycloak log, as an artifact.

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

```bash
./mvnw -f keycloak-plugins/pom.xml -pl integration-tests -Pload -Dfast-build verify \
  -Dload.keycloak.cpus=4 -Dload.steady.devices=100 -Dload.steady.seconds=300
```

## Not covered

- One Keycloak node; no cluster.
- Logins with PAP only: no accounting, no OTP, no RadSec, no proxy.
- No real devices, and the driver reaches Keycloak through a port that Docker publishes.
- Short runs: nothing is said about memory or sessions after hours of load.
