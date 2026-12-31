package com.github.vzakharchenko.radius.proxy.proxy;

import com.github.vzakharchenko.radius.configuration.RadiusConfigHelper;
import com.github.vzakharchenko.radius.models.RadiusUpstream;
import com.github.vzakharchenko.radius.providers.IUpstreamCall;
import com.github.vzakharchenko.radius.proxy.client.IRadiusProxyClient;
import com.github.vzakharchenko.radius.proxy.providers.IRadiusProxyEndpointProvider;
import com.github.vzakharchenko.radius.radius.client.RadiusRequester;
import org.jboss.logging.Logger;
import org.keycloak.models.KeycloakSession;
import org.tinyradius.attribute.AttributeType;
import org.tinyradius.attribute.RadiusAttribute;
import org.tinyradius.attribute.VendorSpecificAttribute;
import org.tinyradius.packet.AccessRequest;
import org.tinyradius.packet.RadiusPacket;
import org.tinyradius.packet.RadiusPackets;

import java.util.stream.Stream;

import static org.tinyradius.packet.PacketType.ACCESS_ACCEPT;
import static org.tinyradius.packet.PacketType.ACCESS_REJECT;

public class RadiusComponentProxy implements IComponentProxy {

    private static final Logger LOGGER = Logger.getLogger(RadiusComponentProxy.class);
    private static final int PROXY_STATE = 33;
    private static final int MESSAGE_AUTHENTICATOR = 80;

    private IRadiusProxyClient client = (request, upstream) -> RadiusRequester.request(request,
            request instanceof AccessRequest ? upstream.authEndpoint()
                    : upstream.accountingEndpoint(),
            upstream.getSecret(), upstream.isRequireMessageAuthenticator());

    protected String getUpstreamName(KeycloakSession session) {
        for (IRadiusProxyEndpointProvider provider
                : session.getAllProviders(IRadiusProxyEndpointProvider.class)) {
            String name = provider.getUpstreamName(session);
            if (name != null) {
                return name;
            }
        }
        return null;
    }

    /**
     * Looks up, inside the transaction of the request, the upstream server of the user.
     *
     * @return the call to make once the transaction has ended, or null if the user has no
     * upstream server
     * @throws IllegalStateException if the user points at a server radius.config does not have
     */
    @Override
    public IUpstreamCall prepare(KeycloakSession session, RadiusPacket request) {
        String name = getUpstreamName(session);
        if (name == null) {
            return null;
        }
        RadiusUpstream upstream = RadiusConfigHelper.getConfig().getRadiusSettings()
                .findUpstream(name);
        if (upstream == null) {
            throw new IllegalStateException("the upstream RADIUS server \"" + name
                    + "\" is not defined under \"upstreams\" in radius.config");
        }
        // signed with the secret of the NAS; the request is signed anew for the upstream server
        request.removeAttributes(MESSAGE_AUTHENTICATOR);
        return new IUpstreamCall() {
            @Override
            public RadiusPacket send(RadiusPacket localAnswer) {
                return forward(request, upstream, localAnswer);
            }

            @Override
            public String upstream() {
                return name;
            }
        };
    }

    private RadiusPacket forward(RadiusPacket request, RadiusUpstream upstream,
                                 RadiusPacket answer) {
        try {
            return answerHandler(request, answer, client.request(request, upstream),
                    upstream);
        } catch (RuntimeException e) {
            LOGGER.error("request to " + upstream + " failed", e);
            return upstreamFailed(request, answer);
        }
    }

    private RadiusPacket upstreamFailed(RadiusPacket request, RadiusPacket answer) {
        return request instanceof AccessRequest ? RadiusPackets.create(request.getDictionary(),
                ACCESS_REJECT, answer.getIdentifier()) : null;
    }

    /**
     * An Access-Request is only accepted when Keycloak and the upstream server both accept it.
     * Anything else the upstream server may answer (reject, challenge, nothing) is a reject,
     * and a reject carries no attributes. Of an accept, the attributes of the upstream server
     * are added to those of Keycloak: all of them, or the ones radius.config lists for that
     * server under "replyAttributes".
     */
    protected RadiusPacket answerHandler(RadiusPacket request,
                                         RadiusPacket answer,
                                         RadiusPacket proxyAnswer,
                                         RadiusUpstream upstream) {
        if (proxyAnswer == null) {
            return upstreamFailed(request, answer);
        }
        if (!(request instanceof AccessRequest)) {
            return answer;
        }
        if (answer.getType() != ACCESS_ACCEPT || proxyAnswer.getType() != ACCESS_ACCEPT) {
            return RadiusPackets.create(answer.getDictionary(), ACCESS_REJECT,
                    answer.getIdentifier());
        }
        RadiusPacket accept = RadiusPackets.create(answer.getDictionary(),
                ACCESS_ACCEPT, answer.getIdentifier());
        single(answer).forEach(accept::addAttribute);
        single(proxyAnswer)
                .filter(attribute -> !isHopByHop(attribute) && isListed(attribute, upstream))
                .forEach(accept::addAttribute);
        return accept;
    }

    /**
     * The attributes of a packet one by one, those inside a Vendor-Specific attribute
     * included. A packet wraps every vendor attribute that is added to it in a
     * Vendor-Specific attribute of its own; adding a whole Vendor-Specific attribute would
     * wrap it a second time, and the device could not read it.
     */
    private static Stream<RadiusAttribute> single(RadiusPacket packet) {
        return packet.getAttributes().stream().flatMap(attribute ->
                attribute instanceof VendorSpecificAttribute
                        ? ((VendorSpecificAttribute) attribute).getSubAttributes().stream()
                        : Stream.of(attribute));
    }

    private static boolean isListed(RadiusAttribute attribute, RadiusUpstream upstream) {
        AttributeType type = attribute.getAttributeType();
        return upstream.allowsReplyAttribute(type == null ? null : type.getName());
    }

    private static boolean isHopByHop(RadiusAttribute attribute) {
        return attribute.getVendorId() == -1 && (attribute.getType() == MESSAGE_AUTHENTICATOR
                || attribute.getType() == PROXY_STATE);
    }

    // use for testing only
    /* default */ void setClient(IRadiusProxyClient client) {
        this.client = client;
    }
}
