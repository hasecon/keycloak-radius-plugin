package com.github.vzakharchenko.radius.proxy;

import com.github.vzakharchenko.radius.providers.IUpstreamCall;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.tinyradius.packet.AccessRequest;
import org.tinyradius.packet.AccountingRequest;
import org.tinyradius.packet.RadiusPackets;
import org.tinyradius.server.RequestCtx;
import org.tinyradius.util.RadiusEndpoint;

import java.net.InetSocketAddress;

import static com.github.vzakharchenko.radius.proxy.RadiusProxy.RADIUS_PROXY;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertSame;

public class RadiusProxyTest extends AbstractRadiusTest {
    private final RadiusProxy radiusProxy = new RadiusProxy();
    private final IUpstreamCall call = localAnswer -> localAnswer;
    private RadiusEndpoint radiusEndpoint;

    @BeforeMethod
    public void beforeMethods() {
        radiusProxy.setComponentProxy((session, request) -> call);
        radiusEndpoint = new RadiusEndpoint(
                new InetSocketAddress(0), "test");
    }

    @Test
    public void testMethods() {
        radiusProxy.close();
        radiusProxy.init(null);
        radiusProxy.postInit(null);
        assertEquals(radiusProxy.create(session), radiusProxy);
        assertEquals(radiusProxy.getId(), RADIUS_PROXY);
    }

    @Test
    public void accessRequestIsPrepared() {
        RequestCtx requestCtx = new RequestCtx(
                new AccessRequest(realDictionary, 1,
                        new byte[16]), radiusEndpoint);
        assertSame(radiusProxy.prepare(session, requestCtx), call);
    }

    @Test
    public void accountingRequestIsPrepared() {
        RequestCtx requestCtx = new RequestCtx(
                new AccountingRequest(realDictionary, 1,
                        new byte[16]), radiusEndpoint);
        assertSame(radiusProxy.prepare(session, requestCtx), call);
    }

    @Test(expectedExceptions = IllegalStateException.class)
    public void otherPacketsAreRefused() {
        RequestCtx requestCtx = new RequestCtx(
                RadiusPackets.create(realDictionary, 41,
                        1, new byte[16]), radiusEndpoint);
        radiusProxy.prepare(session, requestCtx);
    }
}
