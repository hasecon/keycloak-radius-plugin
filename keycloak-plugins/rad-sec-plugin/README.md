# RadSec (RADIUS over TLS) plugin

RADIUS over TLS on TCP port 2083 (RFC 6614). Both sides authenticate with a certificate, and
passwords travel inside TLS instead of under the MD5-based protection of RADIUS over UDP.
Prefer it for every device that supports it.

## Configuration

In [`radius.config`](../../README.md#configuration):

```json
"radsec": {
  "useRadSec": true,
  "certificate": "/opt/keycloak/radius-config/radsec/server.pem",
  "privateKey": "/opt/keycloak/radius-config/radsec/server.key",
  "trustedCertificates": "/opt/keycloak/radius-config/radsec/ca.pem",
  "clients": [
    {
      "name": "branch-router",
      "subjects": ["router1.example.org"],
      "realms": ["my-realm"]
    }
  ]
}
```

| Setting | Default | |
|---|---|---|
| `useRadSec` | `false` | |
| `certificate`, `privateKey` | required | the server certificate chain and its key (PEM; PKCS#8 key) |
| `trustedCertificates` | required | PEM file with the CA certificates that sign the certificates of the devices |
| `clients` | required | the devices that may connect, see below |
| `port` | 2083 | |
| `idleTimeoutSeconds` | 120 | an idle connection is closed |
| `maxConnections` | 256 | further connections are refused |
| `numberThreads` | 8 | network threads |

A client has `name`, `realms`, `protocols`, `accounting` and `accountingRequiresLogin` like a
[UDP client](../../README.md#clients), and is identified by its certificate:

| Setting | |
|---|---|
| `subjects` | DNS names or IP addresses from the subjectAltName of the certificate. Exact match, no wildcards. The common name (CN) is not used |
| `fingerprints` | SHA-256 fingerprints of the certificate (64 hexadecimal characters; colons are allowed) |

`requireMessageAuthenticator` exists for a RadSec client too, but defaults to `false` here,
unlike for a UDP client. Message-Authenticator is an HMAC with the shared secret, and over TLS
that secret is the word `radsec`, which everybody knows: the attribute proves nothing. What
protects a packet on this listener is TLS itself, with the certificate of the device. Set it to
`true` only for a device that is known to send the attribute; a request without it is then
dropped.

Keycloak does not start when RadSec is switched on and a file is missing or unreadable, no CA
is given or no client is listed.

## What the listener enforces

- A client certificate is required and must chain to `trustedCertificates`; a certificate that
  matches no listed client is disconnected.
- TLS 1.3 and TLS 1.2 only, with AEAD cipher suites and forward secrecy.
- The shared secret is the fixed value `radsec`, as RFC 6614 prescribes. It is accepted on
  this listener only, never over UDP.
- A malformed packet closes the connection.

Not implemented: certificate revocation (CRL/OCSP) and Disconnect-Messages to RadSec devices.
To revoke a device, remove it from `clients` (or its fingerprint) and restart.

## Certificates with OpenSSL

```bash
# a private CA for RADIUS devices
openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -days 1825 \
  -subj "/CN=RadSec CA" -keyout ca.key -out ca.pem

# server certificate
openssl req -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes \
  -subj "/CN=sso.example.org" -keyout server.key -out server.csr
openssl x509 -req -in server.csr -CA ca.pem -CAkey ca.key -CAcreateserial -days 397 \
  -extfile <(printf 'subjectAltName=DNS:sso.example.org\nextendedKeyUsage=serverAuth') \
  -out server.pem

# device certificate; the SAN is what you list under "subjects"
openssl req -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes \
  -subj "/CN=router1.example.org" -keyout router1.key -out router1.csr
openssl x509 -req -in router1.csr -CA ca.pem -CAkey ca.key -CAcreateserial -days 397 \
  -extfile <(printf 'subjectAltName=DNS:router1.example.org\nextendedKeyUsage=clientAuth') \
  -out router1.pem
```

Keep `ca.key` offline. Do not use an online certificate generator for private keys.

## MikroTik

1. Import the device certificate with its key, and the CA certificate, under
   System > Certificates. ![import Certificate](../../docs/import%20Certificate.png)
2. In the RADIUS client select protocol `radsec` and the device certificate.
   ![radiusRadSec](../../docs/radiusRadSec.png)
