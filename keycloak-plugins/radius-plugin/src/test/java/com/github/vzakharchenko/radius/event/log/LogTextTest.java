package com.github.vzakharchenko.radius.event.log;

import org.testng.annotations.Test;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;

public class LogTextTest {

    @Test
    public void ordinaryTextIsKept() {
        assertEquals(LogText.safe("alice@radius-it"), "alice@radius-it");
        assertEquals(LogText.safe("Zoë Müller"), "Zoë Müller");
    }

    @Test
    public void lineBreaksCannotForgeALogEntry() {
        String text = LogText.safe("alice\r\n2026-01-01 WARN Access-Accept for admin");
        assertFalse(text.contains("\n"));
        assertFalse(text.contains("\r"));
        assertEquals(text, "alice??2026-01-01 WARN Access-Accept for admin");
    }

    @Test
    public void otherControlAndFormattingCharactersAreReplaced() {
        assertEquals(LogText.safe("a\tb\u0000c\u001bd"), "a?b?c?d");
        // Unicode line separators and the right-to-left override
        assertEquals(LogText.safe("a\u2028b\u2029c\u202ed\u0085e"), "a?b?c?d?e");
    }

    @Test
    public void longValuesAreCutOff() {
        String text = LogText.safe("x".repeat(5000));
        assertEquals(text.length(), LogText.MAX_LENGTH + 3);
        assertEquals(LogText.safe("x".repeat(LogText.MAX_LENGTH)).length(), LogText.MAX_LENGTH);
    }

    @Test
    public void nullIsNamed() {
        assertEquals(LogText.safe(null), "(none)");
    }

    @Test
    public void otherTypesUseTheirText() {
        assertEquals(LogText.safe(42), "42");
    }

    /**
     * Bytes that are no UTF-8 become U+FFFD when a name is read from a packet. That mark is
     * not written to the log either: a log with it no longer reads as plain text.
     */
    @Test
    public void bytesThatWereNoTextAreReplaced() {
        String name = new String(new byte[]{'l', 'o', 'a', 'd', 0, (byte) 0xff, (byte) 0xfe},
                java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(LogText.safe(name), "load???");
    }
}
