package com.github.vzakharchenko.radius.proxy.proxy;

import com.github.vzakharchenko.radius.models.RadiusUpstream;
import com.github.vzakharchenko.radius.providers.IUpstreamCall;
import com.github.vzakharchenko.radius.proxy.providers.IRadiusProxyEndpointProvider;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import com.github.vzakharchenko.radius.test.ModelBuilder;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.tinyradius.packet.AccessRequest;
import org.tinyradius.packet.AccountingRequest;
import org.tinyradius.packet.RadiusPacket;
import org.tinyradius.packet.RadiusPackets;

import java.util.Collections;
import java.util.HashSet;
import java.util.concurrent.atomic.AtomicReference;

import static org.mockito.Mockito.when;
import static org.testng.Assert.*;
import static org.tinyradius.packet.PacketType.*;

public class RadiusComponentProxyTest extends AbstractRadiusTest {
    private RadiusComponentProxy radiusComponentProxy;
    private IRadiusProxyEndpointProvider provider;
    private AccessRequest accessRequest;
    private final AtomicReference<RadiusUpstream> asked = new AtomicReference<>();
    private RadiusPacket upstreamAnswer;

    @BeforeMethod
    public void beforeMethods() {
        radiusComponentProxy = new RadiusComponentProxy();
        asked.set(null);
        upstreamAnswer = packet(ACCESS_ACCEPT);
        radiusComponentProxy.setClient((request, upstream) -> {
            asked.set(upstream);
            return upstreamAnswer;
        });
        accessRequest = new AccessRequest(realDictionary, 1, new byte[16]);
        provider = getProvider(IRadiusProxyEndpointProvider.class);
        when(provider.getUpstreamName(session)).thenReturn(ModelBuilder.UPSTREAM);
    }

    private RadiusPacket packet(int type) {
        return RadiusPackets.create(realDictionary, type, 1, new byte[16]);
    }

    @Test
    public void userWithoutAnUpstreamIsNotProxied() {
        when(provider.getUpstreamName(session)).thenReturn(null);
        assertNull(radiusComponentProxy.prepare(session, accessRequest));
    }

    @Test
    public void noEndpointProvidersMeansNoProxying() {
        when(session.getAllProviders(IRadiusProxyEndpointProvider.class))
                .thenReturn(new HashSet<>(Collections.emptyList()));
        assertNull(radiusComponentProxy.prepare(session, accessRequest));
    }

    /** A name that radius.config does not know must not end in a login without the check. */
    @Test(expectedExceptions = IllegalStateException.class,
            expectedExceptionsMessageRegExp = ".*not defined under \"upstreams\".*")
    public void unknownUpstreamNameIsAnError() {
        when(provider.getUpstreamName(session)).thenReturn("somewhere-else");
        radiusComponentProxy.prepare(session, accessRequest);
    }

    @Test
    public void requestGoesToTheUpstreamOfRadiusConfig() {
        IUpstreamCall call = radiusComponentProxy.prepare(session, accessRequest);
        assertNotNull(call);
        assertNull(asked.get(), "nothing is sent while the transaction is open");
        RadiusPacket answer = call.send(packet(ACCESS_ACCEPT));
        assertEquals(answer.getType(), ACCESS_ACCEPT);
        assertEquals(asked.get().getName(), ModelBuilder.UPSTREAM);
        assertEquals(asked.get().getSecret(), ModelBuilder.UPSTREAM_SECRET);
    }

    @Test
    public void messageAuthenticatorOfTheNasIsNotForwarded() {
        accessRequest.addAttribute("Message-Authenticator", "000102030405060708090a0b0c0d0e0f");
        radiusComponentProxy.prepare(session, accessRequest);
        assertNull(accessRequest.getAttribute("Message-Authenticator"));
    }

    @Test
    public void failingClientRejects() {
        radiusComponentProxy.setClient((request, upstream) -> {
            throw new IllegalStateException("network is down");
        });
        RadiusPacket answer = radiusComponentProxy.prepare(session, accessRequest)
                .send(packet(ACCESS_ACCEPT));
        assertEquals(answer.getType(), ACCESS_REJECT);
    }

    @Test
    public void failingClientDoesNotAcknowledgeAccounting() {
        radiusComponentProxy.setClient((request, upstream) -> {
            throw new IllegalStateException("network is down");
        });
        AccountingRequest accounting = new AccountingRequest(realDictionary, 1, new byte[16]);
        assertNull(radiusComponentProxy.prepare(session, accounting)
                .send(packet(ACCOUNTING_RESPONSE)));
    }

    @Test
    public void upstreamRejectGivesReject() {
        RadiusPacket result = radiusComponentProxy
                .answerHandler(accessRequest, packet(ACCESS_ACCEPT), packet(ACCESS_REJECT));
        assertEquals(result.getType(), ACCESS_REJECT);
        assertTrue(result.getAttributes().isEmpty());
    }

    @Test
    public void upstreamChallengeGivesReject() {
        RadiusPacket result = radiusComponentProxy
                .answerHandler(accessRequest, packet(ACCESS_ACCEPT), packet(ACCESS_CHALLENGE));
        assertEquals(result.getType(), ACCESS_REJECT);
    }

    @Test
    public void upstreamAcceptCannotOverruleALocalReject() {
        RadiusPacket result = radiusComponentProxy
                .answerHandler(accessRequest, packet(ACCESS_REJECT), packet(ACCESS_ACCEPT));
        assertEquals(result.getType(), ACCESS_REJECT);
    }

    @Test
    public void bothAcceptMergesAttributesWithoutHopByHopOnes() {
        RadiusPacket local = packet(ACCESS_ACCEPT);
        local.addAttribute("Reply-Message", "local");
        RadiusPacket upstream = packet(ACCESS_ACCEPT);
        upstream.addAttribute("Filter-Id", "upstream");
        upstream.addAttribute("Proxy-State", "0a0b0c0d");
        RadiusPacket result = radiusComponentProxy.answerHandler(accessRequest, local, upstream);
        assertEquals(result.getType(), ACCESS_ACCEPT);
        assertEquals(result.getAttributeValue("Reply-Message"), "local");
        assertEquals(result.getAttributeValue("Filter-Id"), "upstream");
        assertNull(result.getAttribute("Proxy-State"));
    }

    @Test
    public void missingUpstreamAnswerGivesReject() {
        RadiusPacket result = radiusComponentProxy
                .answerHandler(accessRequest, packet(ACCESS_ACCEPT), null);
        assertEquals(result.getType(), ACCESS_REJECT);
    }

    @Test
    public void accountingIsNotAcknowledgedWithoutAnUpstreamAnswer() {
        AccountingRequest accounting = new AccountingRequest(realDictionary, 1, new byte[16]);
        assertNull(radiusComponentProxy.answerHandler(accounting,
                packet(ACCOUNTING_RESPONSE), null));
    }

    @Test
    public void accountingKeepsTheLocalAnswerWhenUpstreamConfirmed() {
        AccountingRequest accounting = new AccountingRequest(realDictionary, 1, new byte[16]);
        RadiusPacket local = packet(ACCOUNTING_RESPONSE);
        assertEquals(radiusComponentProxy.answerHandler(accounting, local,
                packet(ACCOUNTING_RESPONSE)), local);
    }
}
