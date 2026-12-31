package com.github.vzakharchenko.radius.configuration;

import com.github.vzakharchenko.radius.models.RadiusServerSettings;
import com.github.vzakharchenko.radius.models.RadiusUpstream;
import com.github.vzakharchenko.radius.models.file.RadiusConfigModel;
import com.github.vzakharchenko.radius.models.file.RadiusUpstreamModel;
import org.testng.annotations.Test;

import java.util.List;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.expectThrows;

public class UpstreamFactoryTest {

    private static final String SECRET = "upstream-secret-0123456789";

    private static RadiusUpstreamModel model(String name, String address) {
        RadiusUpstreamModel model = new RadiusUpstreamModel();
        model.setName(name);
        model.setAddress(address);
        model.setSharedSecret(SECRET);
        return model;
    }

    private static List<RadiusUpstream> create(RadiusUpstreamModel... models) {
        RadiusConfigModel config = new RadiusConfigModel();
        config.setUpstreams(List.of(models));
        return UpstreamFactory.create(config);
    }

    @Test
    public void noUpstreamsIsFine() {
        assertTrue(UpstreamFactory.create(new RadiusConfigModel()).isEmpty());
        RadiusConfigModel config = new RadiusConfigModel();
        config.setUpstreams(null);
        assertTrue(UpstreamFactory.create(config).isEmpty());
    }

    @Test
    public void defaultsAreTheStandardPortsAndARequiredMessageAuthenticator() {
        RadiusUpstream upstream = create(model("campus", "192.0.2.7")).get(0);
        assertEquals(upstream.getName(), "campus");
        assertEquals(upstream.authEndpoint().getPort(), 1812);
        assertEquals(upstream.accountingEndpoint().getPort(), 1813);
        assertEquals(upstream.authEndpoint().getAddress().getHostAddress(), "192.0.2.7");
        assertTrue(upstream.isRequireMessageAuthenticator());
        assertEquals(upstream.getSecret(), SECRET);
        assertFalse(upstream.toString().contains(SECRET));
    }

    @Test
    public void portsAndMessageAuthenticatorCanBeSet() {
        RadiusUpstreamModel model = model("campus", "2001:db8::7");
        model.setAuthPort(11812);
        model.setAccountingPort(11813);
        model.setRequireMessageAuthenticator(false);
        RadiusUpstream upstream = create(model).get(0);
        assertEquals(upstream.authEndpoint().getPort(), 11812);
        assertEquals(upstream.accountingEndpoint().getPort(), 11813);
        assertFalse(upstream.isRequireMessageAuthenticator());
    }

    /** Optional: which attributes of an Access-Accept of the upstream reach the device. */
    @Test
    public void replyAttributesLimitWhatAnUpstreamMayAdd() {
        RadiusUpstreamModel model = model("campus", "192.0.2.50");
        RadiusUpstream all = create(model).getFirst();
        assertTrue(all.passesEveryReplyAttribute());
        assertTrue(all.allowsReplyAttribute("Filter-Id"));
        assertTrue(all.allowsReplyAttribute(null), "also what the dictionary does not know");

        model.setReplyAttributes(List.of("Session-Timeout", " framed-ip-address "));
        RadiusUpstream some = create(model).getFirst();
        assertFalse(some.passesEveryReplyAttribute());
        assertTrue(some.allowsReplyAttribute("session-timeout"));
        assertTrue(some.allowsReplyAttribute("Framed-IP-Address"));
        assertFalse(some.allowsReplyAttribute("Filter-Id"));
        assertFalse(some.allowsReplyAttribute(null));

        model.setReplyAttributes(List.of());
        assertFalse(create(model).getFirst().allowsReplyAttribute("Session-Timeout"));

        model.setReplyAttributes(List.of("Session-Timeout", " "));
        assertTrue(expectThrows(IllegalStateException.class, () -> create(model))
                .getMessage().contains("\"replyAttributes\""));
    }

    @Test(expectedExceptions = IllegalStateException.class,
            expectedExceptionsMessageRegExp = ".*literal IP address.*")
    public void hostNameIsRefused() {
        create(model("campus", "radius.example.org"));
    }

    @Test(expectedExceptions = IllegalStateException.class,
            expectedExceptionsMessageRegExp = ".*no \"name\".*")
    public void nameIsRequired() {
        create(model(" ", "192.0.2.7"));
    }

    @Test(expectedExceptions = IllegalStateException.class)
    public void weakSecretIsRefused() {
        RadiusUpstreamModel model = model("campus", "192.0.2.7");
        model.setSharedSecret("secret");
        create(model);
    }

    @Test(expectedExceptions = IllegalStateException.class,
            expectedExceptionsMessageRegExp = ".*two upstreams.*")
    public void namesAreUnique() {
        create(model("campus", "192.0.2.7"), model("Campus", "192.0.2.8"));
    }

    @Test(expectedExceptions = IllegalStateException.class,
            expectedExceptionsMessageRegExp = ".*authPort.*")
    public void portMustBeAPortNumber() {
        RadiusUpstreamModel model = model("campus", "192.0.2.7");
        model.setAuthPort(70_000);
        create(model);
    }

    @Test
    public void settingsFindAnUpstreamByNameWhateverTheCase() {
        RadiusServerSettings settings = new RadiusServerSettings();
        settings.setUpstreams(create(model("Campus", "192.0.2.7")));
        assertNotNull(settings.findUpstream("campus"));
        assertNotNull(settings.findUpstream(" CAMPUS "));
        assertNull(settings.findUpstream("other"));
        assertNull(settings.findUpstream(null));
        assertEquals(settings.getUpstreams().size(), 1);
    }

    @Test
    public void upstreamsAreEqualByName() {
        RadiusUpstream first = create(model("campus", "192.0.2.7")).get(0);
        RadiusUpstream second = create(model("campus", "192.0.2.8")).get(0);
        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
        assertFalse(first.equals(create(model("other", "192.0.2.7")).get(0)));
    }
}
