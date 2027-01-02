keycloak-1x.sql is a PostgreSQL database that version 1.x of the plugin has used. UpgradeIT
starts the Keycloak of this build on it. It is test data: every password, secret and key in
it is public.

It was not written by hand. It is the output of
    pg_dump --no-owner --no-privileges keycloak
on PostgreSQL 17, after these steps on an empty database:

1. Keycloak 25.0.6 with the plugin JARs built from commit bca69fa (1.6.0-SNAPSHOT, the last
   commit for Keycloak 25), started with start-dev --import-realm, with the 1.x example realm
   docker/config/realm-example.json of that commit and this radius.config:
       {"sharedSecret":"secret-of-1x-0123456789","authPort":1812,"accountPort":1813,
        "useUdpRadius":true,"radsec":{"useRadSec":false},"coa":{"port":3799,"useCoA":true}}
   The administrator is it-admin (it-admin-Password-1).
2. The administrator gave the three users of the example realm a password of their own,
   <user name>-Password-1 (the example has the user name as password, which a check of the
   log cannot tell from the name). testUser then logged in at the account console and filled
   in the required action "Update Radius Password" with testUser-Radius-Password-1.
   acceptUser and rejectUser never did: their action is still pending, as the example realm
   sets it.
3. A FreeRADIUS container named "nas" on the Docker network "radius1x" sent, with radclient:
   Access-Requests for the three users, and for testUser an Accounting Start for each of the
   sessions 1x-disconnect, 1x-stop and 1x-ended, and a Stop for 1x-ended. Plugin 1.x recorded
   the device under its reverse DNS name, nas.radius1x, and stored the shared secret with
   every session.
4. Keycloak 26.5.4 with the plugin JARs built from commit 3920cb1 (1.6.2-SNAPSHOT, the last
   commit of 1.x) was started on the same database, and testUser logged in over RADIUS once.

Step 1 uses Keycloak 25 because 1.x cannot record a session on Keycloak 26: its accounting
fails there with "Session not bound to a realm". A database that holds sessions of 1.x was
therefore filled under Keycloak 25 or older.

To make the file again, repeat the steps with the same names: UpgradeIT asks for them.
