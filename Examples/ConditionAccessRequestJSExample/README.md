# Radius REJECT_ , ACCEPT_ example

> **Demonstration code.** Known passwords and secrets, a development Keycloak, and a RADIUS client
> that knows only what the examples need. Do not copy it into production. Read
> [Running an example](../README.md#running-an-example) first.

# Build and Start
1. start Keycloak with the plugins and a `radius.config` for the examples: see
   [Running an example](../README.md#running-an-example)
2. open [http://localhost:8090/]() and initialize master realm with login/password. ![initRealm](../../docs/initRealm.png)
3. open Administration Console
4. import realm from file [Realm.json](Realm.json) ![importRealm](../../docs/ImportRealm3.png)

|     User    |     password    |      ROLE        |
|:------------|:----------------|:-----------------|
| rejectUser  | rejectUser      | REJECT_ROLE      |
| acceptUser  | acceptUser      | ACCEPT_ROLE      |

|     ROLE     |               ATTRIBUTES                    |
|:-------------|:--------------------------------------------|
| REJECT_ROLE  | REJECT_NAS-IP-Address = 192.168.88.1        |
| ACCEPT_ROLE  | ACCEPT_NAS-IP-Address = 192.168.88.1        |

5. install example
<pre>
cd Examples/ConditionAccessRequestJSExample
npm ci
npm run start
</pre>
6. open [http://localhost:3001/](http://localhost:3001/)
7. type login and password
8. click the "connect To Radius Server"

|     User    |     password    |   NAS-IP-Address      | Test Status |
|:------------|:----------------|:----------------------|:------------|
| rejectUser  | rejectUser      | 192.168.88.1          | REJECT      |
| rejectUser  | rejectUser      | 192.168.88.2          | ACCEPT      |
| acceptUser  | acceptUser      | 192.168.88.1          | ACCEPT      |
| acceptUser  | acceptUser      | 192.168.88.2          | REJECT      |



