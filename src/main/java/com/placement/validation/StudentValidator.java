package com.placement.validation;

import com.placement.exception.ValidationException;
import com.placement.model.Student;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Validates and normalizes student fields in Java before database operations.
 */
public final class StudentValidator {

    public static final int MIN_GRADUATION_YEAR = 1950;
    public static final int MAX_GRADUATION_YEAR = 2100;
    public static final BigDecimal MIN_CGPA = new BigDecimal("0.00");
    public static final BigDecimal MAX_CGPA = new BigDecimal("10.00");

    private static final int ROLL_MIN_LENGTH = 2;
    private static final int ROLL_MAX_LENGTH = 32;
    private static final int NAME_MIN_LENGTH = 2;
    private static final int NAME_MAX_LENGTH = 100;
    private static final int EMAIL_MAX_LENGTH = 254;
    private static final int DEPT_MIN_LENGTH = 2;
    private static final int DEPT_MAX_LENGTH = 80;

    private static final Pattern ROLL_PATTERN = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9_-]*$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$"
    );
    private static final Pattern WHITESPACE_RUN = Pattern.compile("\\s+");
    private static final Pattern CONTROL_CHARS = Pattern.compile("[\\p{Cntrl}]");

    private StudentValidator() {
    }

    public static Student validateAndNormalize(Student input) {
        if (input == null) {
            throw new ValidationException("Student data is required.");
        }

        List<String> errors = new ArrayList<>();

        String rollNumber = validateRollNumberOrCollect(input.rollNumber(), errors);
        String fullName = validateTextOrCollect(input.fullName(), "Full name", NAME_MIN_LENGTH, NAME_MAX_LENGTH, errors);
        String email = validateEmailOrCollect(input.email(), errors);
        String department = validateTextOrCollect(input.department(), "Department", DEPT_MIN_LENGTH, DEPT_MAX_LENGTH, errors);

        if (input.graduationYear() < MIN_GRADUATION_YEAR || input.graduationYear() > MAX_GRADUATION_YEAR) {
            errors.add("Graduation year must be between " + MIN_GRADUATION_YEAR + " and " + MAX_GRADUATION_YEAR + ".");
        }

        BigDecimal cgpa = validateCgpaOrCollect(input.cgpa(), "CGPA", errors);

        if (input.activeBacklogs() < 0) {
            errors.add("Active backlogs must be 0 or greater.");
        }

        if (!errors.isEmpty()) {
            throw new ValidationException(String.join(" ", errors));
        }

        return new Student(rollNumber, fullName, email, department, input.graduationYear(), cgpa, input.activeBacklogs());
    }

    public static String normalizeRollNumber(String rawRollNumber) {
        List<String> errors = new ArrayList<>();
        String normalized = validateRollNumberOrCollect(rawRollNumber, errors);
        if (!errors.isEmpty()) {
            throw new ValidationException(String.join(" ", errors));
        }
        return normalized;
    }

    public static BigDecimal validateCgpa(BigDecimal rawCgpa, String label) {
        List<String> errors = new ArrayList<>();
        BigDecimal normalized = validateCgpaOrCollect(rawCgpa, label, errors);
        if (!errors.isEmpty()) {
            throw new ValidationException(String.join(" ", errors));
        }
        return normalized;
    }

    public static int validateNonNegativeInt(int value, String label) {
        if (value < 0) {
            throw new ValidationException(label + " must be 0 or greater.");
        }
        return value;
    }

    private static String validateRollNumberOrCollect(String raw, List<String> errors) {
        if (raw == null || raw.isBlank()) {
            errors.add("Roll number is required.");
            return "";
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (normalized.length() < ROLL_MIN_LENGTH || normalized.length() > ROLL_MAX_LENGTH) {
            errors.add("Roll number must be between " + ROLL_MIN_LENGTH + " and " + ROLL_MAX_LENGTH + " characters.");
        } else if (!ROLL_PATTERN.matcher(normalized).matches()) {
            errors.add("Roll number may contain only letters, digits, hyphens, and underscores.");
        }
        return normalized;
    }

    private static String validateTextOrCollect(String raw, String label, int min, int max, List<String> errors) {
        if (raw == null || raw.isBlank()) {
            errors.add(label + " is required.");
            return "";
        }
        if (CONTROL_CHARS.matcher(raw).find()) {
            errors.add(label + " must not contain control characters.");
            return "";
        }
        String normalized = WHITESPACE_RUN.matcher(raw.trim()).replaceAll(" ");
        if (normalized.length() < min || normalized.length() > max) {
            errors.add(label + " must be between " + min + " and " + max + " characters.");
        }
        return normalized;
    }

    private static String validateEmailOrCollect(String raw, List<String> errors) {
        if (raw == null || raw.isBlank()) {
            errors.add("Email is required.");
            return "";
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() > EMAIL_MAX_LENGTH) {
            errors.add("Email must be at most " + EMAIL_MAX_LENGTH + " characters.");
        } else if (CONTROL_CHARS.matcher(normalized).find() || !EMAIL_PATTERN.matcher(normalized).matches()) {
            errors.add("Email format is invalid.");
        }
        return normalized;
    }

    private static BigDecimal validateCgpaOrCollect(BigDecimal raw, String label, List<String> errors) {
        if (raw == null) {
            errors.add(label + " is required.");
            return MIN_CGPA;
        }
        BigDecimal stripped = raw.stripTrailingZeros();
        if (stripped.scale() > 2) {
            errors.add(label + " must have at most 2 decimal places.");
            return MIN_CGPA;
        }
        if (raw.compareTo(MIN_CGPA) < 0 || raw.compareTo(MAX_CGPA) > 0) {
            errors.add(label + " must be between 0.00 and 10.00.");
            return MIN_CGPA;
        }
        return raw.setScale(2, RoundingMode.UNNECESSARY);
    }
}
