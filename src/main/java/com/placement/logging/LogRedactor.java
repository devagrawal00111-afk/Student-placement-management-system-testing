package com.placement.logging;

import java.util.regex.Pattern;

/**
 * Redacts credentials, connection strings, tokens, and email addresses from diagnostic logs.
 */
public final class LogRedactor {

    private static final Pattern JDBC_URL_PATTERN = Pattern.compile("jdbc:[A-Za-z0-9_+:-]+://[^\\s\"']+");
    private static final Pattern SECRET_PAIR_PATTERN = Pattern.compile(
            "(?i)\\b(password|passwd|pwd|secret|token|api[_-]?key|authorization)\\s*([:=])\\s*(\"[^\"]*\"|'[^']*'|[^\\s,;]+)"
    );
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"
    );
    private static final Pattern CONTROL_CHARS_PATTERN = Pattern.compile("[\\r\\n\\t]+");

    private LogRedactor() {
    }

    public static String redact(String message) {
        if (message == null || message.isEmpty()) {
            return "";
        }
        String sanitized = CONTROL_CHARS_PATTERN.matcher(message).replaceAll(" ");
        sanitized = JDBC_URL_PATTERN.matcher(sanitized).replaceAll("[REDACTED_JDBC_URL]");
        sanitized = SECRET_PAIR_PATTERN.matcher(sanitized).replaceAll("$1$2[REDACTED]");
        sanitized = EMAIL_PATTERN.matcher(sanitized).replaceAll("[REDACTED_EMAIL]");
        return sanitized;
    }
}
