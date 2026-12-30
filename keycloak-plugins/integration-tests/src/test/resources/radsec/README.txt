Certificates for the integration tests only; the private keys are public. Valid for 20 years.

ca.pem          the CA that the test Keycloak trusts for RADIUS over TLS (its key was discarded)
server.*        the certificate of the test Keycloak (keycloak, localhost)
device.*        a device that radius.config lists (subject alternative name nas.it.example)
unlisted.*      issued by the same CA, but not listed in radius.config
untrusted.*     the name of a listed device, issued by a CA that is not trusted
