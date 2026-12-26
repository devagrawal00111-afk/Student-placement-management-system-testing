package com.placement.service;

import com.placement.exception.ConfigurationException;
import com.placement.exception.ValidationException;
import com.placement.validation.StudentValidator;

import java.math.BigDecimal;
import java.util.function.Function;

/**
 * Validated eligibility thresholds for placement checks.
 *
 * Defaults:
 * - Minimum CGPA: 6.50 (valid range: 0.00 to 10.00, up to 2 decimal places)
 * - Maximum active backlogs: 0 (valid range: 0 or greater)
 */
public record EligibilityCriteria(BigDecimal minCgpa, int maxActiveBacklogs) {

    public static final String ENV_MIN_CGPA = "SPMS_MIN_CGPA";
    public static final String ENV_MAX_BACKLOGS = "SPMS_MAX_BACKLOGS";

    public static final BigDecimal DEFAULT_MIN_CGPA = new BigDecimal("6.50");
    public static final int DEFAULT_MAX_ACTIVE_BACKLOGS = 0;

    public EligibilityCriteria {
        minCgpa = StudentValidator.validateCgpa(minCgpa, "Minimum CGPA");
        maxActiveBacklogs = StudentValidator.validateNonNegativeInt(maxActiveBacklogs, "Maximum active backlogs");
    }

    public static EligibilityCriteria defaults() {
        return new EligibilityCriteria(DEFAULT_MIN_CGPA, DEFAULT_MAX_ACTIVE_BACKLOGS);
    }

    public static EligibilityCriteria fromEnvironment() {
        return fromLookup(System::getenv);
    }

    public static EligibilityCriteria fromLookup(Function<String, String> env) {
        BigDecimal minCgpa = parseMinCgpa(env.apply(ENV_MIN_CGPA));
        int maxBacklogs = parseMaxBacklogs(env.apply(ENV_MAX_BACKLOGS));
        try {
            return new EligibilityCriteria(minCgpa, maxBacklogs);
        } catch (ValidationException ex) {
            throw new ConfigurationException("Invalid eligibility configuration: " + ex.getMessage());
        }
    }

    private static BigDecimal parseMinCgpa(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT_MIN_CGPA;
        }
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException ex) {
            throw new ConfigurationException(
                    "Invalid " + ENV_MIN_CGPA + ": expected a decimal number between 0.00 and 10.00."
            );
        }
    }

    private static int parseMaxBacklogs(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT_MAX_ACTIVE_BACKLOGS;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            throw new ConfigurationException(
                    "Invalid " + ENV_MAX_BACKLOGS + ": expected a non-negative integer."
            );
        }
    }
}
