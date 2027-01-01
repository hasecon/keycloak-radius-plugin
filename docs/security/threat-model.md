# Threat model

Scope: the provider JARs of version 2.0 running inside Keycloak 26.8, and the container
image. Method: STRIDE per trust boundary. "Finding" refers to the 2.0 code review; the status
of every finding is in [asvs-5.0-l2.md](asvs-5.0-l2.md#findings-of-the-20-code-review).

## System

```mermaid
flowchart LR
  user([User]) -- password, OTP --> nas[NAS device<br>switch, AP, VPN]
  nas -- "1 RADIUS/UDP 1812, 1813" --> plugin
  nas -- "2 RadSec/TLS 2083" --> plugin
  subgraph keycloak [Keycloak JVM]
    plugin[RADIUS plugin] -- "3 SPI calls" --> core[Keycloak core]
  end
  core -- "4" --> db[(Database)]
  core -- "4" --> ldap[(LDAP / Kerberos)]
  plugin -- "5 RADIUS/UDP" --> upstream[Upstream RADIUS]
  plugin -- "6 Disconnect-Request/UDP" --> nas
  admin([Administrator, API client]) -- "7 HTTPS, bearer token" --> core
  file[/radius.config/] -- "8 read at start" --> plugin
```

| # | Boundary | Authenticated by |
|---|---|---|
| 1 | NAS to plugin, UDP | source address in `clients`, shared secret, Message-Authenticator (HMAC-MD5) |
| 2 | NAS to plugin, TLS | mutual TLS; client certificate matched to `radsec.clients` |
| 3 | plugin to Keycloak core | same process; the plugin runs with all rights of Keycloak |
| 4 | Keycloak to database and directories | Keycloak configuration (outside the plugin) |
| 5 | plugin to upstream RADIUS | shared secret from `upstreams`, Message-Authenticator on request and reply |
| 6 | plugin to NAS, CoA | shared secret of the client; destination from configuration or the authenticated source address |
| 7 | REST API | Keycloak bearer token with a client role on the RADIUS client |
| 8 | configuration file | file system permissions |

### Assets

- User credentials in transit: passwords, OTP codes, session passwords
- Stored credentials: Keycloak password hashes (Keycloak's), RADIUS passwords (encrypted, only
  when CHAP/MSCHAPv2 is used)
- Shared secrets, the RadSec private key and the credential encryption key
- The decision "this user may use the network" and the reply attributes (VLAN, group, rate)
- Availability of Keycloak itself, which usually serves more than RADIUS

### Attackers considered

- **A1** Somebody on a network that can reach the RADIUS ports, without a secret
- **A2** Somebody on the path between a NAS and Keycloak (can read and modify packets)
- **A3** A user with a valid account who wants more than their rights
- **A4** A compromised or malicious NAS that knows its own secret
- **A5** A realm administrator who is not a server administrator
- **A6** Somebody who tampers with the software supply chain

## Threats and measures

### 1. RADIUS over UDP

| STRIDE | Threat | Measure | Finding |
|---|---|---|---|
| S | A1 sends requests as a NAS | Packets from addresses outside `clients` are dropped without an answer. A known address still needs the secret: the Message-Authenticator is verified on raw bytes before any other work | K4, H10 |
| S | A2 forges an Access-Accept from a Reject (BlastRADIUS, CVE-2024-3596) | Message-Authenticator required on requests and placed first in every reply | K4 |
| S | A4 authenticates users of a realm it should not serve | A device is bound to its `realms`; another realm in the request is refused. The setting is required; every realm (`"*"`) has to be asked for and is reported at start | H10 |
| T | A2 modifies a request or reply | HMAC-MD5 over the whole packet (requests), Response Authenticator and Message-Authenticator (replies) | K4 |
| R | A NAS spoofs `NAS-IP-Address` to mislead the audit trail | Events record the real socket address | (medium) |
| I | A2 reads the password | PAP hides it only with MD5 and the shared secret. **Residual risk R1** | |
| I | A1 learns whether a user exists | Unknown user, wrong password and locked account all give the same Access-Reject | |
| D | A1 floods the port | Unlisted senders are dropped after a table lookup; work happens on a bounded pool with a bounded queue, and a request that waited too long is dropped; duplicates are answered from a cache; warnings about dropped packets are capped per minute | H8 |
| D | An upstream server does not answer and holds every request thread | At most half of the threads wait for upstream servers, and half of those for one upstream; beyond that the request is rejected without asking | H8, H11 |
| D | A3 locks out other users by guessing their passwords | Keycloak's lockout applies as configured for the realm. **Residual risk R5**. A sender without the shared secret cannot: requests with a wrong Message-Authenticator are dropped before they count, and a repeated request counts once (`HostileWT`) | K3 |
| E | A3 guesses passwords or OTP codes | Keycloak brute force detection is consulted and fed, and a realm without it is not served (unless `requireBruteForceDetection` is switched off); OTP codes are single use, and a login that needed a code is refused when that code cannot be used up; OTP without password needs lockout | K3, K8, H5 |
| E | A3 bypasses a restriction through a rule that fails open | Rules fail closed; reject rules are evaluated first | H2, H3, H4 |
| E | A3 inherits rights of a subgroup | Inheritance goes from parent groups to members only | K2 |
| E | A disabled or half-enrolled account logs in | Disabled realm, client and user, pending required actions, expired passwords and security-key-only accounts are refused | H1, H6 |

### 2. RadSec

| STRIDE | Threat | Measure | Finding |
|---|---|---|---|
| S | A1 connects as a NAS | Client certificate required, chained to the configured CA, and matched to a listed subjectAltName or fingerprint | K5 |
| T, I | A2 reads or changes traffic | TLS 1.3/1.2 with AEAD suites and forward secrecy | K5 |
| S | The well-known secret `radsec` is used over UDP | It is accepted on the TLS listener only and refused by the secret policy elsewhere | H14 |
| D | A1 opens many connections, or sends partial frames | Connection limit, idle timeout, length-checked framing; a malformed packet closes the connection | H12 |
| S | A stolen device certificate keeps working | No CRL/OCSP. **Residual risk R6** | |

### 3 and 4. Inside Keycloak

| STRIDE | Threat | Measure | Finding |
|---|---|---|---|
| I | The database is read (backup, SQL injection elsewhere, DBA) | No shared secrets in the database. RADIUS passwords are encrypted with a key that is not in the database. Keycloak passwords remain hashed by Keycloak | H15 |
| I | A session password leaks through a token | Not in access tokens; 5 minutes; single purpose | H9 |
| T | Half-finished state after an error | The answer is sent after the transaction commits; failed accounting is not acknowledged | (medium) |
| E | A request runs with the state of another request | Handlers keep no per-request state; the REST resource is created per request | K6 |
| D | A slow database or LDAP stalls Keycloak | Bounded pool; network calls to devices and upstreams happen outside transactions | H8 |

### 5. Upstream proxy

| STRIDE | Threat | Measure | Finding |
|---|---|---|---|
| E | The upstream rejects but the user is accepted | Accept only if Keycloak and the upstream both accept; timeout and invalid replies reject | K1 |
| S | A2 forges the upstream's reply | Reply must carry a valid Message-Authenticator and match a pending request | K4, H11 |
| E | A compromised or misconfigured upstream server hands out rights (an administrator group, a VLAN) in its Access-Accept | Optional `replyAttributes` per upstream lists the attributes that may reach the device; without it every attribute is passed on. **Residual risk R11** | (review) |
| E, I | A5 points the proxy at a server of their own, or reads the upstream secret | Upstreams (address and secret) are in `radius.config`; realm data only names one | (phase 4.10) |

### 6. Disconnect-Messages

| STRIDE | Threat | Measure | Finding |
|---|---|---|---|
| S, I | A4 makes Keycloak send signed packets to a host of its choice | Destination is the authenticated source address or the configured `coaAddress`, never `NAS-IP-Address` or DNS. One exception: open sessions recorded by 1.x hold a DNS name, which is looked up once after the upgrade and only used when `clients` names exactly that address for a device (an address inside a listed range is not enough). The answer to a Disconnect-Request is authenticated by its Response Authenticator; Message-Authenticator is optional there (RFC 5176) | H16 |
| D | Devices that do not answer Disconnect-Requests hold Keycloak's threads | Requests are sent by a small pool of their own with a bounded queue, one at a time per session; in a cluster one node checks the sessions | (medium) |
| T | A4 ends sessions of another device, or creates sessions for arbitrary users | A device can only end its own sessions; an Accounting Start needs the proof of a recent login by that user through that device, and one proof starts one session. An accounting record only updates or ends a session that the same device started | (medium) |
| I | Shared secrets in the session table | Column removed | H15 |

### 7. REST API

| STRIDE | Threat | Measure | Finding |
|---|---|---|---|
| I | An API user reads the shared secret | The secret is no longer in any answer | K7 |
| E | Any realm role gives access; sessions are ended with a GET (CSRF, link prefetch) | Client roles on the RADIUS client; `logout` is a POST and needs the manage role | K6, K7 |

### 8. Configuration and supply chain

| STRIDE | Threat | Measure | Finding |
|---|---|---|---|
| S | A default or example secret is in use | Start is refused for known defaults, placeholders and short secrets; the image and the release contain no configuration | H13, H14 |
| T | A6 changes a dependency, a build action or the base image | Actions pinned by commit, images by digest, lockfiles for the examples; SBOM, build attestation and image signature per release; dependency review, CodeQL, Trivy, Scorecard | H13 |
| I | Secrets in logs, or log records forged by a packet | Packets and secrets are not logged, at any log level; values from packets are sanitised before logging. The log of the integration tests, at `TRACE`, is searched after every run | H12, L4 |

## Residual risks

These are known and accepted. An organisation that uses the plugin should record them in its
own risk register.

| | Risk | Why it remains | What to do |
|---|---|---|---|
| R1 | RADIUS over UDP protects passwords with MD5 and one shared secret. Somebody who records traffic can attack a weak secret offline and then read every PAP password | Inherent to the protocol | Use RadSec. Otherwise: random secrets of 24 characters or more, one per device, on a management network |
| R2 | CHAP and MSCHAPv2 are weak (MD5; MD4 and DES), and need a recoverable password for every user | Inherent to the protocols; off by default | Use PAP inside RadSec or a tunnel. If unavoidable, limit them to the devices that need them and protect the encryption key |
| R3 | The OTP code is appended to the password in one message; there is no Access-Challenge and no EAP. Phishing-resistant factors (WebAuthn) cannot be used over RADIUS | Not implemented | Use OTP, and device or network controls, for RADIUS; use WebAuthn for web logins |
| R4 | The plugin authenticates next to Keycloak's own authentication flows. A control added to a browser flow (a new authenticator, a conditional policy) does not apply to RADIUS automatically | By design of the SPI | The integration tests check the controls listed above. Review RADIUS behaviour when you change the flows |
| R5 | Lockout lets an attacker lock a known user out of RADIUS and of the web login | Trade-off of brute force protection | Tune Keycloak's lockout (temporary, with wait increments) |
| R6 | No revocation check for RadSec client certificates | Not implemented | Short-lived certificates; remove a device from `radsec.clients` and restart |
| R7 | The RADIUS packet codec is the `tinyradius-netty` fork 1.1.4.1 from 2021, which is no longer maintained | Migration to the maintained library is a rewrite, see [radius-conformity.md](radius-conformity.md#radius-library) | Integrity checks, limits and framing do not rely on the library; they are in the plugin's own guard, which runs first |
| R8 | A compromised NAS can try passwords for the users of its realms, and sees the passwords users type | A NAS is trusted for its realms | Bind devices to realms; lockout limits guessing; use RadSec certificates per device |
| R9 | The plugin runs inside Keycloak with full access to it. A flaw in the plugin is a flaw in the identity provider | By design of Keycloak extensions | Keep it updated; expose the RADIUS ports only to the devices |
| R10 | Three Node.js examples use `keycloak-connect`, which brings in `elliptic`: a known vulnerability of low severity and no fix | Upstream package | Demonstration only; never deploy them |
| R11 | Without `replyAttributes` an upstream RADIUS server can add any attribute to an Access-Accept of a user it is asked about | The default passes everything on, as devices with an existing proxy set-up expect | Set `replyAttributes` for every upstream |
| R12 | A session password is accepted without an OTP code, and a remaining password credential works over RADIUS in a realm whose browser flow is passwordless | RADIUS runs next to the browser flows (R4); the session password comes from a browser login that asked for the second factor | Do not hand out session passwords where that is not wanted; remove password credentials of passwordless users |

## Out of scope

Keycloak itself, its database and directories; the NAS devices; the security of the network
between them beyond what is stated above.
