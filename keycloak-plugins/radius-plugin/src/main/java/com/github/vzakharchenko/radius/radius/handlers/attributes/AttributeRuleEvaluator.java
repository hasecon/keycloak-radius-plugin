package com.github.vzakharchenko.radius.radius.handlers.attributes;

import org.jboss.logging.Logger;
import org.tinyradius.attribute.RadiusAttribute;
import org.tinyradius.packet.AccessRequest;

import java.util.Arrays;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Evaluates the {@code REJECT_}, {@code ACCEPT_} and {@code COND_} rules that a role, group, user
 * or resource carries as attributes.
 * <p>
 * The order of the attributes does not matter: reject rules are checked first, then accept rules,
 * then conditions. A rule that names an attribute the dictionary does not know cannot be
 * evaluated; such a rule never grants access (a typo in a rule must not open the door).
 */
public final class AttributeRuleEvaluator {

    public static final String REJECT_PREFIX = "REJECT_";
    public static final String ACCEPT_PREFIX = "ACCEPT_";
    public static final String CONDITION_PREFIX = "COND_";
    public static final String REJECT_RADIUS = "REJECT_RADIUS";

    /** What to do with the attributes of one role, group, user or resource. */
    public enum Outcome {
        /** add the attributes to the answer */
        APPLY,
        /** a condition did not hold: leave the attributes out, do not reject */
        SKIP,
        /** reject the Access-Request */
        REJECT
    }

    private enum Match { YES, NO, UNKNOWN_ATTRIBUTE }

    private static final Logger LOGGER = Logger.getLogger(AttributeRuleEvaluator.class);

    private final AccessRequest accessRequest;

    public AttributeRuleEvaluator(AccessRequest accessRequest) {
        this.accessRequest = accessRequest;
    }

    public Outcome evaluate(Map<String, Set<String>> attributes) {
        if (anyRule(attributes, REJECT_PREFIX, Match.YES, true)
                || anyRule(attributes, ACCEPT_PREFIX, Match.NO, true)) {
            return Outcome.REJECT;
        }
        if (anyRule(attributes, CONDITION_PREFIX, Match.NO, false)) {
            return Outcome.SKIP;
        }
        return hasRejectRadius(attributes) ? Outcome.REJECT : Outcome.APPLY;
    }

    public static boolean isRejectRadius(String attributeName) {
        return REJECT_RADIUS.equalsIgnoreCase(attributeName.trim());
    }

    private static boolean hasRejectRadius(Map<String, Set<String>> attributes) {
        return attributes.keySet().stream().anyMatch(AttributeRuleEvaluator::isRejectRadius);
    }

    /**
     * @return true if a rule with this prefix has the given result, or cannot be evaluated
     */
    private boolean anyRule(Map<String, Set<String>> attributes, String prefix,
                            Match triggering, boolean rejects) {
        for (Map.Entry<String, Set<String>> entry : attributes.entrySet()) {
            String target = ruleTarget(entry.getKey(), prefix);
            if (target != null) {
                Match match = match(target, entry.getValue());
                if (match == Match.UNKNOWN_ATTRIBUTE) {
                    LOGGER.warnf("Rule %s names the RADIUS attribute '%s', which is not in the"
                                    + " dictionary. %s", entry.getKey(), target, rejects
                                    ? "The request is rejected."
                                    : "Its attributes are not applied.");
                    return true;
                }
                if (match == triggering) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String ruleTarget(String attributeName, String prefix) {
        String name = attributeName.trim();
        if (isRejectRadius(name) || !name.toUpperCase(Locale.ROOT).startsWith(prefix)) {
            return null;
        }
        return name.substring(prefix.length()).trim();
    }

    private Match match(String radiusAttributeName, Collection<String> values) {
        if (accessRequest.getDictionary().getAttributeTypeByName(radiusAttributeName) == null) {
            return Match.UNKNOWN_ATTRIBUTE;
        }
        RadiusAttribute attribute = accessRequest.getAttribute(radiusAttributeName);
        if (attribute == null || values == null) {
            return Match.NO;
        }
        String requestValue = attribute.getValueString();
        boolean found = values.stream()
                .flatMap(value -> Arrays.stream(value.split(",")))
                .map(String::trim)
                .anyMatch(value -> !value.isEmpty() && value.equals(requestValue));
        return found ? Match.YES : Match.NO;
    }
}
