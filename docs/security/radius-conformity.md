# RADIUS conformity and cryptography

Version 2.0. "Tested" names the kind of test that covers the statement: **IT** is an
integration test against a real Keycloak (`keycloak-plugins/integration-tests`, partly with
FreeRADIUS `radclient` as independent counterpart), **unit** a unit test.

## Standards

| Standard | Status | Notes | Tested |
|---|---|---|---|
| RFC 2865 RADIUS authentication | partly | PAP, CHAP. Access-Challenge is not used. The `Class` attribute is sent in Access-Accept | IT |
| RFC 2866 accounting | partly | Start and Stop are mapped to Keycloak sessions; other status types are accepted without effect on sessions. Request Authenticator verified | IT |
| RFC 2548 Microsoft attributes | partly | MSCHAPv2 with MPPE keys; opt-in per device | unit |
| RFC 2869 / RFC 3579 Message-Authenticator | yes | verified on requests, sent first in replies, required on upstream and CoA replies | IT, unit |
| RFC 3579 EAP | **no** | no EAP method is implemented | |
| RFC 5080 implementation issues | partly | duplicate detection with a 30 second cache; unknown senders silently dropped; Status-Server answered (RFC 5997) | IT, unit |
| RFC 5176 Disconnect-Message | partly | Disconnect-Request is sent; CoA-Request (changing a session) is not | IT |
| RFC 6614 RADIUS over TLS | partly | mutual TLS, fixed secret `radsec`, port 2083, framing. No dynamic discovery, no revocation checking, no Disconnect-Messages over TLS | IT |
| RFC 6613 RADIUS over TCP (no TLS), RFC 7360 DTLS | no | | |

## BlastRADIUS (CVE-2024-3596)

The attack forges an Access-Accept from an Access-Reject when requests are not integrity
protected. Measures, following the recommendations published with the vulnerability:

| Recommendation | Implementation | Tested |
|---|---|---|
| Servers require Message-Authenticator in Access-Requests | default for every client (`requireMessageAuthenticator`); a request without it, or with a wrong one, is dropped | IT |
| Servers send Message-Authenticator as the first attribute of every Access-Accept, Access-Reject and Access-Challenge | done in the datagram guard for every reply, independent of the RADIUS library | IT (checked with `radclient`) |
| Clients require Message-Authenticator in replies | the plugin as a client of an upstream server rejects an answer to an Access-Request without a valid one, unless switched off for that upstream. A Message-Authenticator that is present must always be valid. See below for Disconnect-Requests | IT, unit |
| Proxies add Message-Authenticator to forwarded requests | proxied and CoA requests are signed | IT |
| Prefer TLS transport | RadSec with mutual TLS | IT |

A client with `"requireMessageAuthenticator": false` remains open to the attack; the log
warns at every start.

Answers to a Disconnect-Request (Disconnect-ACK and Disconnect-NAK) are accepted without
Message-Authenticator: RFC 5176 leaves the attribute optional there and many devices do not
send it. Every such answer must carry the correct Response Authenticator (MD5 over the answer,
the Request Authenticator and the shared secret), and a Message-Authenticator that is present
must be valid; anything else is ignored and the request is repeated. The attack above does not
apply to these packets: it turns an Access-Reject into an Access-Accept. What remains is the
general weakness of MD5 with a shared secret (residual risk R1); the answer only decides
whether Keycloak considers the session on the device as ended.

## Where the checks live

The integrity checks do not depend on the RADIUS library. `RadiusDatagramGuard` is the first
handler on the UDP channel and works on raw bytes: it resolves the sender to a client, checks
length and structure, verifies the Message-Authenticator and the accounting Request
Authenticator, answers duplicates from the cache and Status-Server requests, and signs every
outgoing reply. `RadSecFrameGuard` does the framing and limits for TLS. Only packets that
pass reach the library's decoder.

## Cryptographic inventory

| Purpose | Algorithm | Key | Where | Status |
|---|---|---|---|---|
| Message-Authenticator | HMAC-MD5 | shared secret | `radius/wire` (own code, JCA) | Required by the protocol. HMAC-MD5 is not affected by the MD5 collision attacks, but its strength is that of the shared secret |
| Request and Response Authenticator, PAP password hiding | MD5 | shared secret | RADIUS library and `radius/wire` | **Legacy, required by RFC 2865.** See residual risk R1 |
| CHAP | MD5 | user's RADIUS password | `CHAPProtocol` | **Legacy; opt-in per device** |
| MSCHAPv2, MPPE keys | MD4, DES, SHA-1, MD5 | user's RADIUS password | `MSCHAPV2Protocol`, `MSCHAPHelper` | **Legacy; opt-in per device.** Fails closed when the JVM lacks an algorithm |
| RadSec transport | TLS 1.3, TLS 1.2; AES-128/256-GCM and ChaCha20-Poly1305; ECDHE | server key and certificate from `radsec`; client certificates under the configured CA | `RadSecTls` (Netty, JDK provider) | Current. TLS 1.3 preferred. In the NCSC TLS guidelines TLS 1.3 is "good" and TLS 1.2 "sufficient"; ECDHE and the AEAD ciphers listed are "good". The strength of the certificates is the administrator's choice |
| RadSec client identity | SHA-256 certificate fingerprint, or subjectAltName | | `RadSecPeerAuthenticator` | Current |
| Stored RADIUS passwords | AES-256-GCM, 96-bit random nonce, 128-bit tag | `credentialEncryptionKey` / `RADIUS_CREDENTIAL_KEY`, 256 bits, outside the database | `CredentialCipher` | Current. Reversible by design, because CHAP and MSCHAPv2 need the plain text. Stored form is versioned (`enc:v1:`) for later rotation of the algorithm |
| Proof of login in the `Class` attribute | HMAC-SHA-256, truncated to 128 bits | derived with HMAC-SHA-256 from the realm's HS512 key and a fixed purpose string | `AcceptProof` | Current. Valid for 5 minutes |
| Session passwords | 24 characters from `SecureRandom` | | `RadiusSessionPasswordManager` | Kept as a note on the Keycloak user session, in plain text, for at most 5 minutes |
| Random values (authenticators, salts, passwords) | `SecureRandom` (`NativePRNGNonBlocking` where available) | | `RadiusHelper`, `CredentialCipher` | Current. Bounded values use `nextInt(bound)`, without modulo bias |
| Comparison of secrets and digests | constant time (`MessageDigest.isEqual`) | | protocols, guard, `AcceptProof` | Current |
| Keycloak passwords, OTP secrets, tokens | Keycloak's own (Argon2 or PBKDF2, HMAC-based OTP, token signatures) | Keycloak | Keycloak | Not part of the plugin |

### Key management

| Key | Created by | Stored | Rotation |
|---|---|---|---|
| Shared secret per device or upstream | administrator (`openssl rand -base64 24`) | `radius.config` and the device | change on both sides and restart; one secret per device limits the impact |
| RadSec server key | administrator | PEM file named in `radius.config` | replace the file and restart |
| RadSec device certificates | the organisation's CA | on the device | short lifetimes; no revocation check (residual risk R6) |
| Credential encryption key | administrator (`openssl rand -base64 32`) | `radius.config` or the environment; **not** in the database, and backed up separately | not automated: after replacing the key, users set their RADIUS password again |
| Realm HS512 key | Keycloak | Keycloak | Keycloak's key rotation; proofs issued under an old key become invalid, which at most makes a device repeat a login |

Agility: the MD5-based algorithms are fixed by the RADIUS protocol and cannot be replaced
without leaving RADIUS over UDP; the transport answer is RadSec. The plugin's own formats
(stored passwords, the `Class` proof) carry a version.

## RADIUS library

Packet encoding and decoding use `com.github.vzakharchenko:tinyradius-netty` 1.1.4.1, a fork
of TinyRadius-Netty from 2021 that is shaded into the `radius-plugin` JAR and is no longer
maintained (LGPL 2.1; see [NOTICE](../../NOTICE)).

**Decision for 2.0: the library is kept.** The maintained successor,
`com.globalreachtech:tinyradius-netty` 3.x, has a different, immutable API. About 94 source
files use the library's packet classes, so the migration is a rewrite of every handler and
test. A spike showed that version 3.3.0 does run on the Netty 4.1 that Keycloak 26.8 ships.

What limits the risk meanwhile:

- everything that decides whether a packet is trusted (sender, structure, Message-
  Authenticator, authenticators, duplicates, framing) is the plugin's own code and runs before
  the library sees a packet;
- the library's network clients are no longer used; proxy and Disconnect-Requests go through
  the plugin's own client;
- the User-Password of a PAP request is decoded by the plugin (`radius/wire/PapPassword`):
  the library cannot read a password of more than 32 bytes;
- the MSCHAPv2 recognition that the fork added is the only fork-specific behaviour in use.

Path for a later release: depend on `com.globalreachtech:tinyradius-netty` 3.3.x with its
Netty dependency excluded (Keycloak's is used), shade it together with the Log4j API it logs
through, and port the handlers behind the existing guard. This is residual risk R7 in the
[threat model](threat-model.md#residual-risks).
