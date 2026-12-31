# Security documentation

Evidence for the security of the Keycloak RADIUS plugin 2.0, for administrators, auditors
and reviewers.

| Document | Answers |
|---|---|
| [threat-model.md](threat-model.md) | What can go wrong, what the plugin does about it, and what risk remains |
| [asvs-5.0-l2.md](asvs-5.0-l2.md) | OWASP ASVS 5.0 level 2, requirement by requirement; and the status of every finding of the 2.0 code review |
| [radius-conformity.md](radius-conformity.md) | Which RADIUS standards and BlastRADIUS mitigations are implemented; the cryptographic inventory; the RADIUS library |
| [hardening.md](hardening.md) | What an administrator must configure |
| [audit-events.md](audit-events.md) | Which events and log lines the plugin writes |
| [../../SECURITY.md](../../SECURITY.md) | How to report a vulnerability; supported versions |
| [../../UPGRADING.md](../../UPGRADING.md) | Behaviour that changed in 2.0 |

Per release: a CycloneDX SBOM, `SHA256SUMS`, a GitHub build attestation (SLSA provenance) and
a cosign signature on the image.

## What this is measured against

- OWASP Application Security Verification Standard 5.0, level 2
- RFC 2865/2866 (RADIUS), RFC 3579 (Message-Authenticator), RFC 5080 (implementation
  issues), RFC 5176 (Disconnect-Messages), RFC 6614 (RADIUS over TLS), and the BlastRADIUS
  (CVE-2024-3596) mitigations
- The TLS guidelines of the Dutch NCSC ("ICT-beveiligingsrichtlijnen voor Transport Layer
  Security")
- OpenSSF Scorecard and SLSA build provenance for the supply chain

## Where this supports NIS2 and the BIO

The plugin is a component; an organisation remains responsible for its own measures. The
table shows which evidence in this repository supports which obligation. It is an aid for
your own compliance file, not a statement of conformity.

| NIS2 article 21(2) | ISO/IEC 27002:2022 control (basis of the BIO) | Evidence here |
|---|---|---|
| (a) risk analysis | 5.8 | [threat-model.md](threat-model.md), residual risks |
| (b) incident handling | 5.24-5.26, 8.15, 8.16 | [audit-events.md](audit-events.md); [SECURITY.md](../../SECURITY.md) |
| (d) supply chain security | 5.19-5.22 | SBOM, attestation and signature per release; dependencies pinned and updated by Renovate; `dependency-review`, Trivy and Scorecard workflows |
| (e) security in development and maintenance, vulnerability handling and disclosure | 8.8, 8.25-8.29 | [SECURITY.md](../../SECURITY.md); CI with static analysis (Checkstyle, PMD, SpotBugs with FindSecBugs, CodeQL) and integration tests against a real Keycloak; [asvs-5.0-l2.md](asvs-5.0-l2.md) |
| (f) assessing effectiveness | 5.35, 8.29 | integration test suite; weekly build against Keycloak nightly |
| (g) basic cyber hygiene | 8.9 | [hardening.md](hardening.md); secure defaults that refuse weak configuration |
| (h) cryptography | 8.24 | [radius-conformity.md](radius-conformity.md#cryptographic-inventory) |
| (i) access control | 5.15-5.18, 8.2-8.5 | per-device clients, realm binding, client roles for the REST API |
| (j) multi-factor authentication, secured communication | 8.5, 8.20, 8.21 | OTP with single use and lockout; RadSec with mutual TLS; limits described in the threat model |

Not covered by this repository: (c) business continuity and (i) human resources security.
