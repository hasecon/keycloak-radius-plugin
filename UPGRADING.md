# Upgrading to 2.0

Version 2.0 is the first release of the maintained fork. It targets Keycloak 26.8 and is
**secure by default**: several things that 1.x accepted silently are now refused, either when
Keycloak starts or when a request arrives. Plan the upgrade as a change, not as a patch.

Everything below is a breaking change unless it says otherwise.

## Before you start

1. Upgrade Keycloak to the version in the release tag (`v2.0.0-<keycloak version>`).
2. Rewrite `radius.config` ([step 1](#1-rewrite-radiusconfig)). Keycloak does not start with
   a 1.x file.
3. Switch on brute force detection in every realm that RADIUS devices use
   ([step 3](#3-logins-that-are-now-rejected)). Without it every RADIUS login in that realm
   is refused.
4. Check your devices for Message-Authenticator support ([step 2](#2-message-authenticator)).
5. Check the attribute rules on roles and groups ([step 4](#4-attributes-and-rules)): group
   inheritance changed direction.
6. Test on a copy of the database first. The disconnect plugin changes its table when
   Keycloak starts; take a database backup. The upgrade is tested on a PostgreSQL database
   that 1.x has used, with a stored RADIUS password and with open and ended sessions, on one
   node. It is not tested on another database or in a cluster.

If something is refused, the Keycloak log says which setting or rule caused it.

## 1. Rewrite `radius.config`

### Devices are listed one by one

```json
"clients": [
  {
    "name": "office-switch",
    "addresses": ["192.0.2.10"],
    "sharedSecret": "<output of: openssl rand -base64 24>",
    "realms": ["my-realm"]
  }
]
```

| 1.x | 2.0 |
|---|---|
| top-level `sharedSecret` trusted every address | refused. List the devices under `clients`, or set `"allowAnyClient": true` to keep the old behaviour (not recommended) |
| `radiusIpAccess` | still read, with a deprecation warning. Move the entries to `clients` |
| any secret | at least 16 characters; `secret`, `radsec`, `testing123` and similar defaults, and placeholders such as `changeme`, are refused |
| the request chose the realm | a device can only use the realms listed for it; the first one is its default. Realm names are compared exactly, including upper and lower case. `realms` is required: Keycloak does not start with a client that has none. `"realms": ["*"]` allows every realm, as 1.x did, with a warning in the log |
| packets from unknown addresses were answered | dropped without an answer |
| PAP, CHAP and MSCHAPv2 everywhere | PAP only. Allow others per device: `"protocols": ["PAP", "MSCHAPV2"]` |

See the [README](README.md#configuration) for every setting.

### CHAP and MSCHAPv2 need an encryption key

These protocols need a RADIUS password that the server can read back. It is now stored
encrypted:

```bash
openssl rand -base64 32    # -> "credentialEncryptionKey", or the variable RADIUS_CREDENTIAL_KEY
```

- Keycloak does not start when a device allows CHAP or MSCHAPv2 and no key is set.
- RADIUS passwords stored by 1.x (plain text in the credential table) stay usable. With a
  key configured, such a password is encrypted the first time its user logs in over RADIUS.
  Passwords of users who do not log in stay as they are: to get rid of those plain text
  values too, give these users the required action "Update Radius Password", or remove the
  credential. Without a key (PAP only) nothing is rewritten.
- Back the key up outside the database. Without it the stored RADIUS passwords are lost and
  users must set them again.
- The action "Update Radius Password" is only registered when a device allows CHAP or
  MSCHAPv2. Remove it as pending required action from users in realms that use PAP only: a
  pending required action now blocks a RADIUS login.
- The RADIUS password must satisfy the realm password policy and expires with it. A password
  stored by 1.x has no date: its age counts from its first use under 2.0.
- Without a key no RADIUS password can be stored. A pending "Update Radius Password" is then
  skipped at a web login, with a warning in the log, instead of failing the login.
- MSCHAPv2 is refused when the Java runtime does not provide DES (it used to be accepted).
- Setting a RADIUS password is reported as the event `UPDATE_CREDENTIAL` with the detail
  `credential_type = radius-password` (or `UPDATE_CREDENTIAL_ERROR`). 1.x used
  `UPDATE_PASSWORD` and `UPDATE_PASSWORD_ERROR`, which Keycloak has deprecated. Adjust event
  listeners and the saved event types of the realm.

## 2. Message-Authenticator

To close the BlastRADIUS attack (CVE-2024-3596), an Access-Request without a valid
Message-Authenticator attribute is dropped, and every answer carries the attribute as its
first attribute.

Devices with firmware from before mid-2024 may not send it. In order of preference: update
the firmware; move the device to RadSec; or set `"requireMessageAuthenticator": false` for
that one client, on a network you trust. The log warns about every client with the setting
off.

## 3. Logins that are now rejected

A RADIUS login is rejected when:

- the realm or the RADIUS client in Keycloak is disabled (1.x only checked the user);
- the realm has brute force detection switched off (Realm settings, Security defenses).
  Without it Keycloak neither counts failed RADIUS logins nor locks an account, so a
  password could be guessed without limit. The login event names the cause. To serve such
  a realm anyway, set `"requireBruteForceDetection": false` at the top level of
  `radius.config`; the log warns at every start;
- the user is locked out by Keycloak's brute force detection. Failed RADIUS logins count
  towards the lockout, and the address in the event is the real sender address, no longer the
  `NAS-IP-Address` from the packet;
- the user has a pending required action, for example a temporary password;
- the Keycloak password has expired under the realm password policy;
- an OTP code is used a second time;
- the user has a security key (WebAuthn) as second factor and no OTP: RADIUS cannot ask for
  it, and accepting the password alone would skip the second factor;
- `otpWithoutPassword` is configured but the realm has no brute force detection, or the
  RADIUS client in Keycloak has OTP switched off. An OTP code alone is then not accepted.

When several realms have a RADIUS client and the request names none, the choice is no longer
arbitrary: the first realm of the device is used, or the request is refused.

## 4. Attributes and rules

- **Group inheritance.** A user gets the attributes of their groups and of the *parent*
  groups. 1.x gave them the attributes of the *subgroups*, so a member of `staff` received
  the rights of `staff/netadmins`. Review attributes that were placed on subgroups to reach
  the members of the parent.
- **`REJECT_RADIUS` on a user** now rejects (it was ignored).
- **Rules fail closed.** A `REJECT_`, `ACCEPT_` or `COND_` rule that names an attribute the
  dictionary does not know used to be skipped. Now a `REJECT_`/`ACCEPT_` rule rejects the
  request and a `COND_` rule leaves the attributes out. Check the log for
  `Rule ... names the RADIUS attribute` after the upgrade.
- Values are trimmed (`"a, b"` works), and reject rules are evaluated first whatever the
  order of the attributes.
- A service restriction passes when one of the listed services matches; an unknown service
  name no longer grants access.
- Login events show the final outcome. A request that the rules reject is logged as
  `LOGIN_ERROR`, no longer as a successful login.

## 5. Proxy

- An upstream Access-Reject, a timeout or a reply without a valid Message-Authenticator now
  gives Access-Reject. In 1.x the upstream answer was discarded and the user was accepted.
- When both accept, the attributes of the upstream Access-Accept are added to those of
  Keycloak (1.x discarded them). To limit what an upstream may add, list the attribute names
  for it: `"replyAttributes": ["Session-Timeout"]`. Without the setting everything is passed
  on; an empty list passes on nothing. Not a breaking change.
- Upstream servers move to `radius.config`:
  ```json
  "upstreams": [
    { "name": "campus", "address": "192.0.2.50", "sharedSecret": "..." }
  ]
  ```
  and roles or groups point at them with `RadiusProxyUpstream = campus`. The address must be
  a literal IP address.
- At most half of the request handlers wait for upstream servers at the same time, and at
  most half of those for one upstream. Beyond that the upstream is not asked: an
  Access-Request is rejected, and a warning names the upstream. An upstream that does not
  answer can therefore no longer stop logins that do not use it.
- The attributes `AccessRequestAddress`, `AccessRequestSecret`, `AccountingRequestAddress` and
  `AccountingRequestSecret` are no longer used. While one is still present, the login is
  rejected. Remove them: they hold a secret that every realm administrator can read.

## 6. Accounting

- An Access-Accept carries a 36-byte `Class` attribute. An Accounting Start only creates a
  Keycloak session when it echoes that attribute within 5 minutes, from the same device and
  for the same user. Devices do this by default (RFC 2865). For a device that does not, set
  `"accountingRequiresLogin": false` on that client; any user name it reports then creates a
  session, as in 1.x.
- One Access-Accept starts one session. A Start for another `Acct-Session-Id` with the same
  `Class` creates no session; a repeated Start for the same `Acct-Session-Id` is harmless.
  A device that opens several accounting sessions after one login (uncommon) needs
  `"accountingRequiresLogin": false`.
- A session is updated and stopped only by the device that started it: a record of another
  device with the same user and `Acct-Session-Id` changes nothing. The device is recognised
  by its `name` in `radius.config`; renaming a client leaves its open sessions to end by
  the session timeouts of the realm.
- A failed accounting request is not acknowledged; the device will retry.
- Accounting for a disabled realm, client or user is ignored.

## 7. Disconnect-Messages and the REST API

- The table of the disconnect plugin is migrated when Keycloak starts: the column with the
  shared secret is dropped, columns are widened (the user id to 255 characters, for users
  from a user federation), indexes are added and the foreign keys to Keycloak tables are
  removed.
- 1.x recorded the device of a session under its reverse DNS name. Sessions that are still
  open are rewritten once, at the first check after the upgrade: the name is looked up, and
  when `clients` names exactly that address for a device (an address that only lies inside a
  listed range does not count) the record gets that address and client. Other open sessions
  of 1.x cannot be disconnected; the log says how many.
- A Disconnect-Request is sent once, to the address the accounting came from or to the
  `coaAddress` of the client. The `NAS-IP-Address` in the packet is no longer used as
  destination, and reverse DNS is not consulted. Requests are sent by four threads; when
  devices do not answer and 256 requests wait, new ones are left to the check that runs
  every minute.
- In a cluster, one node at a time checks the sessions.
- Ended sessions are deleted after `coa.retention` (default `P30D`).
- A device can only end the sessions it started.
- REST API under `/realms/<realm>/radius/`:
  - access needs the client role `view-radius-sessions` or `manage-radius-sessions` on the
    RADIUS client. Realm roles no longer give access;
  - `logout` is a `POST` (it was a `GET`) and needs `manage-radius-sessions`;
  - `info` no longer returns the shared secret, and is paged with `first` and `max`.

## 8. RadSec

1.x accepted every TLS client, with any certificate or none. 2.0 requires mutual TLS:

```json
"radsec": {
  "useRadSec": true,
  "certificate": "...", "privateKey": "...",
  "trustedCertificates": "/path/ca.pem",
  "clients": [ { "name": "router1", "subjects": ["router1.example.org"], "realms": ["my-realm"] } ]
}
```

- `trustedCertificates` and at least one entry under `clients` are required. A device is
  matched on a subjectAltName (DNS name or IP address in any spelling; not the common name,
  no wildcards) or
  on a SHA-256 certificate fingerprint.
- Issue a client certificate to every device.
- TLS 1.3 and 1.2 with AEAD cipher suites only. Devices limited to TLS 1.0/1.1 or CBC suites
  can no longer connect.
- The fixed secret `radsec` works on the TLS listener only. It is refused as a UDP secret.
- A missing or unreadable certificate file stops Keycloak at start (it used to fail at the
  first connection).
- New settings: `port`, `idleTimeoutSeconds`, `maxConnections`.
- Not available: certificate revocation checks and Disconnect-Messages to RadSec devices.

## 9. Session passwords and service accounts

- The session password of the `oidc-radius-password` mapper is no longer added to access
  tokens. Read it from the ID token or the userinfo endpoint. It is valid for at most 5
  minutes and 24 characters long.
- A service account's client secret is accepted as RADIUS password only when the client has
  the attribute `radius.serviceAccountPassword` set to `true`.

## 10. Load

Requests are handled by a fixed number of threads with a bounded queue. Under overload,
requests are dropped (the device retries) instead of exhausting Keycloak; a request that
waited more than 10 seconds is dropped too, because the device has given up on it by then.
Duplicate requests are answered from a cache for 30 seconds (RFC 5080). Status-Server
requests are answered.

## 11. Packaging

| 1.x | 2.0 |
|---|---|
| Maven `com.github.vzakharchenko` on Maven Central | `io.github.hasecon`; JARs on GitHub Releases with checksums, SBOM and build attestation. Java package names are unchanged |
| `keycloak-radius.zip` with a ready-made configuration | provider JARs only. A `radius.config.example` is provided; its placeholder secret is refused |
| image `vassio/keycloak-radius-plugin`, configured with `RADIUS_*` variables | `ghcr.io/hasecon/keycloak-radius-plugin`, signed; configuration only through a mounted `radius.config`. The image does not start without it. See [docker/README.md](docker/README.md) |
| `radius-theme` admin theme | removed. It targeted the admin console that Keycloak dropped in version 21. Set the admin theme of realms that still name `radius` back to `keycloak`. Its OTP switch for the RADIUS client set the client attribute `radius.OTP`, which still works: see [OTP](README.md#otp) |
| WildFly `cli/` scripts | removed |

## 12. For developers of extensions

- Build from the repository root with `./mvnw`; there is one root POM.
- `IRadiusProxyProvider.proxy(session, ctx, answer)` is replaced by
  `prepare(session, ctx)`, which returns an `IUpstreamCall`; the call runs outside the
  database transaction and its result decides the answer. Proxy endpoint providers return the
  name of an upstream instead of an address and a secret. `IUpstreamCall.upstream()` names
  the server that is asked; calls are limited per name.
- `IRadiusCOAProvider.logout(...)` returns a `Runnable` with the network part of the work,
  which the caller runs after the transaction has been committed.
- `RadiusClusterAwareScheduledTaskRunner` is removed.
- `IRadiusServerProvider` has a `stop()` method; the `coa` client package
  (`RadiusCoAClient` and its helpers) is replaced by `radius.client`.
- Providers that are both factory and provider must make `close()` a no-op: Keycloak closes
  every provider at the end of each session.
- `RadiusHelper.getServiceMap0()` is replaced by `setServiceMap(...)` for tests.

## 13. Debug logging

`DEBUG` for `org.tinyradius` no longer shows the packets that arrive: the library's codec
is not used any more, because it wrote every attribute of a packet to the log as the device
sent it. Use `--log-level=INFO,com.github.vzakharchenko:DEBUG`; it shows the kind of each
packet, its identifier and the peer. To see the content of packets, capture them on the
network (`tcpdump`, Wireshark with the shared secret).

## The examples

The applications in [Examples/](Examples/README.md) are updated for these changes (ID token
instead of access token, no pending "Update Radius Password" action, pinned dependencies).
They send the Message-Authenticator attribute with their own small RADIUS client, so they
work with the default settings. Their realm files contain known passwords and are for
demonstration only.
