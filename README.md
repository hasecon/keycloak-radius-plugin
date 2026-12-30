# Embedded RADIUS server for [Keycloak](https://www.keycloak.org/)

[![CI](https://github.com/hasecon/keycloak-radius-plugin/actions/workflows/ci.yml/badge.svg)](https://github.com/hasecon/keycloak-radius-plugin/actions/workflows/ci.yml)

A set of Keycloak provider JARs that run a RADIUS server inside Keycloak, so network devices
(switches, Wi-Fi controllers, VPN gateways, hotspots) authenticate users against Keycloak.

> [!IMPORTANT]
> This is the maintained fork of the archived project
> [vzakharchenko/keycloak-radius-plugin](https://github.com/vzakharchenko/keycloak-radius-plugin).
> Version 2.0 is secure by default and **not** a drop-in replacement for 1.x: read
> [UPGRADING.md](UPGRADING.md) before you replace an existing installation.

| | |
|---|---|
| Keycloak | 26.8 (the exact version is `keycloak.version` in [pom.xml](pom.xml)) |
| Java | 21 or 25 |
| Reporting a vulnerability | [SECURITY.md](SECURITY.md) |
| Security documentation | [docs/security/](docs/security/README.md) |

## Features

- RADIUS authentication (PAP by default; CHAP and MSCHAPv2 per device, opt-in) and accounting
  over UDP, and [RADIUS over TLS (RadSec)](keycloak-plugins/rad-sec-plugin/README.md) with
  mutual TLS
- Passwords are checked by Keycloak, including LDAP and Kerberos federation (PAP only)
- [OTP](#otp) (TOTP/HOTP) appended to the password; codes cannot be reused
- Keycloak brute force detection applies to RADIUS logins
- Message-Authenticator required and sent (BlastRADIUS, CVE-2024-3596)
- RADIUS reply attributes from [roles, groups, users and authorization
  resources](#radius-attributes), with conditions and reject rules
- A device is listed with its own addresses, secret, realms and protocols
- Accounting Start/Stop is mapped to Keycloak user sessions
- [Disconnect-Message](keycloak-plugins/radius-disconnect-plugin/README.md) when a Keycloak
  session ends, and a small REST API for the active RADIUS sessions
- [Proxy](keycloak-plugins/proxy-radius-plugin/README.md) to an upstream RADIUS server
- Dictionaries for [MikroTik](keycloak-plugins/mikrotik-radius-plugin/README.md), Cisco and
  ChilliSpot, and your own [dictionary file](#custom-dictionary)
- One-time [session passwords](Examples/OneTimePasswordJSExample) from an OpenID Connect login

Not supported: EAP (so no WPA-Enterprise/802.1X with EAP methods), Access-Challenge, and
Disconnect-Messages to RadSec devices.

## Support policy

- Only the latest Keycloak minor release is supported, as with Keycloak itself.
- A plugin release follows a Keycloak patch release within 7 days and a minor release within
  30 days. A weekly job builds against Keycloak nightly to find breaking changes early.
- Releases are tagged `v<plugin version>-<keycloak version>`, for example `v2.0.0-26.8.4`.
  Run the plugin only on the Keycloak version in its tag.
- Security fixes go into the latest release only.

## Install

### Container image

```bash
docker pull ghcr.io/hasecon/keycloak-radius-plugin:<tag>
```

The image is the official Keycloak image with the provider JARs added. It contains no
configuration and no secret, and refuses to start without a mounted `radius.config`. See
[docker/README.md](docker/README.md).

### Provider JARs

1. Download the JARs, `SHA256SUMS` and the SBOM from the
   [GitHub release](https://github.com/hasecon/keycloak-radius-plugin/releases) that matches
   your Keycloak version, and verify them:
   ```bash
   sha256sum -c --ignore-missing SHA256SUMS
   gh attestation verify radius-plugin-*.jar --repo hasecon/keycloak-radius-plugin
   ```
   `--ignore-missing` skips the release files you did not download; every file you did
   download must be reported as `OK`.
2. Copy the JARs to `${KEYCLOAK_HOME}/providers/`. `radius-plugin` is required; the others
   are optional (`rad-sec-plugin`, `radius-disconnect-plugin`, `proxy-radius-plugin`,
   `mikrotik-radius-plugin`, `cisco-radius-plugin`, `chillispot-radius-plugin`).
3. Create [`radius.config`](#configuration).
4. Run `bin/kc.sh build`, then start Keycloak.

### Build from source

Requires JDK 21 or later. Maven is downloaded by the wrapper.

```bash
./mvnw clean install                           # tests and static analysis
./mvnw -Pit clean install                      # also the integration tests (needs Docker)
./mvnw clean install -DskipTests -Dfast-build  # quick build
```

The JARs are in `keycloak-plugins/*/target/`.

## Configuration

The server reads `radius.config` (JSON) once at start, from the first of:

| Location | |
|---|---|
| `${RADIUS_CONFIG_PATH}/radius.config` | recommended |
| `${KEYCLOAK_PATH}/config/radius.config` | |
| `./config/radius.config` | relative to the working directory |

Keycloak does not start when the file is missing or invalid; the log names the setting.
The file holds secrets: make it readable by the Keycloak user only.

```json
{
  "useUdpRadius": true,
  "authPort": 1812,
  "accountPort": 1813,
  "clients": [
    {
      "name": "office-switch",
      "addresses": ["192.0.2.10", "2001:db8::/64"],
      "sharedSecret": "<output of: openssl rand -base64 24>",
      "realms": ["my-realm"]
    }
  ],
  "radsec": { "useRadSec": false },
  "coa": { "useCoA": false, "port": 3799 }
}
```

### Top level

| Setting | Default | |
|---|---|---|
| `useUdpRadius` | `false` | listen on `authPort` and `accountPort` (UDP) |
| `authPort`, `accountPort` | 1812, 1813 | |
| `numberThreads` | 8 | network threads; requests are handled on a separate bounded pool |
| `clients` | none | the devices that may talk to the UDP listener, see below |
| `allowAnyClient` | `false` | trust every address that knows the top-level `sharedSecret`. Not recommended; without it a top-level `sharedSecret` alone is refused |
| `otpWithoutPassword` | none | protocols (`pap`, `chap`, `mschapv2`) for which an OTP code alone is accepted, see [OTP](#otp) |
| `externalDictionary` | none | path of an extra dictionary in FreeRADIUS format |
| `credentialEncryptionKey` | none | Base64 of 32 random bytes, used to encrypt stored RADIUS passwords. The environment variable `RADIUS_CREDENTIAL_KEY` takes precedence. Required when a device allows CHAP or MSCHAPv2 |
| `upstreams` | none | upstream servers for the [proxy](keycloak-plugins/proxy-radius-plugin/README.md) |
| `radsec` | off | [RADIUS over TLS](keycloak-plugins/rad-sec-plugin/README.md) |
| `coa` | off | [Disconnect-Messages](keycloak-plugins/radius-disconnect-plugin/README.md) |

`radiusIpAccess` and `otp` from 1.x are still read; `radiusIpAccess` logs a deprecation
warning. Use `clients` and `otpWithoutPassword` instead.

### `clients`

A packet from an address that is not listed is dropped without an answer.

| Setting | Default | |
|---|---|---|
| `name` | `client-<n>` | appears in logs; must be unique |
| `addresses` | required | IP addresses or CIDR ranges (IPv4 and IPv6). An address may belong to one client only |
| `sharedSecret` | required | at least 16 characters, not a well-known default or a placeholder |
| `realms` | any realm | realms this device may authenticate against, spelled exactly as in Keycloak (case sensitive). The first one is used when the request names none |
| `protocols` | `["PAP"]` | `PAP`, `CHAP`, `MSCHAPV2` |
| `requireMessageAuthenticator` | `true` | drop Access-Requests without a valid Message-Authenticator. Switch off only for a device that cannot send it, on a trusted network |
| `accounting` | `true` | accept Accounting-Requests from this device |
| `accountingRequiresLogin` | `true` | an Accounting Start creates a Keycloak session only when it echoes the `Class` attribute of an Access-Accept from the last 5 minutes for the same user and device |
| `coaAddress` | source address | literal IP address that Disconnect-Messages for this device are sent to |

### Realm of a request

1. A realm attribute defined by a dictionary plugin (for example `Mikrotik-Realm`)
2. The suffix of `user@realm`
3. The first realm under `realms` of the device
4. The only realm that has an enabled client with the `radius` protocol

The result must be one of the `realms` of the device, and both the realm and its RADIUS
client must be enabled.

### Keycloak client

Each realm needs one client with the protocol `radius`:

![radiusProtocol](docs/radiusProtocol.png)

## Passwords and protocols

| Protocol | Keycloak password | LDAP / Kerberos | RADIUS password | Session password | with OTP |
|---|---|---|---|---|---|
| PAP | yes | yes | yes | yes | yes |
| CHAP | no | no | yes | yes | yes |
| MSCHAPv2 | no | no | yes | yes | yes |

CHAP and MSCHAPv2 need a password the server can read back, so they cannot use the Keycloak
password. They are off unless a device lists them under `protocols`, and they need a
`credentialEncryptionKey`.

A login is rejected when the realm, the RADIUS client or the user is disabled, the user is
temporarily locked out, has a pending required action (such as a temporary password), has an
expired password, or has only a security key (WebAuthn) as second factor.

### RADIUS password

The required action "Update Radius Password" lets a user choose a separate RADIUS password
for CHAP and MSCHAPv2. It is only offered when a device allows one of these protocols. The
password follows the realm password policy, including expiry, and is stored encrypted
(AES-256-GCM) with the `credentialEncryptionKey`. Keep the key outside the database and
back it up: without it the stored RADIUS passwords are unusable.

![RadiusUserPassword](docs/RadiusUserPassword.png)

### OTP

When a user has an OTP credential, the code is appended to the password:
`<password><code>`, for example `myPassword123456`. A code is accepted once.

`"otpWithoutPassword": ["pap"]` accepts the code alone. Because that is a single six-digit
factor, it only works when the realm has brute force detection switched on and the RADIUS
client in Keycloak has OTP enabled.

Example: [OTP password](Examples/OTPPasswordJSExample).

## RADIUS attributes

Attributes of a role (including composite roles), a group, a user or an authorization
resource are added to the Access-Accept when their name is in the dictionary. Attributes
that are not in the dictionary are ignored.

![RoleAttributes](docs/RoleAttributes.png)

A user inherits the attributes of the groups they are a member of **and of the parent groups
of those groups**. Attributes of subgroups are not inherited.

### Rules

Rules are attributes with a prefix. The value is a comma-separated list; spaces around the
values are ignored.

| Attribute | Effect |
|---|---|
| `COND_<attribute> = <values>` | the other attributes of this role, group, user or resource apply only if the request attribute has one of the values |
| `REJECT_<attribute> = <values>` | reject the request if the request attribute has one of the values |
| `ACCEPT_<attribute> = <values>` | reject the request unless the request attribute has one of the values |
| `REJECT_RADIUS = <anything>` | always reject |

Example: `REJECT_NAS-IP-Address = 192.0.2.2, 192.0.2.3`

Reject rules are evaluated first, in any order. A rule that names an attribute the dictionary
does not know cannot be evaluated: a `REJECT_` or `ACCEPT_` rule then rejects the request and a
`COND_` rule leaves the attributes out, with a warning in the log. A typing error in a rule
therefore never grants access.

Because of these rules **a correct password can still end in Access-Reject**.

Examples: [conditions and reject rules](Examples/ConditionAccessRequestJSExample),
[attributes from an authorization policy](Examples/RadiusAuthorizationJSExample).

### Authorization resources

Enable authorization on the RADIUS client, create a
[resource](https://www.keycloak.org/docs/latest/authorization_services/#_resource_overview)
with attributes, and grant it with a
[policy and permission](https://www.keycloak.org/docs/latest/authorization_services/#_permission_overview).
The attributes of every resource the user is permitted to use are applied.

## Accounting and sessions

Accounting Start creates a Keycloak user session and Accounting Stop removes it, so RADIUS
sessions are visible in the admin console. With `accountingRequiresLogin` (the default) the
device must echo the `Class` attribute it received in the Access-Accept, as RFC 2865
requires. A failed accounting request is not acknowledged, so the device sends it again.

## Custom dictionary

Create a dictionary in FreeRADIUS format and point `externalDictionary` at it:

```
VENDOR		12356	Fortinet

VENDORATTR	12356	Fortinet-Group-Name		1	string
VENDORATTR	12356	Fortinet-Access-Profile		6	string
```

## Examples

[Examples/](Examples/README.md) contains small Node.js applications with importable realms.
They are demonstrations, not templates for production.

## Development

```bash
cd keycloak
./init.sh            # once per Keycloak version: download the Keycloak release
./buildAndStart.sh   # quick build, assemble and start on http://localhost:8090
./saveDb.sh          # keep the development database and configuration
./buildAndStartDb.sh # rebuild and start with the saved database
```

The first start writes a `radius.config` with a random secret for clients on localhost.
See [CLAUDE.md](CLAUDE.md) for the architecture.

## Security

RADIUS over UDP protects passwords with MD5 and one shared secret. Use long random secrets,
keep RADIUS traffic on a management network, and prefer RadSec where the device supports it.
The [hardening guide](docs/security/hardening.md) lists what to configure; the
[threat model](docs/security/threat-model.md) lists what the plugin does and does not protect
against.

## License and credits

Apache License 2.0, see [LICENSE](LICENSE) and [NOTICE](NOTICE). Originally written by
Vasyl Zakharchenko. The Cisco dictionary was contributed by
[vbkunin](https://github.com/vbkunin).
