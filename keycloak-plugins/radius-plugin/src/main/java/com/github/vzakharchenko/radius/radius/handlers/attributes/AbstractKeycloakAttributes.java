package com.github.vzakharchenko.radius.radius.handlers.attributes;

import com.github.vzakharchenko.radius.RadiusHelper;
import com.github.vzakharchenko.radius.models.RadiusAttributeHolder;
import com.github.vzakharchenko.radius.providers.IRadiusServiceProvider;
import com.github.vzakharchenko.radius.radius.handlers.session.KeycloakSessionUtils;
import com.github.vzakharchenko.radius.radius.holder.IRadiusUserInfoGetter;
import org.jboss.logging.Logger;
import org.keycloak.models.KeycloakSession;
import org.tinyradius.attribute.AttributeType;
import org.tinyradius.dictionary.Dictionary;
import org.tinyradius.packet.AccessRequest;
import org.tinyradius.packet.RadiusPacket;

import java.util.*;

@SuppressWarnings("PMD.CouplingBetweenObjects")
public abstract class AbstractKeycloakAttributes<T> implements KeycloakAttributes {

    private static final Logger LOGGER = Logger.getLogger(AbstractKeycloakAttributes.class);
    public static final String REJECT_CONDITIONS = AttributeRuleEvaluator.REJECT_PREFIX;
    public static final String CONDITION = AttributeRuleEvaluator.CONDITION_PREFIX;
    public static final String ACCEPT_CONDITION = AttributeRuleEvaluator.ACCEPT_PREFIX;
    public static final String REJECT_RADIUS = AttributeRuleEvaluator.REJECT_RADIUS;
    protected final KeycloakSession session;
    protected final IRadiusUserInfoGetter radiusUserInfoGetter;
    protected final AccessRequest accessRequest;

    private final List<RadiusAttributeHolder<T>> attributeHolders = new ArrayList<>();
    private final AttributeRuleEvaluator ruleEvaluator;

    public AbstractKeycloakAttributes(KeycloakSession session,
                                      AccessRequest accessRequest) {
        this.session = session;
        this.accessRequest = accessRequest;
        this.radiusUserInfoGetter = KeycloakSessionUtils.getRadiusUserInfo(session);
        this.ruleEvaluator = new AttributeRuleEvaluator(accessRequest);
    }


    /**
     * A role, group or user may list the services it is meant for. The attributes are only
     * applied when the request belongs to one of the listed services; a name that no service
     * provider knows never matches.
     */
    private boolean serviceNotAllowed(Set<String> serviceStrings,
                                      Collection<IRadiusServiceProvider> providers) {
        List<String> services = serviceStrings == null ? List.of() : serviceStrings.stream()
                .flatMap(serviceString -> Arrays.stream(serviceString.split(",")))
                .map(String::trim).filter(service -> !service.isEmpty()).toList();
        return !services.isEmpty() && services.stream()
                .noneMatch(service -> isRequestedService(service, providers));
    }

    private boolean isRequestedService(String service,
                                       Collection<IRadiusServiceProvider> providers) {
        IRadiusServiceProvider provider = providers.stream().filter(
                serviceProvider -> service.equalsIgnoreCase(serviceProvider.serviceName()))
                .findFirst().orElse(null);
        if (provider == null) {
            LOGGER.warnf("Unknown RADIUS service '%s' in a service restriction;"
                    + " it does not match any request", service);
            return false;
        }
        return provider.checkService(accessRequest);
    }

    /**
     * Applies the REJECT_, ACCEPT_ and COND_ rules and the service restriction of one role,
     * group, user or resource.
     *
     * @return the attributes to add to the answer; empty if they must not be applied
     */
    protected Map<String, Set<String>> filter(Map<String, Set<String>> attributes) {
        switch (ruleEvaluator.evaluate(attributes)) {
            case REJECT:
                radiusUserInfoGetter.getBuilder().forceReject();
                return new HashMap<>();
            case SKIP:
                return new HashMap<>();
            default:
                return filterServiceAttributes(attributes);
        }
    }

    protected Map<String, Set<String>> filterServiceAttributes(Map<String,
            Set<String>> attributes) {
        Map<String, List<IRadiusServiceProvider>> serviceMap = RadiusHelper
                .getServiceMap(session);
        for (Map.Entry<String, List<IRadiusServiceProvider>> entry : serviceMap.entrySet()) {
            String attributeName = entry.getKey();
            List<IRadiusServiceProvider> providers = entry.getValue();
            Set<String> serviceStrings = attributes.get(attributeName);

            if (serviceNotAllowed(serviceStrings, providers)) {
                return new HashMap<>();
            }
        }
        return attributes;
    }

    protected abstract KeycloakAttributesType getType();

    protected abstract Set<T> getKeycloakTypes();

    protected abstract Map<String, Set<String>> getAttributes(T type);

    @Override
    public KeycloakAttributes read() {
        Set<T> groups = getKeycloakTypes();
        for (T type : groups) {
            Map<String, Set<String>> attributes = getAttributes(type);
            if (attributes != null) {
                for (Map.Entry<String, Set<String>> entry : attributes.entrySet()) {
                    RadiusAttributeHolder<T> attributeHolder =
                            new RadiusAttributeHolder<>(getType(), type);
                    attributeHolder.addAttribute(entry.getKey(), entry.getValue());
                    attributeHolders.add(attributeHolder);
                }
            }
        }
        return this;
    }


    private boolean testAttribute(String attributeName, Dictionary dictionary) {
        AttributeType attributeType = dictionary.getAttributeTypeByName(attributeName);
        if (attributeType == null) {
            String message = "Attribute " + attributeName + " does not exists";
            LOGGER.trace(message);
            return false;
        }
        return true;
    }

    @Override
    public KeycloakAttributes ignoreUndefinedAttributes(Dictionary dictionary) {
        for (RadiusAttributeHolder<T> attributeHolder : attributeHolders) {
            attributeHolder.filter(entry -> entry.getValue() != null &&
                    !entry.getValue().isEmpty() &&
                    testAttribute(entry.getKey(), dictionary));
        }
        return this;
    }

    @Override
    public void fillAnswer(RadiusPacket answer) {
        for (RadiusAttributeHolder<T> attributeHolder : attributeHolders) {
            Map<String, Set<String>> attributes = attributeHolder.getAttributes();
            for (Map.Entry<String, Set<String>> entry : attributes.entrySet()) {
                String attributeName = entry.getKey();
                for (String value : entry.getValue()) {
                    answer.addAttribute(attributeName, value);
                }
            }
        }
    }
}
