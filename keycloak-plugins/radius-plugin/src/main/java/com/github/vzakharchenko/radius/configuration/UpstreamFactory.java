package com.github.vzakharchenko.radius.configuration;

import com.github.vzakharchenko.radius.models.CidrRange;
import com.github.vzakharchenko.radius.models.RadiusUpstream;
import com.github.vzakharchenko.radius.models.file.RadiusConfigModel;
import com.github.vzakharchenko.radius.models.file.RadiusUpstreamModel;
import org.jboss.logging.Logger;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Builds the upstream RADIUS servers of radius.config ("upstreams") and refuses entries that
 * cannot be used safely.
 */
public final class UpstreamFactory {

    private static final Logger LOGGER = Logger.getLogger(UpstreamFactory.class);
    private static final String PREFIX = "radius.config: ";
    private static final int MAX_PORT = 65_535;

    private UpstreamFactory() {
    }

    public static List<RadiusUpstream> create(RadiusConfigModel config) {
        List<RadiusUpstreamModel> models = config.getUpstreams();
        List<RadiusUpstream> upstreams = new ArrayList<>(models.size());
        Set<String> names = HashSet.newHashSet(models.size());
        for (RadiusUpstreamModel model : models) {
            RadiusUpstream upstream = fromModel(model);
            if (!names.add(upstream.getName().toLowerCase(Locale.ROOT))) {
                throw new IllegalStateException(PREFIX + "two upstreams are named \""
                        + upstream.getName() + '"');
            }
            upstreams.add(upstream);
        }
        return upstreams;
    }

    private static RadiusUpstream fromModel(RadiusUpstreamModel model) {
        if (model.getName() == null || model.getName().isBlank()) {
            throw new IllegalStateException(PREFIX + "an upstream has no \"name\"");
        }
        String name = model.getName().trim();
        String owner = "upstream \"" + name + '"';
        SecretPolicy.check(owner, model.getSharedSecret());
        if (!model.isRequireMessageAuthenticator()) {
            LOGGER.warnf("%s%s does not require Message-Authenticator on its answers and is "
                    + "open to the BlastRADIUS attack (CVE-2024-3596)", PREFIX, owner);
        }
        return RadiusUpstream.builder(name, address(owner, model.getAddress()))
                .authPort(port(owner, "authPort", model.getAuthPort()))
                .accountingPort(port(owner, "accountingPort", model.getAccountingPort()))
                .secret(model.getSharedSecret())
                .requireMessageAuthenticator(model.isRequireMessageAuthenticator())
                .replyAttributes(replyAttributes(owner, model.getReplyAttributes()))
                .build();
    }

    /** Left out: every attribute, as before. Listed: only those, and an empty list none. */
    private static List<String> replyAttributes(String owner, List<String> names) {
        if (names != null && names.stream().anyMatch(name -> name == null || name.isBlank())) {
            throw new IllegalStateException(PREFIX + owner + ": \"replyAttributes\" lists "
                    + "an empty attribute name");
        }
        return names;
    }

    private static InetAddress address(String owner, String value) {
        try {
            return CidrRange.address(value);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(PREFIX + owner + ": \"address\" must be one "
                    + "literal IP address", e);
        }
    }

    private static int port(String owner, String field, int value) {
        if (value < 1 || value > MAX_PORT) {
            throw new IllegalStateException(PREFIX + owner + ": \"" + field + "\" is not a "
                    + "port number");
        }
        return value;
    }
}
