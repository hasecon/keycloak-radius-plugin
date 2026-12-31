# Assign Attributes dynamically using javascript policy (https://www.keycloak.org/docs/latest/authorization_services/#_policy_js)

> **Demonstration code.** Known passwords and secrets, a development Keycloak, and a RADIUS client
> that knows only what the examples need. Do not copy it into production. Read
> [Running an example](../README.md#running-an-example) first.

## Example Description
if the current minute is  divisible by 2 then assign attribute "REJECT_RADIUS" and reject access-request even with valid password
## Expected result
|     Current Minute    |     RESULT      |
|:----------------------|:----------------|
|            1          |     REJECT      |
|            2          |     ACCEPT      |
|            3          |     REJECT      |
|            ...        |        ...      |
|            15         |     REJECT      |
|            30         |     ACCEPT      |
|            ...        |        ...      |
|            58         |     ACCEPT      |
|            59         |     REJECT      |


# Build and Start
1. start Keycloak with the plugins and a `radius.config` for the examples: see
   [Running an example](../README.md#running-an-example)
2. open [http://localhost:8090/]() and initialize master realm with login/password. ![initRealm](../../docs/initRealm.png)
3. open Administration Console
4. **change admin theme to "radius"** [authorization-realm.json](authorization-realm.json) ![selectTheme](../../docs/selectTheme.png)
5. import realm from file [authorization-realm.json](authorization-realm.json) ![importRealm](../../docs/ImportRealm3.png)

|     User    |     password    |
|:------------|:----------------|
| testuser    | testUser        |

|     RESOURCE     |  ATTRIBUTES           |                                                  |
|:-----------------|:----------------------|:-------------------------------------------------|
| Reject Resource  | REJECT_RADIUS = true  | ![RejectResource](../../docs/RejectResource.png) |

|     Policy       | Policy Type |                                              |
|:-----------------|:------------|:---------------------------------------------|
| js_time_policy   | JavaScript  | ![jstimepolicy](../../docs/jstimepolicy.png) |

**js_time_policy code**:
```javascript
if (new Date().getMinutes()%2){
    $evaluation.grant();
} else{
    $evaluation.deny();
}
```
|   Permission      | Resources        | Policy         |                                                       |
|:------------------|:-----------------|:---------------|:------------------------------------------------------|
| reject-permission | Reject Resource  | js_time_policy |  ![rejectPermission](../../docs/rejectPermission.png) |


6. install example
<pre>
cd Examples/RadiusAuthorizationJSExample
npm ci
npm run start
</pre>
7. open [http://localhost:3001/](http://localhost:3001/)
8. type login and password
9. click the "connect To Radius Server"

## Expected result
|     Current Minute    |     RESULT      |
|:----------------------|:----------------|
|            1          |     REJECT      |
|            2          |     ACCEPT      |
|            3          |     REJECT      |
|            ...        |        ...      |
|            15         |     REJECT      |
|            30         |     ACCEPT      |
|            ...        |        ...      |
|            58         |     ACCEPT      |
|            59         |     REJECT      |



