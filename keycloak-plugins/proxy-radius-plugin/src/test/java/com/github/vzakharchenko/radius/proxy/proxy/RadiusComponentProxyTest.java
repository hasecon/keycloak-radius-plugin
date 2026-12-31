package com.github.vzakharchenko.radius.proxy.proxy;

import com.github.vzakharchenko.radius.models.CidrRange;
import com.github.vzakharchenko.radius.models.RadiusUpstream;
import com.github.vzakharchenko.radius.providers.IUpstreamCall;
import com.github.vzakharchenko.radius.proxy.providers.IRadiusProxyEndpointProvider;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import com.github.vzakharchenko.radius.test.ModelBuilder;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.tinyradius.attribute.Attributes;
import org.tinyradius.attribute.RadiusAttribute;
import org.tinyradius.attribute.VendorSpecificAttribute;
import org.tinyradius.packet.AccessRequest;
import org.tinyradius.packet.AccountingRequest;
import org.tinyradius.packet.RadiusPacket;
import org.tinyradius.packet.RadiusPackets;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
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
                .answerHandler(accessRequest, packet(ACCESS_ACCEPT), packet(ACCESS_REJECT), ModelBuilder.upstream());
        assertEquals(result.getType(), ACCESS_REJECT);
        assertTrue(result.getAttributes().isEmpty());
    }

    @Test
    public void upstreamChallengeGivesReject() {
        RadiusPacket result = radiusComponentProxy
                .answerHandler(accessRequest, packet(ACCESS_ACCEPT), packet(ACCESS_CHALLENGE),
                        ModelBuilder.upstream());
        assertEquals(result.getType(), ACCESS_REJECT);
    }

    @Test
    public void upstreamAcceptCannotOverruleALocalReject() {
        RadiusPacket result = radiusComponentProxy
                .answerHandler(accessRequest, packet(ACCESS_REJECT), packet(ACCESS_ACCEPT), ModelBuilder.upstream());
        assertEquals(result.getType(), ACCESS_REJECT);
    }

    @Test
    public void bothAcceptMergesAttributesWithoutHopByHopOnes() {
        RadiusPacket local = packet(ACCESS_ACCEPT);
        local.addAttribute("Reply-Message", "local");
        RadiusPacket upstream = packet(ACCESS_ACCEPT);
        upstream.addAttribute("Filter-Id", "upstream");
        upstream.addAttribute("Proxy-State", "0a0b0c0d");
        RadiusPacket result = radiusComponentProxy.answerHandler(accessRequest, local, upstream,
                ModelBuilder.upstream());
        assertEquals(result.getType(), ACCESS_ACCEPT);
        assertEquals(result.getAttributeValue("Reply-Message"), "local");
        assertEquals(result.getAttributeValue("Filter-Id"), "upstream");
        assertNull(result.getAttribute("Proxy-State"));
    }

    @Test
    public void missingUpstreamAnswerGivesReject() {
        RadiusPacket result = radiusComponentProxy
                .answerHandler(accessRequest, packet(ACCESS_ACCEPT), null, ModelBuilder.upstream());
        assertEquals(result.getType(), ACCESS_REJECT);
    }

    @Test
    public void accountingIsNotAcknowledgedWithoutAnUpstreamAnswer() {
        AccountingRequest accounting = new AccountingRequest(realDictionary, 1, new byte[16]);
        assertNull(radiusComponentProxy.answerHandler(accounting,
                packet(ACCOUNTING_RESPONSE), null, ModelBuilder.upstream()));
    }

    @Test
    public void accountingKeepsTheLocalAnswerWhenUpstreamConfirmed() {
        AccountingRequest accounting = new AccountingRequest(realDictionary, 1, new byte[16]);
        RadiusPacket local = packet(ACCOUNTING_RESPONSE);
        assertEquals(radiusComponentProxy.answerHandler(accounting, local,
                packet(ACCOUNTING_RESPONSE), ModelBuilder.upstream()), local);
    }

    private static RadiusUpstream upstreamThatMayAdd(String... attributes) {
        return RadiusUpstream.builder("campus", CidrRange.address("127.0.0.1"))
                .secret(ModelBuilder.UPSTREAM_SECRET).replyAttributes(List.of(attributes))
                .build();
    }

    private static final int MICROSOFT = 311;
    private static final int MS_CHAP_ERROR = 2;
    private static final int MS_CHAP_DOMAIN = 10;
    private static final int MS_RAS_VENDOR = 9;

    /** As a packet from the network is decoded: two attributes in one Vendor-Specific. */
    private VendorSpecificAttribute microsoft(String error, String domain) {
        VendorSpecificAttribute microsoft = new VendorSpecificAttribute(realDictionary,
                MICROSOFT);
        microsoft.addSubAttribute("MS-CHAP-Error", error);
        microsoft.addSubAttribute("MS-CHAP-Domain", domain);
        return microsoft;
    }

    private RadiusPacket acceptOfAnUpstreamThatSaysMuch() {
        RadiusPacket upstream = packet(ACCESS_ACCEPT);
        upstream.addAttribute("Filter-Id", "upstream");
        upstream.addAttribute("Session-Timeout", "3600");
        upstream.addAttribute("Framed-IP-Address", "10.1.2.3");
        upstream.getAttributes().add(microsoft("E=1", "upstream-domain"));
        return upstream;
    }

    /** Every Vendor-Specific attribute of the answer, with the attributes it holds. */
    private static List<RadiusAttribute> vendorAttributes(RadiusPacket packet) {
        List<RadiusAttribute> found = new ArrayList<>();
        for (RadiusAttribute attribute : packet.getAttributes()) {
            if (attribute instanceof VendorSpecificAttribute) {
                assertEquals(attribute.getVendorId(), MICROSOFT);
                found.addAll(((VendorSpecificAttribute) attribute).getSubAttributes());
            }
        }
        return found;
    }

    private static List<String> values(RadiusPacket packet, int type) {
        return vendorAttributes(packet).stream().filter(sub -> sub.getType() == type)
                .map(RadiusAttribute::getValueString).toList();
    }

    /**
     * With "replyAttributes" an upstream server decides only what it is trusted with: it
     * cannot hand out an address, a group or administrator rights on the device.
     */
    @Test
    public void onlyListedAttributesOfTheUpstreamReachTheDevice() {
        RadiusPacket local = packet(ACCESS_ACCEPT);
        local.addAttribute("Reply-Message", "local");
        RadiusPacket result = radiusComponentProxy.answerHandler(accessRequest, local,
                acceptOfAnUpstreamThatSaysMuch(),
                upstreamThatMayAdd("session-timeout", " MS-CHAP-Error "));

        assertEquals(result.getType(), ACCESS_ACCEPT);
        assertEquals(result.getAttributeValue("Reply-Message"), "local", "Keycloak's own");
        assertEquals(result.getAttributeValue("Session-Timeout"), "3600");
        assertNull(result.getAttribute("Filter-Id"));
        assertNull(result.getAttribute("Framed-IP-Address"));
        assertEquals(values(result, MS_CHAP_ERROR), List.of("E=1"));
        assertEquals(vendorAttributes(result).size(), 1, "MS-CHAP-Domain is not listed");
    }

    /** The list is about the upstream server: what Keycloak itself adds always stays. */
    @Test
    public void attributesOfKeycloakAreNotFiltered() {
        RadiusPacket local = packet(ACCESS_ACCEPT);
        local.addAttribute("Filter-Id", "local");
        local.addAttribute("MS-RAS-Vendor", "local-vendor");
        RadiusPacket result = radiusComponentProxy.answerHandler(accessRequest, local,
                acceptOfAnUpstreamThatSaysMuch(), upstreamThatMayAdd("Session-Timeout"));
        assertEquals(result.getAttributeValue("Filter-Id"), "local");
        assertEquals(values(result, MS_RAS_VENDOR), List.of("local-vendor"));
        assertEquals(vendorAttributes(result).size(), 1);
    }

    @Test
    public void emptyListLetsTheUpstreamOnlyDecide() {
        RadiusPacket local = packet(ACCESS_ACCEPT);
        local.addAttribute("Reply-Message", "local");
        RadiusPacket result = radiusComponentProxy.answerHandler(accessRequest, local,
                acceptOfAnUpstreamThatSaysMuch(), upstreamThatMayAdd());
        assertEquals(result.getType(), ACCESS_ACCEPT);
        assertEquals(result.getAttributes().size(), 1);
        assertEquals(result.getAttributeValue("Reply-Message"), "local");
    }

    /** The default has not changed: without a list everything is passed on. */
    @Test
    public void withoutAListEveryAttributeOfTheUpstreamIsPassedOn() {
        assertTrue(ModelBuilder.upstream().passesEveryReplyAttribute());
        RadiusPacket result = radiusComponentProxy.answerHandler(accessRequest,
                packet(ACCESS_ACCEPT), acceptOfAnUpstreamThatSaysMuch(), ModelBuilder.upstream());
        assertEquals(result.getAttributeValue("Filter-Id"), "upstream");
        assertEquals(result.getAttributeValue("Framed-IP-Address"), "10.1.2.3");
        assertEquals(values(result, MS_CHAP_ERROR), List.of("E=1"));
        assertEquals(values(result, MS_CHAP_DOMAIN), List.of("upstream-domain"));
    }

    /**
     * Vendor attributes of both answers arrive as vendor attributes. They used to be wrapped
     * in a Vendor-Specific attribute a second time, which no device can read.
     */
    @Test
    public void vendorAttributesOfBothAnswersStayReadable() {
        RadiusPacket local = packet(ACCESS_ACCEPT);
        local.getAttributes().add(microsoft("E=2", "local-domain"));
        RadiusPacket result = radiusComponentProxy.answerHandler(accessRequest, local,
                acceptOfAnUpstreamThatSaysMuch(), ModelBuilder.upstream());

        for (RadiusAttribute sub : vendorAttributes(result)) {
            assertFalse(sub instanceof VendorSpecificAttribute, "wrapped twice: " + sub);
            assertEquals(sub.getVendorId(), MICROSOFT);
        }
        assertEquals(values(result, MS_CHAP_ERROR), List.of("E=2", "E=1"));
        assertEquals(values(result, MS_CHAP_DOMAIN),
                List.of("local-domain", "upstream-domain"));
        // and it survives the way to the device: encoded and decoded again
        ByteArrayOutputStream wire = new ByteArrayOutputStream();
        result.getAttributes().forEach(attribute -> wire.writeBytes(attribute.toByteArray()));
        RadiusPacket atTheDevice = RadiusPackets.create(realDictionary, ACCESS_ACCEPT, 1,
                Attributes.extractAttributes(realDictionary, -1, wire.toByteArray(), 0));
        assertEquals(values(atTheDevice, MS_CHAP_ERROR), List.of("E=2", "E=1"));
        assertEquals(values(atTheDevice, MS_CHAP_DOMAIN),
                List.of("local-domain", "upstream-domain"));
        assertEquals(atTheDevice.getAttributeValue("Filter-Id"), "upstream");
    }
}
