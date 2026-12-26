package com.placement.service;

import com.placement.dao.UserRepository;
import com.placement.exception.DuplicateRecordException;
import com.placement.exception.ValidationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Handles user registration with strong validation, BCrypt password hashing,
 * and enumeration-safe duplicate handling (never reveals whether an email exists).
 */
public final class AuthService {

    public static final int MIN_PASSWORD_LENGTH = 8;
    public static final int MAX_PASSWORD_LENGTH = 72; // BCrypt effective limit
    private static final int NAME_MIN_LENGTH = 2;
    private static final int NAME_MAX_LENGTH = 100;
    private static final int EMAIL_MAX_LENGTH = 254;
    private static final String DEFAULT_ROLE = "USER";

    private static final Pattern WHITESPACE_RUN = Pattern.compile("\\s+");
    private static final Pattern CONTROL_CHARS = Pattern.compile("[\\p{Cntrl}]");
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$"
    );

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = Objects.requireNonNull(userRepository, "User repository must not be null.");
        this.passwordEncoder = Objects.requireNonNull(passwordEncoder, "Password encoder must not be null.");
    }

    /**
     * Validates input and registers a new account. If the email already exists,
     * the duplicate error is intentionally absorbed after hashing so callers
     * cannot distinguish existing accounts from newly created ones.
     */
    public void register(String rawFullName, String rawEmail, String rawPassword) {
        List<String> errors = new ArrayList<>();

        String fullName = validateFullName(rawFullName, errors);
        String email = validateEmail(rawEmail, errors);
        validatePassword(rawPassword, errors);

        if (!errors.isEmpty()) {
            throw new ValidationException(String.join(" ", errors));
        }

        // Hash before inserting so new and duplicate signups have uniform work/timing.
        String passwordHash = passwordEncoder.encode(rawPassword);

        try {
            userRepository.create(fullName, email, passwordHash, DEFAULT_ROLE);
        } catch (DuplicateRecordException ignored) {
            // Intentionally suppress to avoid email enumeration.
        }
    }

    public static String normalizeEmail(String rawEmail) {
        if (rawEmail == null) {
            return "";
        }
        return rawEmail.trim().toLowerCase(Locale.ROOT);
    }

    private static String validateFullName(String raw, List<String> errors) {
        if (raw == null || raw.isBlank()) {
            errors.add("Full name is required.");
            return "";
        }
        if (CONTROL_CHARS.matcher(raw).find()) {
            errors.add("Full name must not contain control characters.");
            return "";
        }
        String normalized = WHITESPACE_RUN.matcher(raw.trim()).replaceAll(" ");
        if (normalized.length() < NAME_MIN_LENGTH || normalized.length() > NAME_MAX_LENGTH) {
            errors.add("Full name must be between " + NAME_MIN_LENGTH + " and " + NAME_MAX_LENGTH + " characters.");
        }
        return normalized;
    }

    private static String validateEmail(String raw, List<String> errors) {
        if (raw == null || raw.isBlank()) {
            errors.add("Email is required.");
            return "";
        }
        String normalized = normalizeEmail(raw);
        if (normalized.length() > EMAIL_MAX_LENGTH) {
            errors.add("Email must be at most " + EMAIL_MAX_LENGTH + " characters.");
        } else if (CONTROL_CHARS.matcher(normalized).find() || !EMAIL_PATTERN.matcher(normalized).matches()) {
            errors.add("Email format is invalid.");
        }
        return normalized;
    }

    private static void validatePassword(String raw, List<String> errors) {
        if (raw == null || raw.isEmpty()) {
            errors.add("Password is required.");
            return;
        }
        if (raw.length() < MIN_PASSWORD_LENGTH || raw.length() > MAX_PASSWORD_LENGTH) {
            errors.add("Password must be between " + MIN_PASSWORD_LENGTH + " and " + MAX_PASSWORD_LENGTH + " characters.");
        }
    }
}
