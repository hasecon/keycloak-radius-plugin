# Radius OTP Password Example (Google Authenticator)

> **Demonstration code.** Known passwords and secrets, a development Keycloak, and a RADIUS client
> that knows only what the examples need. Do not copy it into production. Read
> [Running an example](../README.md#running-an-example) first.

# Build and Start
1. start Keycloak with the plugins and a `radius.config` for the examples: see
   [Running an example](../README.md#running-an-example)
2. open [http://localhost:8090/]() and initialize master realm with login/password. ![initRealm](../../docs/importRealm2.png)
3. open Administration Console
4. import realm from file [Realm.json](Realm.json) ![importRealm](../../docs/importRealm.png)
5. add User test/test for realm otpPassword ![createUser](../../docs/createUser.png)![setPassword_1](../../docs/setPassword_1.png)
6. imporsonate user and logout ![impersonateUserExample](../../docs/impersonateUserExample.png) ![impersonateUserExample2](../../docs/impersonateUserExample2.png)
7. login to realm as user test and configure otp ![impersonateUserExample3](../../docs/impersonateUserExample3.png) ![impersonateUserExample4](../../docs/impersonateUserExample4.png)
8. install example
<pre>
cd Examples/OTPPasswordJSExample
npm ci
node server.js
</pre>
7. open [http://localhost:3001/](http://localhost:3001/)
8. type login test<OTP Password> ![otpPasswordClient](../../docs/otpPasswordClient.png) ![otp](../../docs/otp.png)
9. click the "connect To Radius Server"

"SUCCESS"



