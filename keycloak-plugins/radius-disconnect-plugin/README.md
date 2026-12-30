# Disconnect-Message (CoA) plugin

Keeps a record of the RADIUS sessions that devices report through accounting, and sends a
Disconnect-Request (RFC 5176) to the device when the Keycloak session of a user ends: logout,
session expiry, or an administrator signing the user out.

## Configuration

In [`radius.config`](../../README.md#configuration):

```json
"coa": {
  "useCoA": true,
  "port": 3799,
  "retention": "P30D"
}
```

| Setting | Default | |
|---|---|---|
| `useCoA` | `false` | |
| `port` | | the port the devices listen on (MikroTik 3799, Cisco 1700) |
| `retention` | `P30D` | how long ended sessions stay in the table (ISO-8601 duration) |

The Disconnect-Request is signed with the shared secret of the device from `clients`, and
sent once to the address the accounting came from, or to the `coaAddress` of the client. The
`NAS-IP-Address` a device reports is never used as destination. A device can only end
sessions it started itself. Disconnect-Messages are not sent to RadSec devices.

The device must be configured to accept Disconnect-Requests from Keycloak, and must do
accounting (the session is known from Accounting Start).

### MikroTik

1. RADIUS > Incoming: accept, port 3799. ![radiusIncoming](../../docs/radiusIncoming.png)
2. Allow the port from the Keycloak address only:
   ```
   /ip firewall filter
   add action=accept chain=input protocol=udp port=3799 src-address=<keycloak address>
   ```

## REST API

Under `/realms/<realm>/radius/`, with a bearer token of that realm. The caller needs a client
role of the realm's RADIUS client; realm roles do not count.

| Request | Client role | |
|---|---|---|
| `GET v1/radius/users?ip=&calledStationId=` | `view-radius-sessions` or `manage-radius-sessions` | the active session on that address |
| `GET v1/radius/info?calledStationId=&first=&max=` | `view-radius-sessions` or `manage-radius-sessions` | active sessions, paged |
| `POST v1/radius/logout?ip=&calledStationId=` | `manage-radius-sessions` | end the session |

The answers never contain a shared secret.

## Database

The plugin adds the table `RADIUS_DM_SESSION` through Keycloak's own Liquibase run.
Shared secrets are not stored in it.
