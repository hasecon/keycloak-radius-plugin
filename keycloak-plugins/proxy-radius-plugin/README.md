# RADIUS proxy plugin

Asks an upstream RADIUS server as well. The request is first decided by Keycloak; only when
Keycloak accepts it, it is forwarded. **The answer is Access-Accept only if both accept.** An
upstream that rejects, does not answer in time or answers without a valid
Message-Authenticator gives Access-Reject. Accounting requests are forwarded to the same
upstream.

## Configuration

Upstream servers are defined in [`radius.config`](../../README.md#configuration), where
their secrets are not visible to realm administrators:

```json
"upstreams": [
  {
    "name": "campus",
    "address": "192.0.2.50",
    "sharedSecret": "<output of: openssl rand -base64 24>"
  }
]
```

| Setting | Default | |
|---|---|---|
| `name` | required | referenced from Keycloak |
| `address` | required | a literal IP address (no host names) |
| `authPort`, `accountingPort` | 1812, 1813 | |
| `sharedSecret` | required | same rules as for a client: at least 16 characters, no defaults |
| `requireMessageAuthenticator` | `true` | reject replies without a valid Message-Authenticator |
| `replyAttributes` | all | names of the attributes of the upstream Access-Accept that are passed on to the device, as the dictionary spells them (upper and lower case do not matter), for example `["Session-Timeout", "Framed-IP-Address"]`. An empty list passes on nothing: the upstream then only accepts or rejects |

When both accept, the device gets the attributes of Keycloak and those of the upstream server.
Without `replyAttributes` that is everything the upstream sends, including attributes that
grant rights on the device (a group, a VLAN, a privilege level). Set the list for an upstream
that is not under your own control. Attributes that Keycloak adds itself are never filtered.

## Choosing the upstream

Set the attribute `RadiusProxyUpstream = <name>` on a role or a group. Users with that role
or in that group (or one of its subgroups) are also checked by that upstream.

![addAttributes](../../docs/addAttributes.png)

The 1.x attributes `AccessRequestAddress`, `AccessRequestPort`, `AccessRequestSecret`,
`AccountingRequestAddress`, `AccountingRequestPort` and `AccountingRequestSecret` are no
longer used. If one of them is still present the login is rejected and the log says which
upstream to define, so that removing the proxy by accident cannot turn into an accept.
