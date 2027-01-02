# OWASP ASVS 5.0, level 2

Self-assessment of the Keycloak RADIUS plugin 2.0 against the 253 requirements of levels 1
and 2 of the [OWASP Application Security Verification Standard 5.0.0](https://owasp.org/www-project-application-security-verification-standard/).
The requirement numbers are those of the standard; the topics are paraphrased, so read the
standard for the exact text. This is an assessment by the maintainers, not an independent
audit.

The plugin is a component inside Keycloak. Much of ASVS (web front end, OAuth, cookies) is
about Keycloak itself and is marked as such.

| Status | Meaning | Requirements |
|---|---|---|
| Met | implemented in the plugin; the note names the evidence | 96 |
| Partial | partly met; the note says what is missing | 10 |
| Accepted | not met and accepted; see the residual risks in the [threat model](threat-model.md#residual-risks) | 6 |
| Operator | depends on how you deploy and configure; see the [hardening guide](hardening.md) | 16 |
| Keycloak | a function of Keycloak that the plugin does not replace or weaken | 74 |
| N/A | the plugin has no such functionality | 51 |

Test names refer to `keycloak-plugins/integration-tests` (classes ending in `IT`) and to unit
tests.


## V1 Encoding and Sanitization

| Requirement | Level | Topic | Status | Implementation, test or reason |
|---|---|---|---|---|
| V1.1.1 | 2 | Decode input once | Met | A packet is decoded once by the codec after the guard has checked it; attribute values are not decoded again. |
| V1.1.2 | 2 | Output encoding as last step | N/A | No HTML or interpreter output. JSON of the REST API is serialised by Keycloak (Jackson). |
| V1.2.1 | 1 | HTML/XML output encoding | N/A | The plugin renders no pages; the "Update Radius Password" form is a Keycloak theme template. |
| V1.2.2 | 1 | URL building | N/A | No URLs are built from input. |
| V1.2.3 | 1 | JSON output escaping | Keycloak | REST answers are serialised from model classes by Jackson. |
| V1.2.4 | 1 | Parameterised queries | Met | JPA queries of the disconnect plugin use named parameters only (`DisconnectMessageManager`). |
| V1.2.5 | 1 | OS command injection | N/A | No operating system calls. |
| V1.2.6 | 2 | LDAP injection | Keycloak | User names are handed to Keycloak's user lookup; its LDAP provider escapes filters. |
| V1.2.7 | 2 | XPath injection | N/A | No XPath. |
| V1.2.8 | 2 | LaTeX | N/A | Not used. |
| V1.2.9 | 2 | Regular expressions | Met | No pattern is built from input; the only patterns are constants. |
| V1.3.1 | 1 | HTML sanitising | N/A | No HTML input. |
| V1.3.2 | 1 | No dynamic code execution | Met | None in the plugin. JavaScript policies are a Keycloak feature the administrator enables. |
| V1.3.3 | 2 | Sanitise for dangerous contexts | Met | Values from packets are sanitised before logging (`LogText`, `LogContentIT`). |
| V1.3.4 | 2 | SVG | N/A | Not used. |
| V1.3.5 | 2 | Template or markup content from users | N/A | Not used. |
| V1.3.6 | 2 | Server-side request forgery | Met | Outbound packets go only to `upstreams`, a configured `coaAddress` or the authenticated source address; never to an address taken from a request (finding H16). |
| V1.3.7 | 2 | Template injection | N/A | No templates built from input. |
| V1.3.8 | 2 | JNDI | N/A | Not used. |
| V1.3.9 | 2 | memcache | N/A | Not used. |
| V1.3.10 | 2 | Format strings | Met | Untrusted values are passed as arguments, never as the format string. |
| V1.3.11 | 2 | Mail injection | N/A | No mail is sent. |
| V1.4.1 | 2 | Memory safety | Met | Java; no native code. |
| V1.4.2 | 2 | Integer and length checks | Met | Packet and attribute lengths are validated on raw bytes before decoding (`radius/wire`, `RadSecFrameGuard`); unit tested. |
| V1.4.3 | 2 | Release of resources | Met | Netty buffers are released in the guards; event loops, timers and the request pool are stopped when Keycloak stops. |
| V1.5.1 | 1 | XML parsers | N/A | The plugin parses no XML. Its Liquibase changelog is a packaged resource read by Keycloak. |
| V1.5.2 | 2 | Safe deserialisation | Met | No Java serialisation. `radius.config` and credential data are bound by Jackson to fixed classes, without polymorphic typing. |

## V2 Validation and Business Logic

| Requirement | Level | Topic | Status | Implementation, test or reason |
|---|---|---|---|---|
| V2.1.1 | 1 | Validation rules documented | Met | README (configuration reference) and radius-conformity.md ("Where the checks live"). |
| V2.1.2 | 2 | Consistency rules documented | Met | Realm binding per device and the login proof for accounting are described in README and UPGRADING. |
| V2.1.3 | 2 | Business limits documented | Met | Request pool, duplicate cache, proof and session-password lifetimes, retention: UPGRADING section 10, radius-conformity.md. |
| V2.2.1 | 1 | Positive input validation | Met | Packets: structure, lengths, known sender, authenticators. Configuration: allow lists for protocols, CIDR syntax, secret policy. |
| V2.2.2 | 1 | Validation at a trusted layer | Met | Everything is validated in the server. |
| V2.2.3 | 2 | Related data items consistent | Met | Realm must belong to the device; an accounting proof must match user, device and time; a device can only end its own sessions. |
| V2.3.1 | 1 | Steps in order | Met | An Accounting Start creates a session only after a login by the same user through the same device (`AcceptProof`; `AccountingIT`). |
| V2.3.2 | 2 | Business limits enforced | Met | As documented; unit and integration tests. |
| V2.3.3 | 2 | Transactions | Met | Work runs in `KeycloakModelUtils.runJobInTransaction`; the reply is sent after the commit, and a failure sends none. |
| V2.3.4 | 2 | Locking of single-use resources | Met | An OTP code is claimed in Keycloak's single-use store, so it cannot be used twice, also not by two logins at the same moment (`OtpIT` tests reuse). |
| V2.4.1 | 2 | Anti-automation | Met | Keycloak brute force detection is consulted and fed; bounded request pool; unknown senders are dropped (`LockoutIT`, finding H8). |

## V3 Web Frontend Security

| Requirement | Level | Topic | Status | Implementation, test or reason |
|---|---|---|---|---|
| V3.2.1 | 1 | Content interpretation | Keycloak | The plugin serves no browser content of its own; pages, cookies and headers are Keycloak's. |
| V3.2.2 | 1 | Safe text rendering | Keycloak | The plugin serves no browser content of its own; pages, cookies and headers are Keycloak's. |
| V3.3.1 | 1 | Cookie Secure attribute | Keycloak | The plugin serves no browser content of its own; pages, cookies and headers are Keycloak's. |
| V3.3.2 | 2 | Cookie SameSite | Keycloak | The plugin serves no browser content of its own; pages, cookies and headers are Keycloak's. |
| V3.3.3 | 2 | Cookie __Host- prefix | Keycloak | The plugin serves no browser content of its own; pages, cookies and headers are Keycloak's. |
| V3.3.4 | 2 | Cookie HttpOnly | Keycloak | The plugin serves no browser content of its own; pages, cookies and headers are Keycloak's. |
| V3.4.1 | 1 | HSTS | Keycloak | The plugin serves no browser content of its own; pages, cookies and headers are Keycloak's. |
| V3.4.2 | 1 | CORS allow list | Keycloak | The plugin serves no browser content of its own; pages, cookies and headers are Keycloak's. |
| V3.4.3 | 2 | Content-Security-Policy | Keycloak | The plugin serves no browser content of its own; pages, cookies and headers are Keycloak's. |
| V3.4.4 | 2 | X-Content-Type-Options | Keycloak | The plugin serves no browser content of its own; pages, cookies and headers are Keycloak's. |
| V3.4.5 | 2 | Referrer-Policy | Keycloak | The plugin serves no browser content of its own; pages, cookies and headers are Keycloak's. |
| V3.4.6 | 2 | frame-ancestors | Keycloak | The plugin serves no browser content of its own; pages, cookies and headers are Keycloak's. |
| V3.5.1 | 1 | CSRF protection | Keycloak | The plugin serves no browser content of its own; pages, cookies and headers are Keycloak's. |
| V3.5.2 | 1 | CORS preflight | Keycloak | The plugin serves no browser content of its own; pages, cookies and headers are Keycloak's. |
| V3.5.3 | 1 | Safe HTTP methods | Met | The REST call that changes state (`logout`) is a POST; it was a GET in 1.x (finding K6). It authenticates with a bearer token, not a cookie. |
| V3.5.4 | 2 | Separate origins | Keycloak | The plugin serves no browser content of its own; pages, cookies and headers are Keycloak's. |
| V3.5.5 | 2 | postMessage origin | Keycloak | The plugin serves no browser content of its own; pages, cookies and headers are Keycloak's. |
| V3.7.1 | 2 | Supported client-side technologies | Keycloak | The plugin serves no browser content of its own; pages, cookies and headers are Keycloak's. |
| V3.7.2 | 2 | Redirects to allow-listed targets | Keycloak | The plugin serves no browser content of its own; pages, cookies and headers are Keycloak's. |

## V4 API and Web Service

| Requirement | Level | Topic | Status | Implementation, test or reason |
|---|---|---|---|---|
| V4.1.1 | 1 | Content-Type on responses | Met | REST methods declare `application/json`. |
| V4.1.2 | 2 | HTTP to HTTPS redirects | Keycloak | Keycloak HTTP configuration. |
| V4.1.3 | 2 | Intermediary headers | Keycloak | Keycloak proxy settings. The plugin takes client addresses from the socket, not from headers. |
| V4.2.1 | 2 | HTTP message boundaries | Keycloak | Keycloak HTTP server. For RADIUS over TLS the frame length is checked by `RadSecFrameGuard`. |
| V4.3.1 | 2 | GraphQL | N/A | Not used. |
| V4.3.2 | 2 | GraphQL | N/A | Not used. |
| V4.4.1 | 1 | WebSocket | N/A | Not used. |
| V4.4.2 | 2 | WebSocket | N/A | Not used. |
| V4.4.3 | 2 | WebSocket | N/A | Not used. |
| V4.4.4 | 2 | WebSocket | N/A | Not used. |

## V5 File Handling

| Requirement | Level | Topic | Status | Implementation, test or reason |
|---|---|---|---|---|
| V5.1.1 | 2 | File upload, storage, download | N/A | No files are accepted from or served to users. Dictionary and certificate paths come from the server configuration. |
| V5.2.1 | 1 | File upload, storage, download | N/A | No files are accepted from or served to users. Dictionary and certificate paths come from the server configuration. |
| V5.2.2 | 1 | File upload, storage, download | N/A | No files are accepted from or served to users. Dictionary and certificate paths come from the server configuration. |
| V5.2.3 | 2 | File upload, storage, download | N/A | No files are accepted from or served to users. Dictionary and certificate paths come from the server configuration. |
| V5.3.1 | 1 | File upload, storage, download | N/A | No files are accepted from or served to users. Dictionary and certificate paths come from the server configuration. |
| V5.3.2 | 1 | File upload, storage, download | N/A | No files are accepted from or served to users. Dictionary and certificate paths come from the server configuration. |
| V5.4.1 | 2 | File upload, storage, download | N/A | No files are accepted from or served to users. Dictionary and certificate paths come from the server configuration. |
| V5.4.2 | 2 | File upload, storage, download | N/A | No files are accepted from or served to users. Dictionary and certificate paths come from the server configuration. |
| V5.4.3 | 2 | File upload, storage, download | N/A | No files are accepted from or served to users. Dictionary and certificate paths come from the server configuration. |

## V6 Authentication

| Requirement | Level | Topic | Status | Implementation, test or reason |
|---|---|---|---|---|
| V6.1.1 | 1 | Brute force controls documented | Met | hardening.md section 5, threat-model.md, README. |
| V6.1.2 | 2 | Context-specific word list | Operator | Keycloak password policy (deny list) of the realm; it also applies to RADIUS passwords. |
| V6.1.3 | 2 | Authentication pathways documented | Met | README "Passwords and protocols"; residual risk R4 in the threat model. |
| V6.2.1 | 1 | Minimum password length | Operator | Realm password policy; enforced for RADIUS passwords too (`UpdateRadiusPassword`). |
| V6.2.2 | 1 | Users can change their password | Keycloak | Keycloak account console; the RADIUS password through its required action. |
| V6.2.3 | 1 | Change requires the current password | **Partial** | Keycloak password: Keycloak. RADIUS password: set in a required action directly after a Keycloak login, without asking for the old RADIUS password. |
| V6.2.4 | 1 | Check against common passwords | Operator | Realm password policy (deny list). |
| V6.2.5 | 1 | No composition rules | Operator | Realm password policy. |
| V6.2.6 | 1 | Masked password fields | Keycloak | Keycloak login theme. |
| V6.2.7 | 1 | Paste and password managers | Keycloak | Keycloak login theme. |
| V6.2.8 | 1 | Password verified as received | Met | No truncation or case change. With OTP the documented format is password followed by the code, and the code is split off. |
| V6.2.9 | 2 | Long passwords | Met | PAP carries up to 128 bytes (RFC 2865), the OTP code included; no lower limit is added (finding L6; `LongPasswordIT`). |
| V6.2.10 | 2 | No forced rotation | Operator | Passwords expire only if the realm policy says so; the plugin then follows it. |
| V6.2.11 | 2 | Word list enforced | Operator | Realm password policy. |
| V6.2.12 | 2 | Breached password check | Operator | Realm password policy (deny list file); Keycloak has no online breach check. |
| V6.3.1 | 1 | Brute force controls implemented | Met | Finding K3; `LockoutIT`. A realm without brute force detection is not served (finding E1), unless `requireBruteForceDetection` is switched off. |
| V6.3.2 | 1 | No default accounts | Met | No accounts, no default secrets; known default secrets are refused at start (finding H14). |
| V6.3.3 | 2 | Multi-factor authentication | **Partial** | Password plus OTP is supported and enforced for every user who has an OTP credential. Whether all users must have one is realm configuration. No phishing-resistant factor over RADIUS (residual risk R3). |
| V6.3.4 | 2 | Consistent strength across pathways | Met | Lockout, disabled accounts, required actions and password expiry apply to RADIUS as to the browser (findings H1, H6; `AccountStateIT`). Residual risk R4. |
| V6.4.1 | 1 | Generated initial secrets | Met | Session passwords: 24 random characters, 5 minutes. A temporary Keycloak password blocks RADIUS until it is changed. |
| V6.4.2 | 1 | No hints or secret questions | N/A | None. |
| V6.4.3 | 2 | Password reset | Keycloak | Keycloak. |
| V6.4.4 | 2 | Lost factor | Operator | Organisational process; Keycloak credential management. |
| V6.5.1 | 2 | One-time codes usable once | Met | Finding H5; `OtpIT`. A login that needed a code is refused when the code cannot be used up (finding E3). |
| V6.5.2 | 2 | Lookup secrets hashed | Keycloak | Recovery codes are Keycloak's and are not accepted over RADIUS. |
| V6.5.3 | 2 | OTP seeds from a CSPRNG | Keycloak | Keycloak. |
| V6.5.4 | 2 | Entropy of codes | Keycloak | Keycloak OTP policy (6 or 8 digits). |
| V6.5.5 | 2 | Lifetime of codes | Keycloak | Keycloak OTP policy (period and look-around window). |
| V6.6.1 | 2 | Out-of-band authentication | N/A | No SMS, push or other out-of-band mechanism. |
| V6.6.2 | 2 | Out-of-band authentication | N/A | No SMS, push or other out-of-band mechanism. |
| V6.6.3 | 2 | Out-of-band authentication | N/A | No SMS, push or other out-of-band mechanism. |
| V6.8.1 | 2 | Assertions from an identity provider | N/A | The plugin is part of the identity provider and consumes no assertions. Federation (LDAP, Kerberos) is Keycloak's. |
| V6.8.2 | 2 | Assertions from an identity provider | N/A | The plugin is part of the identity provider and consumes no assertions. Federation (LDAP, Kerberos) is Keycloak's. |
| V6.8.3 | 2 | Assertions from an identity provider | N/A | The plugin is part of the identity provider and consumes no assertions. Federation (LDAP, Kerberos) is Keycloak's. |
| V6.8.4 | 2 | Assertions from an identity provider | N/A | The plugin is part of the identity provider and consumes no assertions. Federation (LDAP, Kerberos) is Keycloak's. |

## V7 Session Management

| Requirement | Level | Topic | Status | Implementation, test or reason |
|---|---|---|---|---|
| V7.1.1 | 2 | Session timeouts documented | Operator | Sessions created by accounting are Keycloak user sessions with the realm's SSO timeouts. |
| V7.1.2 | 2 | Concurrent sessions documented | **Accepted** | Documented here: the plugin does not limit the number of parallel RADIUS sessions of a user. Limit it on the device (for example Simultaneous-Use). |
| V7.1.3 | 2 | Session systems documented | Met | README "Accounting and sessions"; radius-disconnect-plugin README. |
| V7.2.1 | 1 | Token verification at the backend | Met | REST: bearer tokens verified by Keycloak. Accounting: the `Class` proof is verified by the server. |
| V7.2.2 | 1 | Dynamically generated tokens | Met | Keycloak sessions and a per-login proof. The shared secret authenticates a device, not a user session. |
| V7.2.3 | 1 | Entropy of reference tokens | Keycloak | Keycloak session ids. The proof carries a 128-bit MAC. |
| V7.2.4 | 1 | New session on authentication | Met | Every Accounting Start with a fresh proof creates a new Keycloak session. |
| V7.3.1 | 2 | Inactivity timeout | **Partial** | Realm SSO idle timeout. With the disconnect plugin and `coa.useCoA` the device is told to end the session; without it the network session continues until the device ends it. Then use Session-Timeout or Idle-Timeout reply attributes. |
| V7.3.2 | 2 | Absolute session lifetime | **Partial** | As V7.3.1, with the realm SSO maximum. |
| V7.4.1 | 1 | Terminated sessions cannot be used | Met | Accounting Stop removes the Keycloak session; a Keycloak logout sends a Disconnect-Request (`DisconnectIT`). A device that refuses is reported as `LOGOUT_ERROR`. |
| V7.4.2 | 1 | Sessions end when an account is disabled or deleted | **Partial** | New logins are refused at once. Existing network sessions end when Keycloak removes the user's sessions (deletion, or an administrator signing the user out), which triggers the Disconnect-Request. Disabling alone does not disconnect. |
| V7.4.3 | 2 | Terminate other sessions after a credential change | Keycloak | Keycloak. |
| V7.4.4 | 2 | Visible logout | N/A | No pages. |
| V7.4.5 | 2 | Administrators can end sessions | Met | Admin console sign-out and REST `logout`, both followed by a Disconnect-Request. |
| V7.5.1 | 2 | Re-authentication for sensitive changes | Keycloak | Keycloak. |
| V7.5.2 | 2 | Users see and end their sessions | Keycloak | Keycloak account console lists the sessions created by accounting. |
| V7.6.1 | 2 | RP and IdP session lifetime | N/A | No relying party in the plugin. |
| V7.6.2 | 2 | No session without user action | Met | A session needs a login by the user: accounting alone cannot create one (finding "accounting without authentication"). |

## V8 Authorization

| Requirement | Level | Topic | Status | Implementation, test or reason |
|---|---|---|---|---|
| V8.1.1 | 1 | Authorisation rules documented | Met | README "RADIUS attributes" and "Rules"; REST roles in the disconnect README. |
| V8.1.2 | 2 | Field-level rules documented | Met | The REST answers have fixed fields, listed in the disconnect README; none is writable. |
| V8.2.1 | 1 | Function-level access | Met | REST: client roles `view-radius-sessions` and `manage-radius-sessions`. Devices: protocols and accounting per client. |
| V8.2.2 | 1 | Object-level access | Met | REST queries are limited to the realm of the token; a device can only end its own sessions (`SessionApiIT`, `DisconnectIT`). |
| V8.2.3 | 2 | Field-level access | Met | The shared secret was removed from the REST model (finding K7). |
| V8.3.1 | 1 | Enforced at a trusted layer | Met | All decisions are taken in the server; rules fail closed (findings H2-H4; `AttributeRulesIT`). |
| V8.4.1 | 2 | Tenant separation | Met | A realm is the tenant. Devices are bound to realms (finding H10; `NasClientIT`); the REST resource is created per request (finding K6). |

## V9 Self-contained Tokens

| Requirement | Level | Topic | Status | Implementation, test or reason |
|---|---|---|---|---|
| V9.1.1 | 1 | Signature or MAC validated | Met | Bearer tokens: Keycloak. `Class` proof: HMAC verified before its content is used. |
| V9.1.2 | 1 | Algorithm allow list | Met | The proof uses one fixed algorithm and has a version byte; tokens: Keycloak. |
| V9.1.3 | 1 | Keys from trusted sources | Met | Realm keys only. |
| V9.2.1 | 1 | Validity period checked | Met | Proof: 5 minutes with 60 seconds clock tolerance (`AcceptProofTest`). Tokens: Keycloak. |
| V9.2.2 | 2 | Token type and purpose | Met | The proof key is derived for this purpose only. The session password is issued in ID tokens and userinfo, not in access tokens (finding H9). |
| V9.2.3 | 2 | Audience | **Partial** | The REST API authorises on `resource_access` of the realm's RADIUS client, which only tokens meant for that client carry; the `aud` claim itself is not compared. Same approach as Keycloak's admin API. |
| V9.2.4 | 2 | Audience restriction by the issuer | Keycloak | Keycloak. |

## V10 OAuth and OIDC

| Requirement | Level | Topic | Status | Implementation, test or reason |
|---|---|---|---|---|
| V10.1.1 | 2 | Generic OAuth and OIDC Security | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.1.2 | 2 | Generic OAuth and OIDC Security | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.2.1 | 2 | OAuth Client | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.2.2 | 2 | OAuth Client | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.3.1 | 2 | OAuth Resource Server | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.3.2 | 2 | OAuth Resource Server | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.3.3 | 2 | OAuth Resource Server | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.3.4 | 2 | OAuth Resource Server | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.4.1 | 1 | OAuth Authorization Server | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.4.2 | 1 | OAuth Authorization Server | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.4.3 | 1 | OAuth Authorization Server | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.4.4 | 1 | OAuth Authorization Server | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.4.5 | 1 | OAuth Authorization Server | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.4.6 | 2 | OAuth Authorization Server | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.4.7 | 2 | OAuth Authorization Server | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.4.8 | 2 | OAuth Authorization Server | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.4.9 | 2 | OAuth Authorization Server | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.4.10 | 2 | OAuth Authorization Server | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.4.11 | 2 | OAuth Authorization Server | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.5.1 | 2 | OIDC Client | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.5.2 | 2 | OIDC Client | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.5.3 | 2 | OIDC Client | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.5.4 | 2 | OIDC Client | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.5.5 | 2 | OIDC Client | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.6.1 | 2 | OpenID Provider | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.6.2 | 2 | OpenID Provider | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.7.1 | 2 | Consent Management | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.7.2 | 2 | Consent Management | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |
| V10.7.3 | 2 | Consent Management | Keycloak | OAuth and OpenID Connect are Keycloak's. The plugin adds one protocol mapper (the session password, ID token and userinfo only) and no endpoints. |

## V11 Cryptography

| Requirement | Level | Topic | Status | Implementation, test or reason |
|---|---|---|---|---|
| V11.1.1 | 2 | Key management policy | **Partial** | The life cycle of every key is documented (radius-conformity.md, "Key management"). A formal policy according to a standard is the organisation's. |
| V11.1.2 | 2 | Cryptographic inventory | Met | radius-conformity.md. |
| V11.2.1 | 2 | Validated implementations | Met | JDK providers and Netty TLS. Exception: the legacy MSCHAPv2 primitives (opt-in). |
| V11.2.2 | 2 | Crypto agility | **Partial** | Own formats are versioned. The algorithms of RADIUS over UDP are fixed by the protocol; TLS versions and suites are constants in the code. |
| V11.2.3 | 2 | 128-bit security | **Accepted** | Met for RadSec, stored passwords and the proof. Not met by RADIUS over UDP (MD5 and a shared secret): residual risk R1. |
| V11.3.1 | 1 | No insecure modes | **Accepted** | Own encryption uses GCM. MSCHAPv2 uses single DES as its definition requires: opt-in, residual risk R2. |
| V11.3.2 | 1 | Approved ciphers | Met | AES-256-GCM; TLS AEAD suites. |
| V11.3.3 | 2 | Authenticated encryption | Met | AES-GCM; a changed value is refused (`CredentialCipherTest`). |
| V11.4.1 | 1 | Approved hash functions | **Accepted** | Own code uses SHA-256. RADIUS itself requires MD5; CHAP and MSCHAPv2 use MD5, MD4 and SHA-1: residual risks R1 and R2. |
| V11.4.2 | 2 | Password hashing | **Accepted** | Keycloak passwords: Keycloak (Argon2 or PBKDF2). RADIUS passwords must be recoverable for CHAP and MSCHAPv2 and are encrypted, not hashed: opt-in, residual risk R2. |
| V11.4.3 | 2 | Collision-resistant hashes for integrity | Met | HMAC-SHA-256 for the proof, SHA-256 for certificate fingerprints. HMAC-MD5 (protocol) does not rely on collision resistance. |
| V11.4.4 | 2 | Keys derived from passwords | N/A | No key is derived from a password. The encryption key is 256 random bits; the proof key is derived from a random realm key. |
| V11.5.1 | 2 | Secure random values | Met | `SecureRandom` everywhere, without modulo bias (finding "middle and low"). |
| V11.6.1 | 2 | Key generation and signatures | Operator | TLS keys and certificates are created by the administrator (example with P-256 in the RadSec README); verification by the JDK. |

## V12 Secure Communication

| Requirement | Level | Topic | Status | Implementation, test or reason |
|---|---|---|---|---|
| V12.1.1 | 1 | TLS versions | Met | RadSec: TLS 1.3 and 1.2 only, 1.3 preferred (`RadSecTlsTest`, `RadSecIT`). HTTPS: Keycloak. |
| V12.1.2 | 2 | Cipher suites | Met | AEAD suites with forward secrecy only. |
| V12.1.3 | 2 | Client certificates validated | Met | Chain to the configured CA, then identity against `radsec.clients` (finding K5; `RadSecIT`). |
| V12.2.1 | 1 | HTTPS for external services | Keycloak | Keycloak; hardening.md section 7. |
| V12.2.2 | 1 | Publicly trusted certificates | Operator | Keycloak HTTPS configuration. |
| V12.3.1 | 2 | Encrypted protocol for all connections | **Accepted** | RadSec is available for device connections. RADIUS over UDP, the upstream proxy and Disconnect-Requests are not encrypted: residual risk R1. |
| V12.3.2 | 2 | TLS clients validate certificates | N/A | The plugin opens no TLS connections. |
| V12.3.3 | 2 | TLS between internal HTTP services | Keycloak | Keycloak. |
| V12.3.4 | 2 | Trusted certificates for internal TLS | Met | RadSec trusts only the configured CA file; no "trust all" (finding K5). |

## V13 Configuration

| Requirement | Level | Topic | Status | Implementation, test or reason |
|---|---|---|---|---|
| V13.1.1 | 2 | Communication needs documented | Met | threat-model.md (diagram and boundaries); ports in docker/README. |
| V13.2.1 | 2 | Backend communication authenticated | Met | Shared secret with Message-Authenticator, or mutual TLS, on every RADIUS connection in both directions. |
| V13.2.2 | 2 | Least-privilege accounts | Operator | Database and directory accounts are Keycloak's. The plugin runs inside Keycloak (residual risk R9). |
| V13.2.3 | 2 | No default credentials | Met | Refused at start (`SecretPolicy`, finding H14). |
| V13.2.4 | 2 | Allow list of external systems | Met | `clients`, `radsec.clients`, `upstreams`, `coaAddress`. |
| V13.2.5 | 2 | Allow list for server requests | Met | As V13.2.4; no other outbound traffic. |
| V13.3.1 | 2 | Secrets management solution | **Partial** | Secrets are in `radius.config`, protected by file permissions; the encryption key can come from the environment (a secret store). No vault integration. |
| V13.3.2 | 2 | Least privilege for secrets | Met | Secrets are not in the database, not visible to realm administrators and not returned by the API (findings K7, H15). |
| V13.4.1 | 1 | No source control metadata | Met | The image is built without `.git` (`.dockerignore`); the JARs carry only the commit id. |
| V13.4.2 | 2 | No debug in production | Met | The image opens no debug port; the compose file is marked as demonstration. |
| V13.4.3 | 2 | No directory listings | Keycloak | Keycloak. |
| V13.4.4 | 2 | No HTTP TRACE | Keycloak | Keycloak. |
| V13.4.5 | 2 | Monitoring endpoints not exposed | Operator | Keycloak management port 9000; publish it only where needed. |

## V14 Data Protection

| Requirement | Level | Topic | Status | Implementation, test or reason |
|---|---|---|---|---|
| V14.1.1 | 2 | Sensitive data identified | Met | threat-model.md "Assets". |
| V14.1.2 | 2 | Protection requirements documented | Met | radius-conformity.md (encryption, keys), audit-events.md (what is never logged), `coa.retention`. |
| V14.2.1 | 1 | No secrets in URLs | Met | REST query parameters are an address and a station id; credentials travel in the Authorization header. |
| V14.2.2 | 2 | No sensitive data in caches | Met | The duplicate cache keeps replies for 30 seconds in memory and is bounded; it holds no passwords. |
| V14.2.3 | 2 | No data to third parties | Met | None. |
| V14.2.4 | 2 | Controls implemented as documented | Met | Encryption (`CredentialCipherTest`), retention (`DisconnectIT`), logging (`LogTextTest`). |
| V14.3.1 | 1 | Client-side data protection | Keycloak | No browser code in the plugin. |
| V14.3.2 | 2 | Client-side data protection | Keycloak | No browser code in the plugin. |
| V14.3.3 | 2 | Client-side data protection | Keycloak | No browser code in the plugin. |

## V15 Secure Coding and Architecture

| Requirement | Level | Topic | Status | Implementation, test or reason |
|---|---|---|---|---|
| V15.1.1 | 1 | Remediation time frames | Met | SECURITY.md; Renovate proposes updates. |
| V15.1.2 | 2 | SBOM | Met | CycloneDX SBOM with every release; dependencies from Maven Central and the npm registry, pinned. |
| V15.1.3 | 2 | Resource-demanding functions documented | Met | UPGRADING section 10; threat-model.md. |
| V15.2.1 | 1 | Components within time frames | **Partial** | All dependencies are current, except the RADIUS codec library, which is unmaintained (residual risk R7), and one package with a low-severity vulnerability in three of the demonstration examples (R10). |
| V15.2.2 | 2 | Defences against resource exhaustion | Met | Bounded pool and queue, connection limit, idle timeout, duplicate cache (finding H8; unit tests). |
| V15.2.3 | 2 | No extraneous functionality | Met | The image contains the provider JARs only; tests are a separate module; the theme and CLI leftovers were removed. |
| V15.3.1 | 1 | Only required fields returned | Met | Fixed REST models without secrets (finding K7). |
| V15.3.2 | 2 | Redirects on outbound HTTP | N/A | No outbound HTTP. |
| V15.3.3 | 2 | Mass assignment | N/A | The REST API takes query parameters only; no object binding. |
| V15.3.4 | 2 | Original client address | Met | Events and lockout use the socket address of the packet, not `NAS-IP-Address`. |
| V15.3.5 | 2 | Strict types and comparisons | Met | Java; secrets are compared in constant time. |
| V15.3.6 | 2 | Prototype pollution | N/A | No JavaScript in the plugin. |
| V15.3.7 | 2 | HTTP parameter pollution | Keycloak | JAX-RS parameter binding. |

## V16 Security Logging and Error Handling

| Requirement | Level | Topic | Status | Implementation, test or reason |
|---|---|---|---|---|
| V16.1.1 | 2 | Logging inventory | Met | audit-events.md. |
| V16.2.1 | 2 | Metadata in log entries | Met | Events carry realm, client, user, address and message; timestamps from Keycloak. |
| V16.2.2 | 2 | Synchronised time, time zone | Operator | hardening.md section 7; audit-events.md recommendations. |
| V16.2.3 | 2 | Only documented log destinations | Met | Keycloak events and the Keycloak server log. |
| V16.2.4 | 2 | Machine-readable format | Keycloak | Keycloak JSON logging. |
| V16.2.5 | 2 | Sensitive data not logged | Met | No passwords, codes, secrets or packet contents, at any log level (findings H12, L4). The log of every integration run, at `TRACE`, is searched for them (`ContainerLogCheck`). |
| V16.3.1 | 2 | Authentication logged | Met | `LOGIN` and `LOGIN_ERROR` with the final outcome. |
| V16.3.2 | 2 | Failed authorisation logged | Met | Rule and upstream rejections as `LOGIN_ERROR access_denied`; refused REST calls and realm violations as warnings. |
| V16.3.3 | 2 | Security events and bypass attempts | Met | Dropped packets, accounting without proof, refused connections. |
| V16.3.4 | 2 | Unexpected errors and control failures | Met | TLS failures, undecryptable credentials, refused Disconnect-Requests. |
| V16.4.1 | 2 | Log injection | Met | Values from packets are sanitised (`LogText`, `LogTextTest`); line breaks sent in packets forge no record (`LogContentIT`), and every line of the log of an integration run must be a record (`ContainerLogCheck`). |
| V16.4.2 | 2 | Logs protected | Operator | Deployment. |
| V16.4.3 | 2 | Logs sent to a separate system | Operator | Deployment; recommended in hardening.md. |
| V16.5.1 | 2 | Generic error messages | Met | Every refusal is the same Access-Reject; the reason is only in the event. |
| V16.5.2 | 2 | Secure operation when a dependency fails | Met | An unreachable upstream rejects (`ProxyIT`); a database error sends no answer. |
| V16.5.3 | 2 | Fail closed | Met | Rules, MSCHAPv2 without DES, proxy errors and configuration errors refuse (findings K1, H3, H7). |

## V17 WebRTC

| Requirement | Level | Topic | Status | Implementation, test or reason |
|---|---|---|---|---|
| V17.1.1 | 2 | WebRTC | N/A | Not used. |
| V17.2.1 | 2 | WebRTC | N/A | Not used. |
| V17.2.2 | 2 | WebRTC | N/A | Not used. |
| V17.2.3 | 2 | WebRTC | N/A | Not used. |
| V17.2.4 | 2 | WebRTC | N/A | Not used. |
| V17.3.1 | 2 | WebRTC | N/A | Not used. |
| V17.3.2 | 2 | WebRTC | N/A | Not used. |

## Deviations at a glance

| Requirement | Status | Summary |
|---|---|---|
| V6.2.3 | Partial | Change requires the current password |
| V6.3.3 | Partial | Multi-factor authentication |
| V7.1.2 | Accepted | Concurrent sessions documented |
| V7.3.1 | Partial | Inactivity timeout |
| V7.3.2 | Partial | Absolute session lifetime |
| V7.4.2 | Partial | Sessions end when an account is disabled or deleted |
| V9.2.3 | Partial | Audience |
| V11.1.1 | Partial | Key management policy |
| V11.2.2 | Partial | Crypto agility |
| V11.2.3 | Accepted | 128-bit security |
| V11.3.1 | Accepted | No insecure modes |
| V11.4.1 | Accepted | Approved hash functions |
| V11.4.2 | Accepted | Password hashing |
| V12.3.1 | Accepted | Encrypted protocol for all connections |
| V13.3.1 | Partial | Secrets management solution |
| V15.2.1 | Partial | Components within time frames |

## Findings of the 2.0 code review

K = critical, H = high, M = medium and low (grouped), L = found later, E = found by the
external review of 2.0 (the numbers are those of that review).

| Id | Finding | Status | Evidence |
|---|---|---|---|
| K1 | Upstream proxy answer discarded | Fixed | `ProxyIT` |
| K2 | Group attributes inherited from subgroups | Fixed | `AttributeRulesIT` |
| K3 | No brute force protection | Fixed | `LockoutIT` |
| K4 | No Message-Authenticator (BlastRADIUS) | Fixed | `MessageAuthenticatorIT`, `RadclientIT` |
| K5 | RadSec without client authentication | Fixed | `RadSecIT` |
| K6 | REST provider shared between requests | Fixed | `SessionApiIT`, unit |
| K7 | REST API returned the shared secret | Fixed | `SessionApiIT` |
| K8 | OTP code as only factor without lockout | Fixed | unit |
| H1 | Disabled realm or client still authenticated | Fixed | `AccountStateIT` |
| H2 | `REJECT_RADIUS` on a user ignored | Fixed | `AttributeRulesIT` |
| H3 | Reject and condition rules failed open | Fixed | `AttributeRulesIT` |
| H4 | Service restrictions checked the first service only | Fixed | unit |
| H5 | OTP codes reusable | Fixed | `OtpIT` |
| H6 | Pending required actions did not block | Fixed | `AccountStateIT` |
| H7 | MSCHAPv2 failed open without DES | Fixed | unit |
| H8 | Unbounded thread pool, no duplicate detection | Fixed | `MessageAuthenticatorIT` (retransmission), unit, `LoadLT` (overload), `HostileWT` (floods of packets that must be refused, repeated requests), `SoakWT` |
| H9 | Session password in access tokens | Fixed | `SessionPasswordIT` |
| H10 | No binding between device and realm | Fixed | `NasClientIT` |
| H11 | Proxy client pipeline and timer leak | Fixed | `ProxyIT` |
| H12 | RadSec framing, limits, payload logging | Fixed | `RadSecIT`, unit |
| H13 | Docker image: unverified download, logged secret, old base | Fixed | image smoke test |
| H14 | Default shared secret | Fixed | unit, image smoke test |
| H15 | Secrets and RADIUS passwords in plain text in the database | Fixed | unit; `PapAuthenticationIT` (a password of 1.x before and after it is encrypted; no integration test for expiry) |
| H16 | CoA destination from the packet or DNS; narrow columns | Fixed | `DisconnectIT` |
| M1 | Answer sent before commit; success logged before rules; accounting acknowledged on failure | Fixed | `LockoutIT`, `ProxyIT`, unit |
| M2 | Accounting created sessions without authentication | Fixed | `AccountingIT` |
| M3 | Client address in events taken from `NAS-IP-Address` | Fixed | `LockoutIT` |
| M4 | Unsynchronised static collections; `close()` without effect | Fixed | unit |
| M5 | RADIUS password without realm policy or expiry | Fixed | unit |
| M6 | Cluster lock key, blocking I/O in a transaction, no retention or indexes | Fixed | `DisconnectIT` (H2 database only) |
| M7 | Non-constant comparisons, modulo bias | Fixed | unit |
| M8 | CI: unpinned actions, no permissions, signing password on the command line | Fixed | workflows |
| M9 | Dead material: admin theme, CLI scripts, old CI services | Removed |  |
| M10 | LGPL library shaded without notice | Fixed | `NOTICE` |
| L1 | Unmaintained RADIUS library (plan phase 3) | Accepted risk R7 | see radius-conformity.md |
| L2 | Values from packets written to the log unfiltered (found while filling in this matrix) | Fixed | `LogTextTest` |
| E1 | RADIUS logins without a guessing limit in a realm without brute force detection | Fixed: such a realm is not served | `LockoutIT`, unit |
| E2 | TOTP codes of a later period refused, where Keycloak accepts them | Fixed | `OtpIT`, unit |
| E3 | A login passed when its OTP code could not be found to use up | Fixed | unit |
| E4 | A session password is accepted without OTP | Accepted risk R12, documented | unit |
| E5 | A client without `realms` could use every realm | Fixed: `realms` is required, `"*"` is explicit | unit |
| E6 | Device names of 1.x sessions matched any address in a configured range | Fixed: exact address only | unit |
| E7 | Every attribute of an upstream Access-Accept reached the device | Optional `replyAttributes`; accepted risk R11 without it | unit |
| E8 | Netty version that Keycloak ships | Not in the plugin: Netty is provided by Keycloak | follows the Keycloak release |
| E9 | Disconnect replies accepted without Message-Authenticator | By design (RFC 5176); the Response Authenticator is verified. Documentation corrected | unit |
| E10 | MSCHAPv2 attributes copied without a length check | Fixed | unit |
| E11 | Accounting Stop accepted from any device | Fixed: only the device that started the session | `RadSecIT`, unit |
| E12 | `Class` proof usable for several sessions | Fixed: one proof, one session | `AccountingIT`, unit |
| E13 | RADIUS passwords of 1.x stayed readable until changed | Fixed: encrypted at first use | `PapAuthenticationIT`, unit |
| E14 | Permissions of `radius.config` not checked | Warning at start | unit |
| E15 | RadSec default for `requireMessageAuthenticator` | By design, documented in the RadSec README | |
| E16 | A remaining password works where the browser flow is passwordless | Accepted risk R12, documented | |
| E17 | Unmaintained RADIUS library | Accepted risk R7 (same as L1) | see radius-conformity.md |
| L3 | Vendor attributes wrapped twice when the proxy merged two Access-Accepts (found while testing E7) | Fixed | unit |
| L4 | With `DEBUG` for `org.tinyradius` the library wrote every received packet to the log, each attribute raw on a line of its own: line breaks from a packet forged records, and the proof in `Class` and CHAP or MSCHAPv2 material were readable (found by the log check of the integration tests) | Fixed: the plugin decodes UDP packets itself and logs kind, identifier and peer only | `LogContentIT`, `ContainerLogCheck`, unit |
| L5 | The UDP server looked its handlers up on network threads, in the session of the start that Keycloak was closing meanwhile: Keycloak could fail to start, now and then (seen once in the image smoke test) | Fixed: looked up by the starting thread | unit |
| L6 | A PAP password of more than 32 bytes got no answer: the library reads two blocks of the User-Password attribute and fails on a third. A password of 27 characters with an OTP code behind it was already too long (reported for 1.x, issue 782 of the original project; no test used a password of more than 16 bytes) | Fixed: the password is decoded by the plugin (`PapPassword`) | `LongPasswordIT` (also with FreeRADIUS `radclient`), unit |
| L7 | A request of more than 2048 bytes got no answer: the UDP server read a datagram into Netty's default buffer of 2048 bytes, the rest was dropped and the guard refused what was left as malformed. RADIUS allows 4096 bytes (found by `HostileWT`; no test sent a request that long) | Fixed: the buffer holds the longest packet | `HostileWT`, unit |
| L8 | A User-Name or a realm name with a NUL character went to the database, which refuses such a value: the login was rejected, but with an SQL error and a stack trace in the log for every request. Only a device that knows its secret can send it (found by the log check of `HostileWT`) | Fixed: such a name is not looked up; the request is rejected as for an unknown user. `LogText.safe` now also replaces the mark a decoder leaves for bytes that were no text (U+FFFD), which such a name brought into the event | `HostileWT`, unit |
| L9 | A request with an EAP message was rejected through an exception, with an error and a stack trace in the log for every request (found by the log check of `HostileWT`) | Fixed: rejected before a protocol is chosen, with one warning that names the device | `HostileWT`, unit |
| L10 | Netty's count of unpooled memory (`netty_allocator_memory_used`) rose by about 570 bytes a login and never fell: to write a packet, and to check the authenticator of an accounting request, the RADIUS library takes buffers from Netty that it does not release. The collector freed them, so no memory was lost, but the meter looked like a leak (found by the soak run of an hour) | Fixed: the plugin writes packets itself (`PacketBytes`), byte for byte as the library did, and checks that authenticator itself | `SoakWT`, unit |

Known limits of the evidence: the database migration is tested on a new H2 database and
on a PostgreSQL database that 1.x has used (`UpgradeIT`), not on another database and not
in a cluster; the floods of the load tests are paced and come from one
address ([load-testing.md](../load-testing.md)); stored
password encryption, password expiry and clients without Message-Authenticator are covered
by unit tests only.
