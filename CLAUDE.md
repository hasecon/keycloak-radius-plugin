# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

Embedded RADIUS server for Keycloak, delivered as a set of Keycloak provider JARs. This is the maintained fork (`io.github.hasecon`, version 2.x) of the archived `vzakharchenko/keycloak-radius-plugin`; Java package names are still `com.github.vzakharchenko`. Version 2.0 is secure by default: read `UPGRADING.md` before changing behaviour that it describes, and keep `UPGRADING.md`, `README.md` and `docs/security/` in step with the code.

## Build and test

Requires JDK 21 or 25. Maven comes from the wrapper (`./mvnw`, Maven 3.9). One root `pom.xml` aggregates `keycloak-plugins/` (the providers); `keycloak/` (a development distribution) is only built with `-Pdistribution`.

```bash
./mvnw clean install                           # unit tests, static analysis, coverage
./mvnw -Pit clean install                      # plus integration tests (needs Docker); what CI runs
./mvnw -Pload clean install                    # plus the load tests (needs Docker), see docs/load-testing.md
./mvnw -Pweekly clean install                  # plus the long load tests instead: attacks, soak run (over an hour)
./mvnw clean install -DskipTests -Dfast-build  # quick: no tests, Checkstyle, PMD, SpotBugs

./mvnw -f keycloak-plugins/pom.xml -pl radius-plugin test -Dtest=AuthHandlerTest
./mvnw -f keycloak-plugins/pom.xml -pl radius-plugin test -Dtest=AuthHandlerTest#methodName

# one integration test against the JARs already installed by a previous build
./mvnw -f keycloak-plugins/pom.xml -pl integration-tests -Pit -Dfast-build -Dit.test=AccountingIT verify
```

Other modules depend on `radius-plugin` and its test-jar, so install it first (quick build) before testing one of them alone with `-pl`. Use `-DskipTests`, not `-Dmaven.test.skip`, which would stop the test-jar from being built. Test output goes to `target/surefire-reports/` and `target/failsafe-reports/`.

If a test fails with "Unresolved compilation problem", an IDE has written its own classes into `target/`; rerun with `clean`.

### Checks that fail the build

- Checkstyle runs in `validate` on main code, so violations fail even `test` (add `-Dfast-build` to skip): 100-character lines, 25-line methods, 4 parameters. Rules: `analyzers/checkstyle.xml`.
- `verify` runs PMD/CPD, SpotBugs (maximum effort, with fb-contrib and FindSecBugs), JaCoCo minimums and `dependency:analyze-only` with `failOnWarning`. Exceptions go in `analyzers/exclude-pmd.properties` (keep the trailing newline) and `analyzers/findbugs-exclude.xml`; prefer fixing the code.
- `sortpom` rewrites `pom.xml` files during `validate`.
- `scripts/check-versions.sh` (CI) fails when a file names another Keycloak version than the root POM.

### Keycloak version

`keycloak.version` in the root `pom.xml` is the single source. Library versions come from the imported Keycloak BOM, and those dependencies are `provided`. Also update the digest-pinned `KEYCLOAK_IMAGE` in `docker/Dockerfile`; Renovate proposes both in one PR (`renovate.json`). `-Pkeycloak-nightly` builds against Keycloak snapshots.

### Development Keycloak and image

From inside `keycloak/`: `./init.sh` (once per Keycloak version), `./buildAndStart.sh` (http://localhost:8090, debugger on 8190), `./saveDb.sh` / `./buildAndStartDb.sh`. The first start generates a `radius.config` with a random secret for localhost.

`docker build -f docker/Dockerfile -t krp:local .` from the root builds the image; `scripts/image-smoke-test.sh krp:local` checks it. The image contains no configuration.

## Architecture

`radius-plugin` is the core. It defines its own Keycloak SPIs (`com.github.vzakharchenko.radius.providers`, registered in `META-INF/services/org.keycloak.provider.Spi`) and the other modules implement them. A new provider must be listed in the matching `META-INF/services/` file or Keycloak will not load it.

| Module | Role |
|---|---|
| `radius-plugin` | core: UDP server, authentication, accounting, configuration; shades the `tinyradius-netty` fork (packet codec only) |
| `rad-sec-plugin` | `IRadiusServerProviderFactory`: RADIUS over TLS with mutual TLS; reuses the core handlers |
| `mikrotik-`, `cisco-`, `chillispot-radius-plugin` | `IRadiusDictionaryProviderFactory`: vendor dictionaries; Mikrotik also `IRadiusServiceProviderFactory` |
| `proxy-radius-plugin` | `IRadiusProxyProviderFactory`: asks an upstream server from `upstreams`; accept only if both accept |
| `radius-disconnect-plugin` | `IRadiusCOAProviderFactory`: Disconnect-Requests, JPA/Liquibase table `RADIUS_DM_SESSION`, a scheduled cleanup, and the REST API under `/realms/<realm>/radius` |
| `integration-tests` | Testcontainers: real Keycloak image with the built JARs, FreeRADIUS `radclient` as counterpart; only with `-Pit` |

### Rules that are easy to break

- **Providers are closed per session.** Keycloak calls `close()` on every provider at the end of each `KeycloakSession`. Handlers and servers are both factory and provider (`create()` returns `this`), so their `close()` must do nothing; shutting down belongs in `stop()` or the factory's `close()`. Keep per-request state out of their fields. The REST resource is the exception: a new instance per request. The session a server is started in is closed right after the start: look providers up on the starting thread, never from a Netty thread (a lookup while the session is being closed makes Keycloak fail to start, now and then).
- **Set the realm on the session context** before looking up users or sessions (Keycloak 26 refuses otherwise).
- **Integrity checks live in the guards, not in the library.** `radius/server/RadiusDatagramGuard` (UDP) and `RadSecFrameGuard` (TLS) run first on raw bytes: sender to `NasClient`, structure, Message-Authenticator, accounting Request Authenticator, duplicate cache (`RequestCache`), Status-Server, and signing of replies. `radius/wire` holds the byte-level code. A packet reaches the library decoder only after it passed.
- **A request without an answer is reported to the guard.** When a handler gives up (queue full, waited too long, failure, upstream did not confirm), it writes an `UnansweredRequest`, so the guard forgets the pending entry and the device's retry is handled as a new request.
- **Fail closed.** Rules that cannot be evaluated reject, configuration that would be open stops the start (`NasClientFactory`, `SecretPolicy`, `RadSecFactory`), an upstream that does not answer rejects. A client needs `realms` (`"*"` is the explicit "every realm"; a `NasClient` built without realms may use none), and a realm without brute force detection is not served unless `requireBruteForceDetection` is off.
- **Nothing from a packet is trusted as an address.** Client IP in events is the socket address; Disconnect-Requests go to the authenticated source address or `coaAddress`.
- **Values from packets go through `LogText.safe` before logging.** Never log packets, passwords or secrets, at any level. The plugin decodes packets itself (`RadiusDatagramCodec`, `RadSecCodec`), because the library's codecs dump every packet at debug level; do not put a library codec or handler that logs in a pipeline. Do not let the library write a packet either (`toByteBuf`, `toDatagram`, `encodeResponse`), or check the authenticator of an accounting request (`RadiusPacket.verify`): it leaves buffers that Netty keeps counting; `radius/wire/PacketBytes` writes packets, `RequestPasswords` checks.
- **Meters have fixed names and tags.** `radius/metrics/RadiusMetrics` registers them in Keycloak's global Micrometer registry (as Keycloak does with its own); they are counted at the choke points: `AbstractHandler.send`, `UnansweredRequest.signal`, `RequestExecutor` and `DropLog`. Never put a value from a packet in a name or a tag. A new meter goes in the README table, and a module whose tests reach these classes needs `micrometer-core` in test scope (`provided` is not inherited).
- **No network I/O inside a transaction.** Proxy calls and Disconnect-Requests are prepared in the transaction and run after it (`IUpstreamCall`, the `Runnable` from `IRadiusCOAProvider.logout`), through the shared client in `radius/client`.

### Access-Request flow

1. The guard accepts the datagram and attaches the `NasClient` (name, addresses, secret, realms, protocols).
2. `AbstractThreadRequestHandler` hands the request to `RequestExecutor`, a fixed pool with a bounded queue; when it is full, or the request waited more than 10 seconds, the request is dropped.
3. `AuthHandler` runs two transactions (`KeycloakModelUtils.runJobInTransaction`): the first decides, the reply is sent after it commits, the second (`afterAuth`) writes the event and feeds brute force detection with the final `AuthOutcome`.
4. `NasClientResolver` and `RadiusAuthProtocolFactory` select `PAPProtocol`, `CHAPProtocol` or `MSCHAPV2Protocol`, if the device allows it (PAP only by default; EAP is unsupported).
5. `RadiusRealmResolver`: realm attribute from a dictionary provider, then `user@realm`, then the first realm of the device, then the only realm with an enabled `radius` client. The device must be allowed to use it.
6. `AuthRequestInitialization` finds the client and user, refuses early (realm without brute force detection, disabled, pending required action, expired password, lockout via `LoginAttempts`, second factor RADIUS cannot use), collects candidate passwords (session passwords, RADIUS credential, opt-in service account secret) and stores an `IRadiusUserInfoGetter` on the session; later code reads it through `KeycloakSessionUtils`.
7. `AbstractAuthProtocol` verifies the password with OTP codes (validated and consumed through Keycloak's OTP provider and single-use store). `OTPPasswordFactory` works the codes out once per request (TOTP: the look around window in both directions, as Keycloak) and refuses a login whose code it cannot use up; a session password needs no code. Only PAP can check Keycloak, LDAP or Kerberos credentials; CHAP and MSCHAPv2 need a plaintext candidate.
8. `handlers/attributes` adds reply attributes from parent groups, roles, the user and authorization resources. `AttributeRuleEvaluator` evaluates `REJECT_`, `ACCEPT_`, `COND_` and `REJECT_RADIUS`, so **a correct password can still end in Access-Reject**. Attributes missing from the dictionary are dropped (trace log).
9. The proxy provider, if present, is asked, through `UpstreamLimit` (at most half of the request threads wait for upstream servers); of an upstream Access-Accept only the attributes under `replyAttributes` are merged, if that is set. Never pass a whole `VendorSpecificAttribute` to `RadiusPacket.addAttribute`: the library wraps it a second time; add its sub-attributes. Then `AcceptProof` adds the `Class` attribute to an Access-Accept.

### Accounting

`AccountingHandler` and `AccountingSessionManager` map Start/Stop to creating and removing Keycloak user sessions. A Start creates a session only with a valid `AcceptProof` (HMAC in `Class`, 5 minutes, same user and device; one proof starts one session, kept in Keycloak's single-use store) unless the device has `accountingRequiresLogin: false`. Updates and Stops only reach a session of the same device (note `RADIUS_DEVICE`). A failed request is not acknowledged. With `coa.useCoA` the disconnect plugin records the session and sends a Disconnect-Request when the Keycloak session ends: through `DisconnectQueue` (its own small pool, one request per session), and from a sweep every minute that one cluster node at a time runs (`ClusterProvider.executeIfNotExecuted` around the whole sweep).

### Configuration and secrets

`FileRadiusConfiguration` reads `radius.config` (JSON) from `$RADIUS_CONFIG_PATH`, else `$KEYCLOAK_PATH/config`, else `./config`; once, cached, and a missing or invalid file stops Keycloak. Models are in `models/file`, the validated runtime objects in `models` (`NasClient`, `RadSecClient`, `RadiusUpstream`). The README documents every setting; add new ones there and in `radius.config.example`.

`password/CredentialCipher` encrypts stored RADIUS passwords (AES-256-GCM, key from `RADIUS_CREDENTIAL_KEY` or `credentialEncryptionKey`); the key is required as soon as a device allows CHAP or MSCHAPv2.

## Tests

TestNG and Mockito. Most unit tests extend `AbstractRadiusTest` (`radius-plugin/src/test`, shared through the test-jar), which provides a mocked `KeycloakSession`, realm, client, user, realm keys and an in-memory single-use store (`SingleUseObjects`), and resets the mocks and static singletons (`RadiusConfigHelper`, `RadiusAuthProtocolFactory`, `RadiusHelper`, `DictionaryLoader`) before each method. `ModelBuilder` builds settings. JPA tests in `radius-disconnect-plugin` extend `AbstractJPATest`.

Integration tests extend `AbstractRadiusIT`; their realm and `radius.config` are in `integration-tests/src/test/resources`. For a security fix, write the integration test first and run it against the previous build to see it fail.

The integration run ends with a check of the Keycloak log (`ContainerLogCheck`, called when the environment stops; report in `integration-tests/target/keycloak-log-check.txt`). Keycloak runs with `TRACE` for the plugin and the library, and the run fails when the log holds a password or secret of the test run (also in hexadecimal or Base64), a token, a private key, an attribute with key material, a line that is not a log record, a control character, or an error or stack trace that is not listed as expected. So:

- a test that provokes an `ERROR` or a stack trace on purpose adds it to `EXPECTED` in `ContainerLogCheck`, with the test that causes it;
- a test client that sends a password or secret reports it with `LogSecrets.sent` (the existing clients do); secrets in the test resources are found by themselves;
- with `-Dit.test=...` the records that only a whole run produces are not required;
- `ContainerLogCheckIT` tests the check itself on logs written out in the test.

`UpgradeIT` starts this build on a database that 1.x has used: `resources/upgrade/keycloak-1x.sql`, a `pg_dump` made with the real 1.x (the `README.txt` next to it tells how), which `UpgradeEnvironment` loads into PostgreSQL. The test then does what `UPGRADING.md` tells an operator; change the two together. Its Keycloak log is checked like the others (`keycloak-upgrade-log-check.txt`).

### Load tests

`LoadLT` (package `load` of `integration-tests`, only with `-Pload`) runs against `LoadEnvironment`: Keycloak started with `start` on PostgreSQL, log at INFO, metrics on, limited to 2 processors. `LoadDriver` plays devices on virtual threads. The tests assert behaviour, never speed: right and authentic replies, meters that equal what the devices saw, and under overload dropped requests, a reachable Keycloak and recovery. Numbers go to `integration-tests/target/load-report.json`. The run ends with the same check of the Keycloak log. Classes are named `*LT` so the `-Pit` run does not pick them up.

`-Pweekly` runs the classes named `*WT` instead, in the same environment and in alphabetical order: `HostileWT` (packets the server must not act on, while other devices log in; `PacketThrower` sends them, and a container whose address `radius.config` leaves out plays the unknown sender), `RetransmitWT` (overload from devices that send again: a measurement for the length of the queue) and `SoakWT` (an hour in parts, with `LoadEnvironment.vitals()` between them: heap after a forced collection, Netty buffers, threads, files). They judge a series or a count, never a speed. A hostile scenario that needs a lockout uses the realm `radius-load-strict`; in `radius-load` the lockout is out of reach on purpose. A class in this module must not end in `Test`: the unit test run would pick it up.

## CI and releases

`.github/workflows/`: `ci.yml` (JDK 21 and 25, integration tests, load tests, distribution, image smoke test, examples), CodeQL, dependency review, Trivy, Scorecard, a weekly `keycloak-nightly.yml`, a weekly `load-weekly.yml` (`-Pweekly`; also on pull requests that change the load tests, with a short soak run; a failed scheduled run opens an issue), and `release.yml` on tags `v<plugin>-<keycloak>` (JARs with checksums, SBOM and attestation; signed multi-arch image on ghcr.io). A release needs its notes in `docs/release/<plugin version>.md`: that file becomes the text of the GitHub release, so links in it are absolute. A plugin version with a suffix (`2.0.0-rc1`) is published as a pre-release, without the image tag `latest`. Actions are pinned by commit SHA and workflows default to `permissions: contents: read`; keep it that way.

`Examples/` holds demonstration Node.js apps with realm files; CI only installs them from their lockfiles.
