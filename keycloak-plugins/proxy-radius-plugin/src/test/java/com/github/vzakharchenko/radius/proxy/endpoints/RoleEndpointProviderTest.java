package com.github.vzakharchenko.radius.proxy.endpoints;

import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static com.github.vzakharchenko.radius.proxy.endpoints.RoleEndpointProvider.RADIUS_ROLE_PROXY_ENDPOINT;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNull;

public class RoleEndpointProviderTest extends AbstractRadiusTest {
    private final RoleEndpointProvider provider = new RoleEndpointProvider();
    private Map<String, List<String>> map;

    @BeforeMethod
    public void beforeMethods() {
        when(userModel.getRoleMappingsStream()).thenAnswer(i -> Stream.of(radiusRole));
        map = new HashMap<>();
        map.put("RadiusProxyUpstream", Collections.singletonList("campus"));
        when(radiusRole.getAttributes()).thenReturn(map);
    }

    @Test
    public void testMethods() {
        provider.init(null);
        provider.postInit(null);
        provider.close();
        assertEquals(provider.create(session), provider);
        assertEquals(provider.getId(), RADIUS_ROLE_PROXY_ENDPOINT);
    }

    @Test
    public void roleNamesTheUpstream() {
        assertEquals(provider.getUpstreamName(session), "campus");
    }

    @Test
    public void roleWithoutTheAttributeIsNotProxied() {
        map.clear();
        assertNull(provider.getUpstreamName(session));
    }

    @Test(expectedExceptions = IllegalStateException.class)
    public void secretInTheRoleIsNoLongerAccepted() {
        map.clear();
        map.put("AccountingRequestSecret", Collections.singletonList("secret"));
        provider.getUpstreamName(session);
    }
}
