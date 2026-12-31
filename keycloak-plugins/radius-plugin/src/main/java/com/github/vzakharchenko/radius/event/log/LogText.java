package com.github.vzakharchenko.radius.event.log;

/**
 * Makes a value that came out of a RADIUS packet safe to write on one log line. A user name or
 * a session id is chosen by whoever sends the request; with a line break in it, it could
 * otherwise forge log entries.
 */
public final class LogText {

    public static final int MAX_LENGTH = 128;

    private static final char REPLACEMENT = '?';

    private LogText() {
    }

    /**
     * @return the text with control, line-separator and formatting characters replaced by a
     * question mark, cut off after {@value #MAX_LENGTH} characters
     */
    public static String safe(Object value) {
        if (value == null) {
            return "(none)";
        }
        String text = value.toString();
        StringBuilder safe = new StringBuilder(Math.min(text.length(), MAX_LENGTH) + 3);
        text.codePoints().limit(MAX_LENGTH).forEach(codePoint -> {
            if (isPrintable(codePoint)) {
                safe.appendCodePoint(codePoint);
            } else {
                safe.append(REPLACEMENT);
            }
        });
        if (text.codePointCount(0, text.length()) > MAX_LENGTH) {
            safe.append("...");
        }
        return safe.toString();
    }

    private static boolean isPrintable(int codePoint) {
        int type = Character.getType(codePoint);
        return type != Character.CONTROL && type != Character.FORMAT
                && type != Character.LINE_SEPARATOR && type != Character.PARAGRAPH_SEPARATOR
                && type != Character.SURROGATE && type != Character.UNASSIGNED;
    }
}
