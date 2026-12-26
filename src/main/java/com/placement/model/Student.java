package com.placement.model;

import java.math.BigDecimal;

/**
 * Immutable representation of a student record stored for placement tracking.
 */
public record Student(
        String rollNumber,
        String fullName,
        String email,
        String department,
        int graduationYear,
        BigDecimal cgpa,
        int activeBacklogs
) {
    /**
     * Intentionally omits personal data so accidental logging of a Student instance
     * cannot leak student names, emails, or roll numbers.
     */
    @Override
    public String toString() {
        return "Student[redacted]";
    }
}
