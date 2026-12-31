# WebAuthn Authorization Example (Passwordless login)

> **Demonstration code.** Known passwords and secrets, a development Keycloak, and a RADIUS client
> that knows only what the examples need. Do not copy it into production. Read
> [Running an example](../README.md#running-an-example) first.

 - authorize to radius using fingerprint or fido u2f, FIDO2 (yubikey or analogs).
 - Password sync with access token(if token expired then password also expired)
 - during refresh token, session password will be updated.

# Build and Start
1. start Keycloak with the plugins and a `radius.config` for the examples: see
   [Running an example](../README.md#running-an-example)
2. open [http://localhost:8090/]() and initialize master realm with login/password. ![initRealm](../../docs/initRealm.png)
3. open Administration Console
4. import realm from file [realm.json](./realm.json) ![importRealm](../../docs/importRealm.png)
6. install example
<pre>
cd Examples/WebAuthnJSExample
npm ci
node server.js
</pre>
7. open [http://localhost:3000/](http://localhost:3000/)
8. type username(user) ![](../../docs/username.png)
9. register your fingerprint or security key (Yubikey or analogs)
 ![](../../docs/securityKeyOrFingerPrintRegistration.png)
 ![](../../docs/WebAuthNameLabel.png)
10. click the "connect To Radius Server" ![testOneTimePassword](../../docs/testOneTimePassword.png)




