# Keycloak with the RADIUS plugin in a container

The image is the official Keycloak image (pinned by digest) with the provider JARs of this
repository added and `kc.sh build` already run. It contains **no configuration and no
secret**: Keycloak refuses to start until you mount a `radius.config`.

```bash
docker pull ghcr.io/hasecon/keycloak-radius-plugin:<plugin version>-<keycloak version>
```

Images are published for `linux/amd64` and `linux/arm64`. The Docker Hub image
`vassio/keycloak-radius-plugin` belongs to the archived project and is not updated.

## Verify the image

Releases are signed with cosign (keyless) and carry a build attestation and an SBOM.

```bash
cosign verify ghcr.io/hasecon/keycloak-radius-plugin:<tag> \
  --certificate-oidc-issuer https://token.actions.githubusercontent.com \
  --certificate-identity-regexp '^https://github\.com/hasecon/keycloak-radius-plugin/\.github/workflows/release\.yml@refs/tags/v'

gh attestation verify oci://ghcr.io/hasecon/keycloak-radius-plugin:<tag> \
  --repo hasecon/keycloak-radius-plugin
```

Deploy by digest (`...@sha256:...`), not by the `latest` tag.

## Configuration

| | |
|---|---|
| `/opt/keycloak/radius-config/radius.config` | mount your [`radius.config`](../README.md#configuration) here, read-only |
| `RADIUS_CONFIG_PATH` | set to `/opt/keycloak/radius-config` in the image |
| `RADIUS_CREDENTIAL_KEY` | optional: the key for stored RADIUS passwords, instead of `credentialEncryptionKey` in the file |
| Keycloak itself | the usual `KC_*` variables and `kc.sh` options, see the [Keycloak container guide](https://www.keycloak.org/server/containers) |

The `RADIUS_SHARED_SECRET`, `RADIUS_UDP`, `RADIUS_RADSEC_*`, `RADIUS_COA*` and
`RADIUS_DICTIONARY` variables of the 1.x image no longer exist. Everything is in
`radius.config`; a starting point is
[radius.config.example](../keycloak/build/ext/config/radius.config.example). Paths inside
`radius.config` (RadSec certificates, an extra dictionary) are paths in the container, so
mount those files too.

Ports: 8080/8443 (Keycloak), 9000 (health and metrics), 1812/udp and 1813/udp (RADIUS),
2083 (RadSec). Publish only the ones you use.

## Production

```bash
docker run -d --name keycloak --restart unless-stopped \
  --network host \
  -v /etc/keycloak-radius/radius.config:/opt/keycloak/radius-config/radius.config:ro \
  --env-file /etc/keycloak-radius/keycloak.env \
  ghcr.io/hasecon/keycloak-radius-plugin@sha256:<digest> start
```

- **Keycloak settings.** `keycloak.env` holds the usual production settings (`KC_DB`,
  `KC_DB_URL`, `KC_DB_USERNAME`, `KC_DB_PASSWORD`, `KC_HOSTNAME`, TLS or proxy settings). Keep
  it readable by root only.
- **Database.** The image is built with Keycloak's default build options. `start` detects
  build options that differ (such as `KC_DB=postgres`) and rebuilds at startup. To avoid that
  delay, derive your own image that runs `kc.sh build` with your options and start it with
  `start --optimized`.
- **Source addresses.** The plugin decides by the source address of a packet which device
  sent it. Depending on the Docker network mode, published UDP ports can show every packet as
  coming from the bridge gateway. Use host networking (as above) or a routed network such as
  macvlan, so the plugin sees the real address of each device. If packets are dropped, the
  Keycloak log names the address they appeared to come from.
- **Secrets.** Give `radius.config` to the container read-only and readable by UID 1000 only.
  Do not put secrets in the image or in the compose file.
- **Exposure.** RADIUS over UDP belongs on a management network, not on the internet. Use
  RadSec for devices that reach Keycloak over untrusted networks.

More in the [hardening guide](../docs/security/hardening.md).

## Try it out

[compose.yaml](compose.yaml) builds the image from this checkout and starts Keycloak in
development mode with an [example realm](config/realm-example.json). **Demonstration only**:
embedded database, plain HTTP, known user passwords. The admin console and the RADIUS ports
are bound to `127.0.0.1`.

```bash
cd docker
cp ../keycloak/build/ext/config/radius.config.example radius.config
# edit radius.config: your own secret, the addresses of your test client, realm "Radius-Realm-example"
printf 'KC_BOOTSTRAP_ADMIN_USERNAME=admin\nKC_BOOTSTRAP_ADMIN_PASSWORD=%s\n' \
    "$(openssl rand -base64 18)" > .env
docker compose up --build
```

| Example realm | |
|---|---|
| Realm | `Radius-Realm-example` |
| User / password | `testUser` / `testUser` |

```bash
echo 'User-Name=testUser,User-Password=testUser,Message-Authenticator=0x00' | \
  radclient -x localhost:1812 auth '<your secret>'
```

`radclient` (from FreeRADIUS) fills in the Message-Authenticator and should print
`Received Access-Accept`. Without that attribute the request is dropped and `radclient`
reports no reply.

## Build and test the image yourself

From the repository root:

```bash
docker build -f docker/Dockerfile -t keycloak-radius-plugin:local .
scripts/image-smoke-test.sh keycloak-radius-plugin:local
```

The smoke test checks that the container fails without `radius.config`, and that a RADIUS
login against the example realm is accepted with the right password and rejected with a
wrong one.
