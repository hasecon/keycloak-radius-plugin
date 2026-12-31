# Keycloak RADIUS examples

> **Demonstration code, not production code.**
>
> - The realms contain users and clients with known passwords and secrets.
> - The applications talk RADIUS with [lib/radius-client.js](./lib/radius-client.js), a
>   client of about 250 lines that knows PAP and the few attributes the examples
>   send. It signs its requests with Message-Authenticator and checks the answers, so the
>   examples work with the default settings of the plugin.
> - The examples were written for version 1 of the plugin. For 2.0 their dependencies were
>   pinned, the realms and the code were adapted to the new defaults, and every
>   application starts. The complete walk-through of each example has not been repeated
>   with 2.0; continuous integration installs them and runs the tests of the client.
>
> Run them on your own machine, against a Keycloak that holds nothing of value.

| Example                                                              | Description                                                                              |
|----------------------------------------------------------------------|------------------------------------------------------------------------------------------|
| [ConditionAccessRequestJSExample](./ConditionAccessRequestJSExample) | Reject and accept by condition                                                           |
| [LdapOtpExample](./LdapOtpExample)                                   | LDAP password with OTP                                                                   |
| [OneTimePasswordJSExample](./OneTimePasswordJSExample)               | RADIUS and OIDC together: a password for one session                                     |
| [OTPPasswordJSExample](./OTPPasswordJSExample)                       | Password with OTP                                                                        |
| [RadiusAuthorizationJSExample](./RadiusAuthorizationJSExample)       | Attributes assigned by a JavaScript policy                                               |
| [RadiusDefaultRealmJSExample](./RadiusDefaultRealmJSExample)         | A RADIUS client that cannot send a realm attribute                                       |
| [RadiusServiceAccountJSExample](./RadiusServiceAccountJSExample)     | A backend service that logs in to RADIUS with its service account                        |
| [WebAuthnJSExample](./WebAuthnJSExample)                             | Web login with a fingerprint or security key, then RADIUS with a password for one session |

## Running an example

1. **Start a development Keycloak with the plugins** (needs JDK 21 and `bash`):

   ```sh
   cd keycloak
   ./init.sh            # once per Keycloak version: downloads the release
   ./buildAndStart.sh   # http://localhost:8090
   ```

   The first start creates `keycloak/target/keycloak/keycloak-<version>/config/radius.config`
   with a random shared secret for RADIUS clients on this machine.

2. **Create the administrator** at http://localhost:8090/ and **import the realm file** of
   the example (Realm settings → Action → Partial import, or "Create realm" with the file).

3. **Start the example:**

   ```sh
   cd Examples/<example>
   npm ci
   npm start
   ```

4. In the form of the example, enter the **shared secret from `radius.config`**, not the
   word `secret` that the screenshots show.

What changed for the examples in 2.0 is listed in [UPGRADING.md](../UPGRADING.md). In short:
a correct password is checked with PAP against the Keycloak credentials, so users no
longer need the "Update Radius Password" action; the password for one session is in the
ID token instead of the access token; a service account can only log in to RADIUS with
its client secret when its client has the attribute `radius.serviceAccountPassword=true`.
