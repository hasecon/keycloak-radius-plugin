package com.github.vzakharchenko.radius.models;

import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.net.InetAddress;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotEquals;
import static org.testng.Assert.assertTrue;

public class CidrRangeTest {

    private static boolean contains(String range, String address) throws Exception {
        return CidrRange.parse(range).contains(InetAddress.getByName(address));
    }

    @Test
    public void singleAddress() throws Exception {
        assertTrue(contains("10.1.2.3", "10.1.2.3"));
        assertFalse(contains("10.1.2.3", "10.1.2.4"));
        assertTrue(CidrRange.parse("10.1.2.3").isSingleAddress());
        assertFalse(CidrRange.parse("10.1.2.0/24").isSingleAddress());
    }

    @Test
    public void ipv4Ranges() throws Exception {
        assertTrue(contains("10.1.2.0/24", "10.1.2.255"));
        assertFalse(contains("10.1.2.0/24", "10.1.3.0"));
        assertTrue(contains("10.1.2.128/25", "10.1.2.200"));
        assertFalse(contains("10.1.2.128/25", "10.1.2.127"));
        assertTrue(contains("0.0.0.0/0", "203.0.113.9"));
        // host bits in the configured value do not matter
        assertTrue(contains("10.1.2.77/24", "10.1.2.1"));
    }

    @Test
    public void ipv6Ranges() throws Exception {
        assertTrue(contains("2001:db8::/32", "2001:db8:1::5"));
        assertFalse(contains("2001:db8::/32", "2001:db9::1"));
        assertTrue(contains("::/0", "2001:db8::1"));
        // the same address written differently
        assertTrue(contains("2001:DB8:0:0:0:0:0:1", "2001:db8::1"));
    }

    @Test
    public void familiesDoNotMix() throws Exception {
        assertFalse(contains("0.0.0.0/0", "2001:db8::1"));
        assertFalse(contains("::/0", "10.0.0.1"));
        assertFalse(CidrRange.parse("10.0.0.0/8").contains(null));
    }

    @Test
    public void ipv4MappedAddressIsTreatedAsIpv4() throws Exception {
        assertTrue(contains("::ffff:10.1.2.3", "10.1.2.3"));
        assertEquals(CidrRange.parse("::ffff:10.1.2.3"), CidrRange.parse("10.1.2.3/32"));
    }

    @Test
    public void equalityIgnoresSpelling() {
        assertEquals(CidrRange.parse(" 10.1.2.77/24 "), CidrRange.parse("10.1.2.0/24"));
        assertEquals(CidrRange.parse("2001:DB8::1").hashCode(),
                CidrRange.parse("2001:db8:0:0:0:0:0:1").hashCode());
        assertEquals(CidrRange.parse("2001:DB8::1"), CidrRange.parse("2001:db8:0:0:0:0:0:1"));
        assertNotEquals(CidrRange.parse("10.1.2.0/24"), CidrRange.parse("10.1.2.0/25"));
        assertNotEquals(CidrRange.parse("10.1.2.0/24"), "10.1.2.0/24");
        assertEquals(CidrRange.parse(" 10.1.2.77/24 ").toString(), "10.1.2.77/24");
    }

    @DataProvider
    public Object[][] invalid() {
        return new Object[][]{{null}, {""}, {"nas.example.org"}, {"localhost"}, {"10.1.2"},
                {"10.1.2.3/33"}, {"10.1.2.3/-1"}, {"10.1.2.3/x"}, {"2001:db8::/129"},
                {"10.1.2.3/"}, {"300.1.2.3"}};
    }

    /** A host name must never be resolved: DNS would then decide who is trusted. */
    @Test(dataProvider = "invalid", expectedExceptions = IllegalArgumentException.class)
    public void invalidValuesAreRefused(String value) {
        CidrRange.parse(value);
    }
}
