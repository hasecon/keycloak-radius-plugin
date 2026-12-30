package com.github.vzakharchenko.radius.radius.handlers.attributes;

import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import org.keycloak.models.GroupModel;
import org.mockito.Mock;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.tinyradius.attribute.AttributeType;
import org.tinyradius.dictionary.Dictionary;
import org.tinyradius.packet.AccessRequest;

import java.util.*;
import java.util.stream.Stream;

import static org.mockito.Mockito.*;
import static org.testng.Assert.*;

/**
 * Reject, accept and condition rules must fail closed: a rule that cannot be evaluated never
 * grants access, and a matching reject rule always wins.
 */
public class AttributeRulesSecurityTest extends AbstractRadiusTest {

    private static final String REQUEST_VALUE = "10.0.0.1";

    @Mock
    private Dictionary dictionary;
    @Mock
    private GroupModel group;
    @Mock
    private GroupModel parentGroup;
    @Mock
    private GroupModel childGroup;

    private UserKeycloakAttributes userAttributes;

    @BeforeMethod
    public void beforeMethods() {
        reset(dictionary, group, parentGroup, childGroup);
        AttributeType nasIp = new AttributeType(0, 4, "NAS-IP-Address", "string");
        when(dictionary.getAttributeTypeByName("NAS-IP-Address")).thenReturn(nasIp);
        AccessRequest accessRequest = new AccessRequest(dictionary, 1, new byte[16]);
        accessRequest.addAttribute(nasIp.create(dictionary, REQUEST_VALUE));
        userAttributes = new UserKeycloakAttributes(session, accessRequest);
    }

    private Map<String, Set<String>> userRules(Map<String, List<String>> attributes) {
        when(userModel.getAttributes()).thenReturn(attributes);
        return userAttributes.getAttributes(userModel);
    }

    private static Map<String, List<String>> rules(String... nameAndValue) {
        Map<String, List<String>> map = new LinkedHashMap<>();
        map.put("Reply-Message", List.of("hello"));
        for (int i = 0; i < nameAndValue.length; i += 2) {
            map.put(nameAndValue[i], List.of(nameAndValue[i + 1]));
        }
        return map;
    }

    @Test
    public void rejectRadiusOnTheUserRejects() {
        assertTrue(userRules(rules("REJECT_RADIUS", "true")).isEmpty());
        verify(radiusUserInfoBuilder).forceReject();
    }

    @Test
    public void rejectRadiusIsNotCaseSensitive() {
        assertTrue(userRules(rules("reject_radius", "true")).isEmpty());
        verify(radiusUserInfoBuilder).forceReject();
    }

    @Test
    public void valuesAreTrimmedSoTheDocumentedExampleWorks() {
        Map<String, Set<String>> applied = userRules(
                rules("ACCEPT_NAS-IP-Address", "10.0.0.9, " + REQUEST_VALUE));
        assertFalse(applied.isEmpty());
        verify(radiusUserInfoBuilder, never()).forceReject();
    }

    @Test
    public void rejectRuleMatchesAValueAfterASpace() {
        assertTrue(userRules(rules("REJECT_NAS-IP-Address", "10.0.0.9, " + REQUEST_VALUE))
                .isEmpty());
        verify(radiusUserInfoBuilder).forceReject();
    }

    @Test
    public void rejectRuleNamingAnUnknownAttributeRejects() {
        assertTrue(userRules(rules("REJECT_NAS-IP-Adress", REQUEST_VALUE)).isEmpty());
        verify(radiusUserInfoBuilder).forceReject();
    }

    @Test
    public void acceptRuleNamingAnUnknownAttributeRejects() {
        assertTrue(userRules(rules("ACCEPT_NAS-IP-Adress", REQUEST_VALUE)).isEmpty());
        verify(radiusUserInfoBuilder).forceReject();
    }

    @Test
    public void conditionNamingAnUnknownAttributeGrantsNothing() {
        assertTrue(userRules(rules("COND_NAS-IP-Adress", REQUEST_VALUE)).isEmpty());
        verify(radiusUserInfoBuilder, never()).forceReject();
    }

    @Test
    public void matchingRejectRuleWinsOverAFailedCondition() {
        assertTrue(userRules(rules("COND_NAS-IP-Address", "10.9.9.9",
                "REJECT_NAS-IP-Address", REQUEST_VALUE)).isEmpty());
        verify(radiusUserInfoBuilder).forceReject();
    }

    @Test
    public void failedAcceptRuleWinsOverAFailedCondition() {
        assertTrue(userRules(rules("COND_NAS-IP-Address", "10.9.9.9",
                "ACCEPT_NAS-IP-Address", "10.9.9.9")).isEmpty());
        verify(radiusUserInfoBuilder).forceReject();
    }

    @Test
    public void rejectRadiusBehindAFailedConditionDoesNotReject() {
        assertTrue(userRules(rules("COND_NAS-IP-Address", "10.9.9.9",
                "REJECT_RADIUS", "true")).isEmpty());
        verify(radiusUserInfoBuilder, never()).forceReject();
    }

    @Test
    public void unknownServiceNameGrantsNothing() {
        // "sName" is the service attribute the test base registers; only "serviceName" exists
        Map<String, Set<String>> applied = userRules(rules("sName", "no-such-service"));
        assertTrue(applied.isEmpty());
    }

    @Test
    public void anyListedServiceThatMatchesIsEnough() {
        when(radiusServiceProvider.serviceName()).thenReturn("vpn");
        when(radiusServiceProvider.checkService(any())).thenReturn(true);
        Map<String, Set<String>> applied = userRules(rules("sName", "no-such-service, VPN"));
        assertFalse(applied.isEmpty());
    }

    @Test
    public void listedServiceThatDoesNotMatchTheRequestGrantsNothing() {
        when(radiusServiceProvider.serviceName()).thenReturn("vpn");
        when(radiusServiceProvider.checkService(any())).thenReturn(false);
        assertTrue(userRules(rules("sName", "vpn")).isEmpty());
    }

    @Test
    public void groupInheritsFromItsParentsAndNotFromItsSubGroups() {
        when(group.getParent()).thenReturn(parentGroup);
        when(group.getSubGroupsStream()).thenAnswer(i -> Stream.of(childGroup));
        when(group.getRoleMappingsStream()).thenAnswer(i -> Stream.empty());
        when(parentGroup.getRoleMappingsStream()).thenAnswer(i -> Stream.empty());
        when(childGroup.getRoleMappingsStream()).thenAnswer(i -> Stream.empty());
        when(childGroup.getSubGroupsStream()).thenAnswer(i -> Stream.empty());
        when(parentGroup.getSubGroupsStream()).thenAnswer(i -> Stream.of(group));
        when(group.getAttributes()).thenReturn(Map.of("own", List.of("1")));
        when(parentGroup.getAttributes()).thenReturn(Map.of("fromParent", List.of("1")));
        when(childGroup.getAttributes()).thenReturn(Map.of("fromChild", List.of("1")));

        Map<String, Set<String>> attributes = new HashMap<>();
        AttributeWalkerUtils.groupWalker(group, attributes);

        assertTrue(attributes.containsKey("own"));
        assertTrue(attributes.containsKey("fromParent"), "restrictions of a parent group apply");
        assertFalse(attributes.containsKey("fromChild"),
                "members of a group must not get the attributes of its sub groups");
    }
}
