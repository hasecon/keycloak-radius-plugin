# Security policy

## Supported versions

| Version | Supported |
|---|---|
| Latest 2.x release, on the Keycloak version in its tag | yes |
| Older 2.x releases | no: upgrade to the latest release |
| 1.x and the archived `vzakharchenko/keycloak-radius-plugin` | no |

Only the latest Keycloak minor release is supported, as with Keycloak itself. A plugin
release follows a Keycloak patch release within 7 days and a new Keycloak minor release
within 30 days.

## Reporting a vulnerability

Please do **not** open a public issue for a vulnerability.

Report it privately through GitHub: on the repository page choose **Security** >
**Report a vulnerability** ([direct
link](https://github.com/hasecon/keycloak-radius-plugin/security/advisories/new)). Include the
version, the relevant part of `radius.config` (without secrets), and the steps or packets
that show the problem.

| | Target |
|---|---|
| Acknowledgement of your report | 5 working days |
| First assessment (accepted or not, severity) | 10 working days |
| Fix for critical and high severity | 30 days |
| Fix for medium and low severity | next regular release |
| Public disclosure | when a fix is released, or 90 days after the report, whichever is first |

We follow coordinated disclosure: we agree the publication date with you, publish a GitHub
security advisory (with a CVE where appropriate) and credit you unless you prefer otherwise.
There is no bug bounty.

Vulnerabilities in Keycloak itself go to the
[Keycloak security team](https://www.keycloak.org/security).

## Scope

In scope: the provider JARs in `keycloak-plugins/`, the container image, the build and
release workflows.

Out of scope: the applications in `Examples/` (demonstrations with known passwords), and
weaknesses that are inherent to RADIUS and documented as residual risk in the
[threat model](docs/security/threat-model.md), such as offline attacks on a weak shared
secret or the weakness of CHAP and MSCHAPv2.

## Verifying a release

Every release has `SHA256SUMS`, a CycloneDX SBOM and a GitHub build attestation; the image
is signed with cosign. See the [README](README.md#provider-jars) and
[docker/README.md](docker/README.md#verify-the-image).

## More

- [Security documentation](docs/security/README.md): threat model, ASVS matrix, RADIUS
  conformity and cryptography, hardening guide, audit events
- [UPGRADING.md](UPGRADING.md): what 2.0 refuses that 1.x accepted
