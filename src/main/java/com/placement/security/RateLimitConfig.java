package com.placement.security;

import com.placement.exception.ConfigurationException;

import java.time.Duration;
import java.util.function.Function;

/**
 * Validated configuration for per-IP and per-email rate limiting on auth endpoints.
 */
public record RateLimitConfig(
        int signupIpMaxRequests,
        int signupEmailMaxRequests,
        Duration signupWindow,
        int loginIpMaxRequests,
        int loginEmailMaxRequests,
        Duration loginWindow,
        boolean trustProxyHeaders
) {
    public static final String ENV_SIGNUP_IP_MAX = "SPMS_SIGNUP_RATE_LIMIT_IP_MAX";
    public static final String ENV_SIGNUP_EMAIL_MAX = "SPMS_SIGNUP_RATE_LIMIT_EMAIL_MAX";
    public static final String ENV_SIGNUP_WINDOW_SECONDS = "SPMS_SIGNUP_RATE_LIMIT_WINDOW_SECONDS";
    public static final String ENV_LOGIN_IP_MAX = "SPMS_LOGIN_RATE_LIMIT_IP_MAX";
    public static final String ENV_LOGIN_EMAIL_MAX = "SPMS_LOGIN_RATE_LIMIT_EMAIL_MAX";
    public static final String ENV_LOGIN_WINDOW_SECONDS = "SPMS_LOGIN_RATE_LIMIT_WINDOW_SECONDS";
    public static final String ENV_TRUST_PROXY_HEADERS = "SPMS_TRUST_PROXY_HEADERS";

    public static final int DEFAULT_SIGNUP_IP_MAX = 10;
    public static final int DEFAULT_SIGNUP_EMAIL_MAX = 3;
    public static final int DEFAULT_SIGNUP_WINDOW_SECONDS = 900;
    public static final int DEFAULT_LOGIN_IP_MAX = 20;
    public static final int DEFAULT_LOGIN_EMAIL_MAX = 5;
    public static final int DEFAULT_LOGIN_WINDOW_SECONDS = 300;

    public RateLimitConfig {
        requirePositive(signupIpMaxRequests, ENV_SIGNUP_IP_MAX);
        requirePositive(signupEmailMaxRequests, ENV_SIGNUP_EMAIL_MAX);
        requirePositiveWindow(signupWindow, ENV_SIGNUP_WINDOW_SECONDS);
        requirePositive(loginIpMaxRequests, ENV_LOGIN_IP_MAX);
        requirePositive(loginEmailMaxRequests, ENV_LOGIN_EMAIL_MAX);
        requirePositiveWindow(loginWindow, ENV_LOGIN_WINDOW_SECONDS);
    }

    public static RateLimitConfig defaults() {
        return new RateLimitConfig(
                DEFAULT_SIGNUP_IP_MAX,
                DEFAULT_SIGNUP_EMAIL_MAX,
                Duration.ofSeconds(DEFAULT_SIGNUP_WINDOW_SECONDS),
                DEFAULT_LOGIN_IP_MAX,
                DEFAULT_LOGIN_EMAIL_MAX,
                Duration.ofSeconds(DEFAULT_LOGIN_WINDOW_SECONDS),
                false
        );
    }

    public static RateLimitConfig fromEnvironment() {
        return fromLookup(System::getenv);
    }

    public static RateLimitConfig fromLookup(Function<String, String> env) {
        int signupIp = parsePositiveInt(env.apply(ENV_SIGNUP_IP_MAX), DEFAULT_SIGNUP_IP_MAX, ENV_SIGNUP_IP_MAX);
        int signupEmail = parsePositiveInt(env.apply(ENV_SIGNUP_EMAIL_MAX), DEFAULT_SIGNUP_EMAIL_MAX, ENV_SIGNUP_EMAIL_MAX);
        int signupWindowSec = parsePositiveInt(
                env.apply(ENV_SIGNUP_WINDOW_SECONDS), DEFAULT_SIGNUP_WINDOW_SECONDS, ENV_SIGNUP_WINDOW_SECONDS
        );
        int loginIp = parsePositiveInt(env.apply(ENV_LOGIN_IP_MAX), DEFAULT_LOGIN_IP_MAX, ENV_LOGIN_IP_MAX);
        int loginEmail = parsePositiveInt(env.apply(ENV_LOGIN_EMAIL_MAX), DEFAULT_LOGIN_EMAIL_MAX, ENV_LOGIN_EMAIL_MAX);
        int loginWindowSec = parsePositiveInt(
                env.apply(ENV_LOGIN_WINDOW_SECONDS), DEFAULT_LOGIN_WINDOW_SECONDS, ENV_LOGIN_WINDOW_SECONDS
        );
        boolean trustProxy = parseBoolean(env.apply(ENV_TRUST_PROXY_HEADERS), false, ENV_TRUST_PROXY_HEADERS);

        return new RateLimitConfig(
                signupIp,
                signupEmail,
                Duration.ofSeconds(signupWindowSec),
                loginIp,
                loginEmail,
                Duration.ofSeconds(loginWindowSec),
                trustProxy
        );
    }

    private static int parsePositiveInt(String raw, int defaultValue, String envName) {
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        try {
            int value = Integer.parseInt(raw.trim());
            if (value < 1) {
                throw new ConfigurationException("Invalid " + envName + ": must be a positive integer.");
            }
            return value;
        } catch (NumberFormatException ex) {
            throw new ConfigurationException("Invalid " + envName + ": expected a positive integer.");
        }
    }

    private static boolean parseBoolean(String raw, boolean defaultValue, String envName) {
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        String normalized = raw.trim().toLowerCase();
        if (normalized.equals("true")) {
            return true;
        }
        if (normalized.equals("false")) {
            return false;
        }
        throw new ConfigurationException("Invalid " + envName + ": expected 'true' or 'false'.");
    }

    private static void requirePositive(int value, String label) {
        if (value < 1) {
            throw new ConfigurationException("Invalid " + label + ": must be a positive integer.");
        }
    }

    private static void requirePositiveWindow(Duration window, String label) {
        if (window == null || window.isZero() || window.isNegative()) {
            throw new ConfigurationException("Invalid " + label + ": must be a positive duration.");
        }
    }
}
