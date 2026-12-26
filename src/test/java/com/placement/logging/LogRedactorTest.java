package com.placement.logging;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LogRedactorTest {

    @Test
    void redactsConnectionUrlsSecretsEmailsAndNewlines() {
        String raw = "Connecting jdbc:mysql://db.internal:3306/student_placement?user=a&password=pw "
                + "api_key=sk_test_123 password=mysecret\nuser=student.one@example.edu";

        String redacted = LogRedactor.redact(raw);

        assertFalse(redacted.contains("db.internal"));
        assertFalse(redacted.contains("sk_test_123"));
        assertFalse(redacted.contains("mysecret"));
        assertFalse(redacted.contains("student.one@example.edu"));
        assertFalse(redacted.contains("\n"));
        assertTrue(redacted.contains("[REDACTED_JDBC_URL]"));
        assertTrue(redacted.contains("[REDACTED]"));
        assertTrue(redacted.contains("[REDACTED_EMAIL]"));
    }
}
