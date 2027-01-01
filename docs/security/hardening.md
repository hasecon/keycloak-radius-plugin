# Hardening guide

For administrators who run the plugin in production. The defaults of 2.0 are safe; this
guide lists the choices that remain yours. Items marked **must** close a real attack path.

## 1. Network

- **Must:** expose the RADIUS ports (UDP 1812, 1813; TCP 2083) only to your network devices,
  with a firewall. RADIUS over UDP does not belong on the internet.
- Put RADIUS traffic on a management network or VLAN. Anybody who can record it can attack
  the shared secret offline.
- Devices that reach Keycloak over a network you do not control: RadSec only, or a VPN.
- If you send Disconnect-Messages, allow UDP 3799 (or the device's CoA port) from Keycloak to
  the devices only.
- In containers, make sure the plugin sees the real source address of each device (host
  networking or a routed network), see [docker/README.md](../../docker/README.md#production).

## 2. `radius.config`

- **Must:** one entry under `clients` per device or per small group of identical devices,
  with its own secret. A shared secret that every device knows makes every device a way to
  impersonate the others.
- **Must:** generate secrets, do not invent them: `openssl rand -base64 24`. The plugin
  refuses secrets under 16 characters and known defaults, but cannot judge a human-chosen
  phrase.
- Keep `addresses` as narrow as possible; avoid large ranges and never use `0.0.0.0/0`
  outside a test.
- Bind every device to its `realms`. The setting is required; `["*"]` (every realm, also the
  master realm and realms that are added later) is for a test or development machine.
- Leave `allowAnyClient` off.
- Leave `requireMessageAuthenticator` on. For a device that cannot send the attribute:
  update its firmware, or move it to RadSec. Switching the requirement off re-opens
  BlastRADIUS for that device.
- Leave `accountingRequiresLogin` on unless a device demonstrably does not echo `Class`.
  With it, one login starts one session.
- The file contains secrets: owner the Keycloak user, mode `0600` (or a read-only secret
  mount; `0640` with a group that only Keycloak is in). Keep it out of version control and
  out of images. The log warns at start when every account can read the file or when
  others than its owner can change it; it does not stop the start, because a container
  platform may mount the file with other rights than it has on a server.
- Changes need a restart. After a restart, read the start-up warnings: they list every
  client with a weakened setting.

## 3. Protocols

- Use **PAP**, preferably inside RadSec. With PAP Keycloak verifies the real password, with
  its hashing, its policies and federation.
- Avoid **CHAP and MSCHAPv2**. They are cryptographically weak and force a second, recoverable
  password per user. If a device supports nothing else:
  - allow them for that device only (`"protocols": ["MSCHAPV2"]`);
  - **must:** supply the encryption key through `RADIUS_CREDENTIAL_KEY` from a secret store,
    not in the database and preferably not in the file;
  - back the key up; rotate it only together with a reset of the RADIUS passwords.
- EAP is not supported. For WPA-Enterprise use a RADIUS server that terminates EAP and
  proxies to this one, or another product.

## 4. RadSec

- **Must:** use a private CA that issues certificates only to your RADIUS devices as
  `trustedCertificates`. A public CA would let any holder of a certificate from that CA pass
  the first check.
- List each device under `radsec.clients` by subjectAltName or by fingerprint. Fingerprints
  pin one certificate; names survive renewal.
- One certificate per device, with a short lifetime (a year or less). There is no revocation
  check: to revoke a device, remove it from `clients` and restart.
- Protect the server's private key file like `radius.config`.
- Set `maxConnections` a little above the number of devices.

## 5. Keycloak realm

- **Must:** switch on brute force detection (Realm settings > Security defenses). Without it
  RADIUS logins could be guessed without limit, so the plugin refuses every login in such a
  realm. Prefer temporary lockout with increasing wait times; permanent lockout lets an
  attacker disable accounts. Leave `requireBruteForceDetection` on.
- A user of a realm with a passwordless browser flow can still log in over RADIUS with a
  password that the account has: RADIUS does not run the browser flow. Remove the password
  credential of such users, or do not bind devices to that realm.
- A session password (from a login in the browser) is accepted without an OTP code: the
  second factor was asked in the browser. Leave the feature off (no session password mapper
  on the client) where that is not wanted.
- Set a password policy (length first; a deny list) for the realm. It also applies to RADIUS
  passwords.
- Require OTP for users who log in to network equipment or VPN. `otpWithoutPassword` makes a
  six-digit code the only factor: leave it empty unless a device cannot send more.
- Switch on "Save events" for login events, or forward them, see
  [audit-events.md](audit-events.md).
- Give the client roles `view-radius-sessions` and `manage-radius-sessions` on the RADIUS
  client only to the service accounts that need the REST API.
- Do not set `radius.serviceAccountPassword` on a client unless a backend really logs in over
  RADIUS with its client secret.
- Keep the lifetime of the session-password mapper short and request it only in the
  application that needs it.

## 6. Attributes and rules

- Put access-granting attributes (admin groups, VLANs) on roles or groups that few people can
  assign. Anyone who can edit a user, role or group can change that user's network rights.
- After changing rules, test with a real request. A rule with a typing error rejects (it does
  not grant), and the log names it.
- Remember that a user inherits from parent groups.
- Define proxy upstreams by literal IP address, with their own secret.
- Give every upstream `replyAttributes`: the attributes of its Access-Accept that may reach
  the device. Without the list an upstream can add any attribute, for example an
  administrator group; an empty list lets it only accept or reject.

## 7. Keycloak and the host

- Run Keycloak in production mode (`start`), with TLS or behind a TLS-terminating proxy, and
  with a real database. Follow the Keycloak
  [production guide](https://www.keycloak.org/server/configuration-production).
- Run the plugin release that matches the Keycloak version exactly, and update both
  together. Watch the repository's releases and security advisories.
- Verify what you install: checksums and attestation for the JARs, the cosign signature for
  the image. Deploy the image by digest.
- Install only the plugin JARs you use. Without `rad-sec-plugin`, `proxy-radius-plugin` or
  `radius-disconnect-plugin` that functionality does not exist.
- Do not open the Java debug port, and do not run `start-dev`, in production.
- Forward logs to another system and keep clocks synchronised (NTP).
- Switch on the metrics of Keycloak (`--metrics-enabled=true`) and collect them. The plugin
  adds its own, see [Metrics](../../README.md#metrics). Alert on
  `keycloak_radius_requests_dropped_total` (the server is saturated) and on
  `keycloak_radius_packets_refused_total` (packets from senders that are not configured, or
  with a wrong secret). Keep the management port that serves them off the networks of the
  devices.
- To look for a fault, raise the log level of the plugin only:
  `--log-level=INFO,com.github.vzakharchenko:DEBUG`. It shows which packets arrive and what
  is answered, without their content. Lower it again afterwards: user names and addresses
  of every login are in that log.

## 8. Check your configuration

```bash
# a request without Message-Authenticator must get no answer
echo 'User-Name=someone,User-Password=x' | radclient -t 2 -r 1 <keycloak>:1812 auth '<secret>'

# from an address that is not listed: no answer, and a "dropped" warning in the log
# with a wrong password several times: the account locks, and a correct password is then rejected
# RadSec without a client certificate must fail the handshake
openssl s_client -connect <keycloak>:2083 </dev/null
```

Older `radclient` versions send no Message-Authenticator unless you add
`Message-Authenticator=0x00` to the attributes; newer ones always send it.

## Checklist

- [ ] RADIUS ports reachable from the devices only
- [ ] One client and one generated secret per device; realms bound, no `"*"`
- [ ] No client with `requireMessageAuthenticator: false`, or each one documented
- [ ] PAP only, or the legacy protocols limited to named devices with the key in a secret store
- [ ] RadSec with a private CA where devices support it
- [ ] Brute force detection on in every realm with a RADIUS client; `requireBruteForceDetection` not switched off
- [ ] `replyAttributes` set for every proxy upstream
- [ ] Events saved or forwarded; alerts on dropped packets and lockouts
- [ ] Metrics collected; alerts on dropped requests and refused packets
- [ ] `radius.config` and key files readable by Keycloak only (no start-up warning about its permissions); backed up
- [ ] Plugin and Keycloak versions match; update process agreed
- [ ] Residual risks from the [threat model](threat-model.md#residual-risks) recorded in your
      own risk register
