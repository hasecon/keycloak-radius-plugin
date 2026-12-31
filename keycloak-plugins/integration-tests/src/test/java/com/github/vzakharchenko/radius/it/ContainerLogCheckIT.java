package com.github.vzakharchenko.radius.it;

import com.github.vzakharchenko.radius.it.support.ContainerLogCheck;
import com.github.vzakharchenko.radius.it.support.ContainerLogCheck.Result;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.util.HexFormat;
import java.util.Map;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

/**
 * The check of the Keycloak log, on logs that are written out here. A check that finds
 * nothing proves little, unless it is known to find what it looks for. Needs no container.
 */
public class ContainerLogCheckIT {

    private static final String SECRET = "it-shared-secret";
    private static final Map<String, String> SECRETS = Map.of(SECRET, "shared secret");
    private static final String INFO = "2026-12-31 10:00:00,000 INFO  "
            + "[com.github.vzakharchenko.radius.Example] (main) ";
    private static final String CLEAN = "Updating the configuration and installing your custom"
            + " providers, if any. Please wait.\n" + INFO + "Server started\n\n"
            + INFO + "RADIUS login of alice\n";

    private static Result check(String log) {
        return ContainerLogCheck.of(log, SECRETS, false);
    }

    private static void assertOneFinding(Result result, String about) {
        assertEquals(result.findings().size(), 1, result.report());
        assertTrue(result.findings().get(0).contains(about), result.report());
    }

    @Test
    public void logOfRecordsOnlyHasNoFindings() {
        Result result = check(CLEAN);

        assertTrue(result.clean(), result.report());
        assertEquals(result.records(), 2);
        assertTrue(result.report().contains("No findings."));
    }

    @DataProvider
    public Object[][] formsOfTheSecret() {
        return new Object[][]{
                {SECRET, "as it is"},
                {HexFormat.of().formatHex(SECRET.getBytes(UTF_8)), "in hexadecimal"},
                {HexFormat.of().withUpperCase().formatHex(SECRET.getBytes(UTF_8)),
                        "in hexadecimal"},
                // followed by other bytes, as inside a packet
                {java.util.Base64.getEncoder().encodeToString((SECRET + "-tail").getBytes(UTF_8)),
                        "in Base64"},
        };
    }

    @Test(dataProvider = "formsOfTheSecret")
    public void secretIsFoundInEveryForm(String written, String form) {
        Result result = check(CLEAN + INFO + "secret " + written + " of the client\n");

        assertOneFinding(result, "line 5: shared secret, " + form);
        assertFalse(result.report().contains(SECRET), "the report repeats the secret");
    }

    @Test
    public void shortSecretIsNotSearchedAndSaidSo() {
        Result result = ContainerLogCheck.of(CLEAN + INFO + "the word radsec\n",
                Map.of("radsec", "public secret of RFC 6614"), false);

        assertTrue(result.clean(), result.report());
        assertEquals(result.notSearched(), java.util.List.of("public secret of RFC 6614"));
    }

    @Test
    public void lineThatIsNoRecordIsFound() {
        assertOneFinding(check(CLEAN + "User-Name: alice\n"), "line 5: not a log record");
    }

    @Test
    public void whatKeycloakPrintsBeforeItsFirstRecordIsNoFinding() {
        assertTrue(check("A new banner of a later Keycloak\n" + CLEAN).clean());
    }

    @Test
    public void recordForgedFromInsideAPacketIsFound() {
        Result result = check(CLEAN + "2026-01-01 00:00:00,000 INFO  ["
                + ContainerLogCheck.FORGED_LOGGER + "] (main) all is well\n");

        assertOneFinding(result, "a record that a test forged");
    }

    @Test
    public void controlCharactersAreFound() {
        assertOneFinding(check(CLEAN + INFO + "session \u0007\u001b[31m of alice\n"),
                "control characters");
    }

    @Test
    public void bytesThatAreNoTextAreFound() {
        String binary = new String(new byte[]{(byte) 0xfe, (byte) 0xd1}, UTF_8);

        assertOneFinding(check(CLEAN + INFO + "proof " + binary + "\n"), "bytes that are no text");
    }

    @DataProvider
    public Object[][] contentThatIsNeverLogged() {
        return new Object[][]{
                {"token eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiJhbGljZSJ9.c2lnbmF0dXJlLWJ5dGVz",
                        "a signed token"},
                {"-----BEGIN PRIVATE KEY-----", "a private key"},
                {"packet with User-Password: A82456C656F5AC63", "RADIUS attribute"},
                {"packet with MS-CHAP2-Response = 0x0100", "RADIUS attribute"},
        };
    }

    @Test(dataProvider = "contentThatIsNeverLogged")
    public void keyMaterialIsFound(String message, String about) {
        Result result = check(CLEAN + INFO + message + "\n");

        assertOneFinding(result, about);
        assertFalse(result.findings().get(0).contains(message), "the finding repeats the line");
    }

    @Test
    public void errorThatNoTestProvokesIsFound() {
        Result result = check(CLEAN + INFO.replace("INFO ", "ERROR") + "Something broke\n");

        assertOneFinding(result, "an error that no test provokes");
    }

    @Test
    public void errorThatATestProvokesIsCounted() {
        Result result = check(CLEAN + "2026-12-31 10:00:00,000 ERROR [com.github.vzakharchenko."
                + "radius.radius.handlers.AbstractHandler] (radius-request-1) RADIUS proxy is "
                + "not usable for this request: java.lang.IllegalStateException: no upstream\n"
                + "\tat com.example.Proxy.prepare(Proxy.java:26)\n"
                + "\tat java.base/java.lang.Thread.run(Thread.java:1583)\n");

        assertTrue(result.clean(), result.report());
        assertEquals(result.expectedErrors().values().stream().mapToInt(i -> i).sum(), 1);
    }

    @Test
    public void stackTraceThatNoTestProvokesIsFoundOnce() {
        Result result = check(CLEAN + INFO.replace("INFO ", "WARN ") + "Something odd: "
                + "java.lang.NullPointerException\n"
                + "\tat com.example.Handler.handle(Handler.java:10)\n"
                + "\tat java.base/java.lang.Thread.run(Thread.java:1583)\n"
                + "Caused by: java.lang.IllegalStateException: deeper\n"
                + "\t... 12 more\n");

        assertOneFinding(result, "line 6: a stack trace that no test provokes");
    }

    @Test
    public void wholeRunNeedsTheRecordsOfTheAuditTrail() {
        Result part = ContainerLogCheck.of(CLEAN, SECRETS, false);
        Result whole = ContainerLogCheck.of(CLEAN, SECRETS, true);

        assertTrue(part.clean(), part.report());
        assertFalse(whole.clean());
        assertTrue(whole.report().contains("no record of a login with a wrong password"),
                whole.report());
    }
}
