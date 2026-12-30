package com.github.vzakharchenko.radius.proxy.endpoints;

import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import org.keycloak.models.GroupModel;
import org.mockito.Mock;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static com.github.vzakharchenko.radius.proxy.endpoints.GroupProxyEndpointProvider.RADIUS_GROUP_PROXY_ENDPOINT;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNull;

public class GroupEndpointProviderTest extends AbstractRadiusTest {
    private final GroupProxyEndpointProvider provider = new GroupProxyEndpointProvider();
    private Map<String, List<String>> map;

    @Mock
    private GroupModel groupModel;

    @BeforeMethod
    public void beforeMethods() {
        reset(groupModel);
        when(userModel.getGroupsStream()).thenAnswer(i -> Stream.of(groupModel));
        map = new HashMap<>();
        map.put("RadiusProxyUpstream", Collections.singletonList(" campus "));
        when(groupModel.getAttributes()).thenReturn(map);
    }

    @Test
    public void testMethods() {
        provider.init(null);
        provider.postInit(null);
        provider.close();
        assertEquals(provider.create(session), provider);
        assertEquals(provider.getId(), RADIUS_GROUP_PROXY_ENDPOINT);
    }

    @Test
    public void groupNamesTheUpstream() {
        assertEquals(provider.getUpstreamName(session), "campus");
    }

    @Test
    public void groupWithoutTheAttributeIsNotProxied() {
        map.clear();
        assertNull(provider.getUpstreamName(session));
    }

    @Test
    public void userWithoutGroupsIsNotProxied() {
        when(userModel.getGroupsStream()).thenAnswer(i -> Stream.empty());
        assertNull(provider.getUpstreamName(session));
    }

    /** Before 2.0 the group held address and secret; ignoring that would skip the check. */
    @Test(expectedExceptions = IllegalStateException.class,
            expectedExceptionsMessageRegExp = ".*RadiusProxyUpstream.*")
    public void addressInTheGroupIsNoLongerAccepted() {
        map.clear();
        map.put("AccessRequestAddress", Collections.singletonList("127.0.0.1"));
        map.put("AccessRequestPort", Collections.singletonList("1814"));
        map.put("AccessRequestSecret", Collections.singletonList("secret"));
        provider.getUpstreamName(session);
    }
}
