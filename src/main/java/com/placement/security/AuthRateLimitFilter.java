package com.placement.security;

import com.placement.service.AuthService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Enforces configurable per-IP and per-email sliding-window rate limits on POST /signup and POST /login.
 * Returns a generic 429 retry-later response without revealing whether an email exists.
 */
public final class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final Logger LOGGER = Logger.getLogger(AuthRateLimitFilter.class.getName());
    private static final String GENERIC_MESSAGE = "Too many requests. Please wait and try again later.";

    private final SlidingWindowRateLimiter signupIpLimiter;
    private final SlidingWindowRateLimiter signupEmailLimiter;
    private final SlidingWindowRateLimiter loginIpLimiter;
    private final SlidingWindowRateLimiter loginEmailLimiter;
    private final boolean trustProxyHeaders;

    public AuthRateLimitFilter(RateLimitConfig config) {
        Objects.requireNonNull(config, "Rate limit config must not be null.");
        this.signupIpLimiter = new SlidingWindowRateLimiter(config.signupIpMaxRequests(), config.signupWindow());
        this.signupEmailLimiter = new SlidingWindowRateLimiter(config.signupEmailMaxRequests(), config.signupWindow());
        this.loginIpLimiter = new SlidingWindowRateLimiter(config.loginIpMaxRequests(), config.loginWindow());
        this.loginEmailLimiter = new SlidingWindowRateLimiter(config.loginEmailMaxRequests(), config.loginWindow());
        this.trustProxyHeaders = config.trustProxyHeaders();
    }

    AuthRateLimitFilter(
            SlidingWindowRateLimiter signupIpLimiter,
            SlidingWindowRateLimiter signupEmailLimiter,
            SlidingWindowRateLimiter loginIpLimiter,
            SlidingWindowRateLimiter loginEmailLimiter,
            boolean trustProxyHeaders
    ) {
        this.signupIpLimiter = signupIpLimiter;
        this.signupEmailLimiter = signupEmailLimiter;
        this.loginIpLimiter = loginIpLimiter;
        this.loginEmailLimiter = loginEmailLimiter;
        this.trustProxyHeaders = trustProxyHeaders;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getServletPath();
        return !"/signup".equals(path) && !"/login".equals(path);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String path = request.getServletPath();
        boolean isSignup = "/signup".equals(path);

        SlidingWindowRateLimiter ipLimiter = isSignup ? signupIpLimiter : loginIpLimiter;
        SlidingWindowRateLimiter emailLimiter = isSignup ? signupEmailLimiter : loginEmailLimiter;

        String clientIp = resolveClientIp(request);
        SlidingWindowRateLimiter.Decision ipDecision = ipLimiter.tryAcquire("ip:" + clientIp);
        if (!ipDecision.allowed()) {
            writeTooManyRequests(request, response, path, ipDecision.retryAfterSeconds());
            return;
        }

        String normalizedEmail = AuthService.normalizeEmail(request.getParameter("email"));
        if (!normalizedEmail.isEmpty()) {
            SlidingWindowRateLimiter.Decision emailDecision = emailLimiter.tryAcquire("email:" + normalizedEmail);
            if (!emailDecision.allowed()) {
                writeTooManyRequests(request, response, path, emailDecision.retryAfterSeconds());
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private String resolveClientIp(HttpServletRequest request) {
        if (trustProxyHeaders) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                int comma = forwarded.indexOf(',');
                String firstHop = comma >= 0 ? forwarded.substring(0, comma) : forwarded;
                String trimmed = firstHop.trim();
                if (!trimmed.isEmpty()) {
                    return trimmed;
                }
            }
        }
        String remoteAddr = request.getRemoteAddr();
        return remoteAddr == null ? "unknown" : remoteAddr;
    }

    private static void writeTooManyRequests(
            HttpServletRequest request,
            HttpServletResponse response,
            String path,
            long retryAfterSeconds
    ) throws IOException {
        // Log only endpoint and retry duration; never log emails, passwords, or raw client IPs.
        LOGGER.log(Level.WARNING,
                "endpoint={0} status=rate_limited retryAfterSeconds={1}",
                new Object[]{path, retryAfterSeconds});

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds));
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());

        String accept = request.getHeader(HttpHeaders.ACCEPT);
        if (accept != null && accept.contains(MediaType.APPLICATION_JSON_VALUE)) {
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write("{\"error\":\"" + GENERIC_MESSAGE + "\"}");
            return;
        }

        String backLink = "/signup".equals(path) ? "/signup" : "/login";
        String backLabel = "/signup".equals(path) ? "Back to Sign up" : "Back to Sign in";

        response.setContentType(MediaType.TEXT_HTML_VALUE);
        response.getWriter().write("""
                <!DOCTYPE html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <title>Please Try Again Later - Placement Manager</title>
                    <link rel="stylesheet" href="/css/app.css">
                </head>
                <body class="auth-body">
                    <main class="auth-card">
                        <div class="brand-badge">SP</div>
                        <h1>Too many requests</h1>
                        <div class="alert alert-error" role="alert">
                            """ + GENERIC_MESSAGE + """
                        </div>
                        <p class="muted">Please wait about """ + retryAfterSeconds + """
                 seconds before submitting again.</p>
                        <div class="auth-footer">
                            <a class="btn btn-primary btn-block" href=\"""" + backLink + """
                \">""" + backLabel + """
                </a>
                        </div>
                    </main>
                </body>
                </html>
                """);
    }
}
