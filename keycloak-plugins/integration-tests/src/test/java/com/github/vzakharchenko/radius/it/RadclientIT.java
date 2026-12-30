package com.github.vzakharchenko.radius.it;

import org.testng.annotations.Test;

import static org.testng.Assert.assertTrue;

/** The same logins through FreeRADIUS' radclient: an implementation we did not write. */
public class RadclientIT extends AbstractRadiusIT {

    @Test
    public void radclientGetsAccessAccept() {
        String output = env().radclient(
                "User-Name=" + ALICE + ",User-Password=" + ALICE_PASSWORD);
        assertTrue(output.contains("Received Access-Accept"), output);
    }

    @Test
    public void radclientGetsAccessReject() {
        String output = env().radclient("User-Name=" + ALICE + ",User-Password=wrong-password");
        assertTrue(output.contains("Received Access-Reject"), output);
    }
}
