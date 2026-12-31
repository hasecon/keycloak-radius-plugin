package com.github.vzakharchenko.radius.it.support;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the Keycloak log of a test run as an auditor would. The run logs everything the
 * plugin can log ({@link KeycloakRadiusContainer#LOG_LEVEL}), and the log must still
 * <ul>
 * <li>hold no password, secret, private key or token, not in hexadecimal or Base64 either;</li>
 * <li>hold no attribute of a packet that carries key material;</li>
 * <li>consist of log records only: a value from a packet that brings its own line break
 * could forge records;</li>
 * <li>have no error or stack trace that no test provokes on purpose;</li>
 * <li>after a whole run, have the records an operator relies on.</li>
 * </ul>
 * It has no knowledge of containers: it reads a text.
 */
public final class ContainerLogCheck {

    /** A logger that does not exist. Tests send records "of" it; none may arrive as one. */
    public static final String FORGED_LOGGER = "it.forged";

    /** Shorter values turn up in ordinary text by accident. */
    static final int SHORTEST_SECRET = 8;
    private static final int EXCERPT = 160;
    private static final int MOST_FINDINGS_SHOWN = 50;

    private static final Pattern RECORD = Pattern.compile("^\\d{4}-\\d{2}-\\d{2} "
            + "\\d{2}:\\d{2}:\\d{2},\\d{3} (TRACE|DEBUG|INFO|WARN|ERROR|FATAL) +"
            + "\\[([^\\]]+)] \\((.*?)\\) (.*)$");
    private static final Pattern STACK_TRACE = Pattern.compile(
            "^(\\tat .+|Caused by: .+|\\t\\.\\.\\. \\d+ more|\\tSuppressed: .+)$");
    /** What Keycloak prints outside its log format, after its first record. */
    private static final Set<String> PLAIN_LINES = Set.of("",
            "Running the server in development mode."
                    + " DO NOT use this configuration in production.");

    private static final Map<String, Pattern> NEVER = never();
    private static final String ERROR = "ERROR";
    /** The errors and stack traces that tests provoke on purpose. */
    private static final List<Expected> EXPECTED = List.of(
            new Expected(ERROR, "handlers.AbstractHandler", "RADIUS proxy is not usable for "
                    + "this request: .*", true, "ProxyIT: users whose upstream server is not, "
                    + "or in the way of 1.x, configured"),
            new Expected(ERROR, "radius.RadiusLibraryUtils", "No enabled client with the "
                    + "radius protocol was found", false, "AccountStateIT: the RADIUS client "
                    + "of the realm is disabled"),
            new Expected("DEBUG", "server.RadSecPeerAuthenticator", "RadSec connection from "
                    + "\\S+ closed: .*Exception.*", true, "RadSecIT: connections whose TLS "
                    + "handshake fails; the stack trace is for who debugs TLS"));
    /** After a whole run: the records that show that the audit trail still works. */
    private static final Map<String, Pattern> REQUIRED = required();

    private final String log;
    private final Map<String, String> secrets;
    private final List<String> findings = new ArrayList<>();
    private final List<String> notSearched = new ArrayList<>();
    private final Map<String, Integer> expectedSeen = new LinkedHashMap<>();
    private int lines;
    private int records;

    private ContainerLogCheck(String log, Map<String, String> secrets) {
        this.log = log;
        this.secrets = secrets;
    }

    private record Expected(String level, String logger, String message, boolean stackTrace,
                            String why) {
        boolean matches(Matcher logRecord) {
            return level.equals(logRecord.group(1)) && logRecord.group(2).endsWith(logger)
                    && logRecord.group(4).matches(message);
        }
    }

    /**
     * What the check found.
     *
     * @param findings       what is wrong, empty if nothing is
     * @param notSearched    the secrets that are too short to search for
     * @param expectedErrors how often each error or stack trace occurred that tests provoke
     */
    public record Result(int lines, int records, int secrets, List<String> notSearched,
                         Map<String, Integer> expectedErrors, List<String> findings) {

        public boolean clean() {
            return findings.isEmpty();
        }

        /** The report that is kept with the logs of the run. */
        public String report() {
            StringBuilder text = new StringBuilder(512)
                    .append("Check of the Keycloak log\n")
                    .append(lines).append(" lines, ").append(records).append(" records\n")
                    .append(secrets).append(" secrets and passwords searched for, as text, "
                            + "hexadecimal and Base64\n");
            notSearched.forEach(what -> text.append("not searched, shorter than ")
                    .append(SHORTEST_SECRET).append(" characters: ").append(what).append('\n'));
            expectedErrors.forEach((why, count) -> text.append(count)
                    .append(" records with an error or a stack trace that a test provokes: ")
                    .append(why).append('\n'));
            text.append(findings.isEmpty() ? "No findings.\n"
                    : findings.size() + " findings:\n");
            findings.stream().limit(MOST_FINDINGS_SHOWN)
                    .forEach(finding -> text.append("- ").append(finding).append('\n'));
            if (findings.size() > MOST_FINDINGS_SHOWN) {
                text.append("... and ").append(findings.size() - MOST_FINDINGS_SHOWN)
                        .append(" more\n");
            }
            return text.toString();
        }
    }

    /**
     * @param log      the log of Keycloak
     * @param secrets  the values that must not be in it, with what each of them is
     * @param wholeRun true if every integration test ran, so that the records they cause
     *                 must be there
     */
    public static Result of(String log, Map<String, String> secrets, boolean wholeRun) {
        ContainerLogCheck check = new ContainerLogCheck(log, secrets);
        check.readLines();
        check.searchSecrets();
        if (wholeRun) {
            REQUIRED.forEach((what, pattern) -> {
                if (!pattern.matcher(log).find()) {
                    check.findings.add("no record of " + what);
                }
            });
        }
        return new Result(check.lines, check.records,
                secrets.size() - check.notSearched.size(), List.copyOf(check.notSearched),
                Map.copyOf(check.expectedSeen), List.copyOf(check.findings));
    }

    private void readLines() {
        boolean stackTraceExpected = false;
        for (String line : log.split("\n", -1)) {
            lines++;
            Matcher record = RECORD.matcher(line);
            if (record.matches()) {
                records++;
                stackTraceExpected = readRecord(record);
            } else if (STACK_TRACE.matcher(line).matches()) {
                if (!stackTraceExpected) {
                    add("a stack trace that no test provokes", line);
                    stackTraceExpected = true; // one finding for a stack trace, not one a line
                }
            } else if (records > 0 && !PLAIN_LINES.contains(line)) {
                // before its first record Keycloak prints what it likes, and serves nobody
                add("not a log record; a value with a line break in it was logged", line);
            }
            readText(line);
        }
    }

    /**
     * @return true if a stack trace may follow this record
     */
    private boolean readRecord(Matcher record) {
        String level = record.group(1);
        String logger = record.group(2);
        if (FORGED_LOGGER.equals(logger)) {
            add("a record that a test forged from inside a packet", record.group());
            return false;
        }
        for (Expected expected : EXPECTED) {
            if (expected.matches(record)) {
                expectedSeen.merge(expected.why(), 1, Integer::sum);
                return expected.stackTrace();
            }
        }
        if (ERROR.equals(level) || "FATAL".equals(level)) {
            add("an error that no test provokes", record.group());
        }
        return false;
    }

    private void readText(String line) {
        String text = line.startsWith("\t") ? line.substring(1) : line;
        if (text.chars().anyMatch(c -> Character.isISOControl(c) || c == '\uFFFD')) {
            add("control characters or bytes that are no text", line);
        }
        NEVER.forEach((what, pattern) -> {
            if (pattern.matcher(line).find()) {
                add(what, null);
            }
        });
    }

    private void searchSecrets() {
        String lowerCase = log.toLowerCase(Locale.ROOT);
        secrets.forEach((value, what) -> {
            if (value.length() < SHORTEST_SECRET) {
                notSearched.add(what);
                return;
            }
            byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
            found(log.indexOf(value), what, "as it is");
            found(lowerCase.indexOf(HexFormat.of().formatHex(bytes)), what, "in hexadecimal");
            // the part of the Base64 text that does not depend on what follows the value
            String base64 = Base64.getEncoder().encodeToString(bytes)
                    .substring(0, bytes.length / 3 * 4);
            found(log.indexOf(base64), what, "in Base64");
        });
    }

    private void found(int index, String what, String form) {
        if (index >= 0) {
            long line = log.substring(0, index).chars().filter(c -> c == '\n').count() + 1;
            findings.add("line " + line + ": " + what + ", " + form);
        }
    }

    /**
     * @param line the line to quote, or null if the line itself must not be repeated
     */
    private void add(String what, String line) {
        StringBuilder finding = new StringBuilder("line ").append(lines).append(": ")
                .append(what);
        if (line != null) {
            finding.append(": ");
            line.chars().limit(EXCERPT).forEach(c -> finding.append(
                    Character.isISOControl(c) || c == '\uFFFD' ? '?' : (char) c));
        }
        findings.add(finding.toString());
    }

    private static Map<String, Pattern> never() {
        Map<String, Pattern> never = new LinkedHashMap<>();
        never.put("a signed token", Pattern.compile(
                "eyJ[A-Za-z0-9_-]{10,}\\.eyJ[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}"));
        never.put("a private key", Pattern.compile("-----BEGIN [A-Z ]*PRIVATE KEY-----"));
        never.put("the value of a RADIUS attribute with key material", Pattern.compile(
                "\\b(User-Password|CHAP-Password|CHAP-Challenge|MS-CHAP-Challenge"
                        + "|MS-CHAP2?-Response|MS-CHAP2-Success|MS-MPPE-(Send|Recv)-Key"
                        + "|Tunnel-Password|Class)\\s*[:=]\\s*\\S"));
        return never;
    }

    private static Map<String, Pattern> required() {
        Map<String, Pattern> required = new LinkedHashMap<>();
        required.put("a login with a wrong password (the event LOGIN_ERROR, "
                + "PapAuthenticationIT)", Pattern.compile("\\[org\\.keycloak\\.events] .*"
                + "type=\"LOGIN_ERROR\".*error=\"invalid_user_credentials\""));
        required.put("a packet with a wrong Message-Authenticator (MessageAuthenticatorIT)",
                Pattern.compile("DropLog] .*dropped: wrong Message-Authenticator"));
        required.put("an accounting record that starts no session (AccountingIT)",
                Pattern.compile("AccountingSessionManager] .* creates no session: "));
        required.put("a RadSec connection that was refused (RadSecIT)",
                Pattern.compile("RadSecPeerAuthenticator] .* refused: "));
        required.put("a call of the session API that was refused (SessionApiIT)",
                Pattern.compile("RadiusServiceImpl] .*RADIUS session API refused"));
        return required;
    }
}
