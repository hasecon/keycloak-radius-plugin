# Radius OneTime Password Example (OIDC)

> **Demonstration code.** Known passwords and secrets, a development Keycloak, and a RADIUS client
> that knows only what the examples need. Do not copy it into production. Read
> [Running an example](../README.md#running-an-example) first.

 - authorize to radius using OIDC connection.
 - Password sync with access token(if token expired then pasword also expired)
 - during refresh token, password will be updated.
 - password can be used only once

# Build and Start
1. start Keycloak with the plugins and a `radius.config` for the examples: see
   [Running an example](../README.md#running-an-example)
2. open [http://localhost:8090/]() and initialize master realm with login/password. ![initRealm](../../docs/initRealm.png)
3. open Administration Console
4. import realm from file [Realm.json](Realm.json) ![importRealm](../../docs/importRealm.png)
5. add User test/test for realm oneTimePassword ![createUser](../../docs/createUser.png)![setPassword_1](../../docs/setPassword_1.png)
6. install example
<pre>
cd Examples/OneTimePasswordJSExample
npm ci
node server.js
</pre>
7. open [http://localhost:3000/](http://localhost:3000/)
8. type login and password(test/test)
9. click the "connect To Radius Server" ![testOneTimePassword](../../docs/testOneTimePassword.png)
- Press Once - "SUCCESS"
- all other clicks - "REJECT"
- If you wait 5 mins -  "REJECT"



