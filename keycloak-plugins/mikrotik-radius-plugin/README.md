# Mikrotik Keycloak Radius Plugin
 - Mikrotik implementation for Keycloak Radius Plugin
features:
- Hotspot ([social login example](https://github.com/vzakharchenko/mikrotik-hotspot-oauth), from the original project, not maintained here):
  - pap authorization; chap and mschapv2 when allowed for the device
  - OpenID Connect login with a one-time [session password](../../Examples/OneTimePasswordJSExample)
- PPP
  - pap authorization; chap and mschapv2 when allowed for the device
support services: hotspot, login, ppp

### Mikrotik Login Example (Radius Server)
1. create [`radius.config`](../../README.md#configuration) with the router as a client. WinBox,
   SSH and the web interface log in with PAP; PPP and hotspot can use MSCHAPv2 or CHAP, which
   must be allowed for the router and need a `credentialEncryptionKey`:
```json
{
  "useUdpRadius": true,
  "credentialEncryptionKey": "<output of: openssl rand -base64 32>",
  "clients": [
    {
      "name": "mikrotik",
      "addresses": ["192.168.88.1"],
      "sharedSecret": "<output of: openssl rand -base64 24>",
      "realms": ["mikrotik_login"],
      "protocols": ["PAP", "MSCHAPV2"]
    }
  ]
}
```
   Current RouterOS 7 releases send Message-Authenticator (see `require-message-auth` in the
   RouterOS RADIUS documentation). For a RouterOS that does not, upgrade it, or as a last
   resort set `"requireMessageAuthenticator": false` for this client.

2.  create "mikrotik_login" Realm![createRealm](../../docs/createRealm.png)
3. create "radius" client ![radiusClient](../../docs/radiusClient.png)
4. create role "MIKROTIK-ADMIN" ![createAdminRole](../../docs/createAdminRole.png)
5. assign radius attribute "Mikrotik-Group"="full" to Role "MIKROTIK-ADMIN" ![addAttribute](../../docs/addAttribute.png)
6. create "testUser" User ![addTestUser](../../docs/addTestUser.png)
7. set Password "test" for User. uncheck "Temporary"  ![SetPassword](../../docs/SetPassword.png)
8. assign Role "MIKROTIK-ADMIN" to "testUser" ![AssignRole](../../docs/AssignRole.png)
9. only for CHAP/MSCHAPv2 (steps 9-13; PAP uses the Keycloak password): set Action "Update Radius Password" (or send it to the user by email) ![updateRadiusPassword](../../docs/updateRadiusPassword.png)
10. Impersonate user ![Impersonate](../../docs/Impersonate.png)
11. Sign-out ![SignOut](../../docs/SignOut.png)
12. Login with testUser:test ![loginNewUser](../../docs/loginNewUser.png)
13. Set Radius User Password ![RadiusUserPassword](../../docs/RadiusUserPassword.png)
14. open Mikrotik Radius configuration Page ![RadiusSetting](../../docs/RadiusSetting.png)
15. enable Radius AAA ![AAA](../../docs/AAA.png) ![useRadiusUsers](../../docs/useRadiusUsers.png)
16. try to login with a new User ![loginMikrotik](../../docs/loginMikrotik.png) ![webActive](../../docs/webActive.png)
17. try to login by ssh(the same for telnet and winbox) ![sshAccess](../../docs/sshAccess.png)![sshActive](../../docs/sshActive.png)

### Mikrotik Rad-sec Example

[Mikrotik RadSec Example](../../keycloak-plugins/rad-sec-plugin/README.md)

### Example CoA Configuration
[Radius Disconnect Message](../../keycloak-plugins/radius-disconnect-plugin/README.md)

### Radius Proxy

[Radius Proxy Module](../../keycloak-plugins/proxy-radius-plugin/README.md)
