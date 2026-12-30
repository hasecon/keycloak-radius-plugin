package com.github.vzakharchenko.radius.it;

import com.github.vzakharchenko.radius.it.support.RadiusTestClient;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.MessageAuth;
import com.github.vzakharchenko.radius.it.support.RadiusTestClient.Reply;
import org.testng.annotations.Test;

import static com.github.vzakharchenko.radius.it.support.RadiusTestPacket.*;
import static org.testng.Assert.*;

/** Group inheritance and reject rules, with the right password in every case. */
public class AttributeRulesIT extends AbstractRadiusIT {

    private static final int FILTER_ID = 11;

    private Reply login(String user) {
        RadiusTestClient client = env().authClient();
        Reply reply = client.sendAccessRequest(
                client.papRequest(user, user + "-Password-1"), MessageAuth.VALID);
        assertNotNull(reply, "no reply from the RADIUS server");
        return reply;
    }

    @Test
    public void memberOfAGroupDoesNotGetTheAttributesOfItsSubGroups() {
        Reply reply = login(ALICE);
        assertEquals(reply.code(), ACCESS_ACCEPT);
        assertNull(reply.packet().first(FILTER_ID),
                "alice is in /staff and must not get the Filter-Id of /staff/netadmins");
    }

    @Test
    public void memberOfASubGroupInheritsFromTheParentGroup() {
        Reply reply = login("frank");
        assertEquals(reply.code(), ACCESS_ACCEPT);
        assertNotNull(reply.packet().first(FILTER_ID), "own group attribute");
        assertEquals(reply.packet().first(FILTER_ID).text(), "netadmin");
        assertNotNull(reply.packet().first(REPLY_MESSAGE), "attribute of the parent group");
    }

    @Test
    public void rejectRuleWithASpaceAfterTheCommaRejects() {
        assertEquals(login("grace").code(), ACCESS_REJECT);
    }

    @Test
    public void rejectRuleWithAMisspelledAttributeRejects() {
        assertEquals(login("heidi").code(), ACCESS_REJECT);
    }

    @Test
    public void rejectRadiusOnTheUserRejects() {
        assertEquals(login("ivan").code(), ACCESS_REJECT);
    }
}
