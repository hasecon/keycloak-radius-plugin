# Audit events and logging

The plugin reports through two channels: Keycloak **events** (stored and forwarded by
Keycloak's event listeners) and the Keycloak **server log** (category
`com.github.vzakharchenko`).

## Keycloak events

Switch on "Save events" for the realm (Realm settings > Events), or forward events with an
event listener, to keep them. All RADIUS events carry these details:

| Detail | Value |
|---|---|
| `RADIUS` | `Radius connection` |
| `RADIUS_HOST` | the address the packet really came from (the socket address) |
| `RADIUS_MESSAGE` | what happened, in words |

The event's IP address is the same socket address. It is not taken from `NAS-IP-Address`,
which the device chooses itself.

| Event | Error | When |
|---|---|---|
| `LOGIN` | | Access-Accept was sent. Logged after the attribute rules and the upstream proxy have agreed, so it is the final outcome |
| `LOGIN_ERROR` | `invalid_user_credentials` | wrong password or OTP code |
| `LOGIN_ERROR` | `access_denied` | the password was right, but an attribute rule (`REJECT_`, `ACCEPT_`, `REJECT_RADIUS`) or the upstream RADIUS server rejected |
| `LOGIN_ERROR` | `Login to RADIUS <user> refused: <reason>` | refused before the password was checked. Reasons: brute force detection is off for the realm, user does not exist, user is disabled, user has a pending required action, password has expired, locked out, second factor that RADIUS cannot use. The reason is only in the event; the device receives the same Access-Reject in every case |
| `LOGIN_ERROR` | `No enabled client with the radius protocol was found` | the realm has no enabled RADIUS client |
| `UPDATE_CREDENTIAL` | | a user set their RADIUS password (required action). The detail `credential_type` is `radius-password` |
| `UPDATE_CREDENTIAL_ERROR` | `password_missing`, `password_confirm_error`, `password_rejected` | the new RADIUS password was refused; `password_rejected` has the policy reason |
| `LOGOUT_ERROR` | `radius_disconnect_refused` | a device answered a Disconnect-Request with a NAK |

Keycloak itself adds the lockout events (`USER_DISABLED_BY_TEMPORARY_LOCKOUT` and
`USER_DISABLED_BY_PERMANENT_LOCKOUT`) when failed RADIUS logins trigger brute force
detection, and the session events when a session ends.

Not an event: requests that are dropped before authentication (next section), and accounting
requests. Sessions created by accounting are visible as user sessions in the admin console.

## Server log

Messages worth alerting on. Repeats are rate limited where an attacker controls the rate.

| Level | Message starts with | Meaning |
|---|---|---|
| WARN | `RADIUS packet from <address> dropped: <reason>` | Reasons: the sender is not listed under `clients`; wrong Message-Authenticator; wrong Request Authenticator; it is malformed. Logged once a minute per address and at most 20 times a minute in total, the rest at debug level; a line `<n> more RADIUS packets from other senders were dropped` gives the number that was left out. A wrong authenticator usually means a secret mismatch; from an unknown address it can be probing |
| WARN | `RADIUS packet from <address> cannot be read` / `RADIUS reply to <address> cannot be written` | a packet passed the integrity checks but is not valid RADIUS, or an answer does not fit in a packet (too many reply attributes) |
| WARN | `RADIUS request to <address> failed: <reason>` | a Disconnect-Request or a request to an upstream server could not be sent; `PortUnreachableException` means that nothing listens on that port |
| WARN | `RADIUS client "<name>" asked for realm ...` | a device tried a realm it is not bound to |
| WARN | `RADIUS login refused: realm ... is disabled` | |
| WARN | `Accounting ... ignored` / `Accounting Start ... creates no session` | accounting for an unknown or disabled realm, client or user, without proof of a login, or with a proof that already started another session |
| WARN | `MSCHAPv2 needs an MS-CHAP-Challenge of 16 bytes ...` | a request with MSCHAPv2 attributes of the wrong length was refused |
| WARN | `Rule ... names the RADIUS attribute ... which is not in the dictionary` | a rule could not be evaluated and was treated as a refusal: fix the attribute name |
| WARN | `otpWithoutPassword is ignored for realm ...` | the realm has no brute force detection |
| WARN | `RadSec connection from <address> refused` / `closed` | no or unknown client certificate, connection limit, malformed packet |
| WARN | `RADIUS requests are being dropped: ...` | overload or a flood: all handlers are busy, or requests wait longer than 10 seconds. Logged at most every 10 seconds |
| WARN | `upstream RADIUS server "<name>" is not asked` | too many requests already wait for an upstream answer; the requests are rejected. Check that the upstream is reachable |
| WARN | `RADIUS client "<name>": its first realm in radius.config, ..., does not exist` | a realm name under `clients` is misspelled (names are case sensitive) |
| WARN | `RADIUS reply to <address> is not sent` | RadSec: a reply belonged to an older request with the same identifier |
| WARN | `Disconnect-Requests wait for devices that do not answer` | the queue of Disconnect-Requests is full; new ones wait for the check that runs every minute |
| WARN | `RADIUS session ... cannot be disconnected` | its device is no longer under `clients` or has no usable address |
| WARN | `"Update Radius Password" is skipped for user ...` | the action is pending but no encryption key is configured |
| ERROR | `the RADIUS password of ... cannot be used` | a stored RADIUS password cannot be decrypted: wrong or missing encryption key |
| WARN (start) | `client "<name>" does not require Message-Authenticator` | a client is open to BlastRADIUS |
| WARN (start) | `client "<name>" may authenticate against every realm` | a client has `"realms": ["*"]`, or comes from `radiusIpAccess` or `allowAnyClient` |
| WARN (start) | `"requireBruteForceDetection" is off` | realms without brute force detection are served |
| WARN (start) | `... holds the shared secrets and has the permissions ...` | `radius.config` can be read by every account, or changed by others than its owner |
| WARN (start) | `client "<name>" allows a legacy protocol` | CHAP or MSCHAPv2 is allowed |
| WARN (start) | `"allowAnyClient" is on` | every address that knows the secret is trusted |
| ERROR (start) | `radius.config: ...` | the configuration was refused; Keycloak does not start |

## What is never logged

Passwords, OTP codes, shared secrets, encryption keys and packet contents. User names and
session ids from packets are stripped of control characters and cut to 128 characters before
they are logged, so a crafted name cannot forge log lines.

This holds at every log level. With `DEBUG` for `com.github.vzakharchenko` the log names the
kind of each packet, its identifier and the peer (`Access-Request 17 received from ...`), not
its attributes. The RADIUS library is not in a position to log packets either: the plugin
decodes them itself (`RadiusDatagramCodec`, `RadSecCodec`).

The build checks it. The integration tests run with `TRACE` for the plugin and the library,
send line breaks in user names and attributes, and afterwards read the whole Keycloak log
(`ContainerLogCheck`): the build fails on a password or secret of the test run (as text, in
hexadecimal or in Base64), a token, a private key, an attribute with key material, a line
that is not a log record, a control character, or an error or stack trace that no test
provokes on purpose. The report is `integration-tests/target/keycloak-log-check.txt`.

## Recommendations

- Forward the server log and the events to a system outside the Keycloak host.
- Keep clocks synchronised; the `Class` proof and OTP codes depend on time. Configure a
  log format with a time zone offset or UTC (Keycloak's default pattern has none), for
  example JSON logging.
- Alert on a rise in `LOGIN_ERROR` per device (`RADIUS_HOST`), on lockout events, and on
  dropped packets from addresses that are not yours.
