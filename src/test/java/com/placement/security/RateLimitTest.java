package com.placement.security;

import com.placement.exception.ConfigurationException;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimitTest {

    @Test
    void loadsDefaultsAndValidatesOverrides() {
        RateLimitConfig defaults = RateLimitConfig.fromLookup(k -> null);
        assertEquals(10, defaults.signupIpMaxRequests());
        assertEquals(3, defaults.signupEmailMaxRequests());
        assertEquals(Duration.ofSeconds(900), defaults.signupWindow());
        assertEquals(20, defaults.loginIpMaxRequests());
        assertEquals(5, defaults.loginEmailMaxRequests());
        assertEquals(Duration.ofSeconds(300), defaults.loginWindow());
        assertFalse(defaults.trustProxyHeaders());

        Map<String, String> custom = Map.of(
                RateLimitConfig.ENV_SIGNUP_IP_MAX, "4",
                RateLimitConfig.ENV_SIGNUP_EMAIL_MAX, "2",
                RateLimitConfig.ENV_SIGNUP_WINDOW_SECONDS, "60",
                RateLimitConfig.ENV_TRUST_PROXY_HEADERS, "true"
        );
        RateLimitConfig parsed = RateLimitConfig.fromLookup(custom::get);
        assertEquals(4, parsed.signupIpMaxRequests());
        assertEquals(2, parsed.signupEmailMaxRequests());
        assertEquals(Duration.ofSeconds(60), parsed.signupWindow());
        assertTrue(parsed.trustProxyHeaders());

        assertThrows(ConfigurationException.class, () ->
                RateLimitConfig.fromLookup(Map.of(RateLimitConfig.ENV_SIGNUP_IP_MAX, "0")::get));
        assertThrows(ConfigurationException.class, () ->
                RateLimitConfig.fromLookup(Map.of(RateLimitConfig.ENV_TRUST_PROXY_HEADERS, "maybe")::get));
    }

    @Test
    void slidingWindowEnforcesLimitAndResetsAfterWindow() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-26T00:00:00Z"));
        SlidingWindowRateLimiter limiter = new SlidingWindowRateLimiter(2, Duration.ofSeconds(60), clock);

        assertTrue(limiter.tryAcquire("ip:127.0.0.1").allowed());
        assertTrue(limiter.tryAcquire("ip:127.0.0.1").allowed());

        SlidingWindowRateLimiter.Decision blocked = limiter.tryAcquire("ip:127.0.0.1");
        assertFalse(blocked.allowed());
        assertTrue(blocked.retryAfterSeconds() >= 1);

        // Separate key is independent.
        assertTrue(limiter.tryAcquire("ip:10.0.0.2").allowed());

        // Advancing past the window allows requests again.
        clock.advance(Duration.ofSeconds(61));
        assertTrue(limiter.tryAcquire("ip:127.0.0.1").allowed());
    }

    @Test
    void authFilterEnforcesPerEmailAndPerIpLimitsWithGeneric429() throws Exception {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-26T00:00:00Z"));
        AuthRateLimitFilter filter = new AuthRateLimitFilter(
                new SlidingWindowRateLimiter(5, Duration.ofSeconds(60), clock),
                new SlidingWindowRateLimiter(2, Duration.ofSeconds(60), clock),
                new SlidingWindowRateLimiter(5, Duration.ofSeconds(60), clock),
                new SlidingWindowRateLimiter(2, Duration.ofSeconds(60), clock),
                false
        );

        AtomicInteger passedThrough = new AtomicInteger();
        FilterChain chain = (req, res) -> passedThrough.incrementAndGet();

        // First two signups for the same email pass (different IPs to test email bucket).
        for (int i = 0; i < 2; i++) {
            MockHttpServletRequest req = post("/signup", "10.0.0." + i, "User@Example.EDU");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, chain);
            assertEquals(200, res.getStatus());
        }

        // Third signup for same email (different case/whitespace, different IP) is rate limited with 429.
        MockHttpServletRequest emailBlockedReq = post("/signup", "10.0.0.9", "  user@example.edu ");
        MockHttpServletResponse emailBlockedRes = new MockHttpServletResponse();
        filter.doFilter(emailBlockedReq, emailBlockedRes, chain);

        assertEquals(429, emailBlockedRes.getStatus());
        assertNotNull(emailBlockedRes.getHeader("Retry-After"));
        assertTrue(emailBlockedRes.getContentAsString().contains("Too many requests"));
        assertFalse(emailBlockedRes.getContentAsString().toLowerCase().contains("already exists"));
        assertFalse(emailBlockedRes.getContentAsString().toLowerCase().contains("user@example.edu"));
        assertEquals(2, passedThrough.get());

        // GET /signup is never rate limited.
        MockHttpServletRequest getReq = new MockHttpServletRequest("GET", "/signup");
        getReq.setServletPath("/signup");
        MockHttpServletResponse getRes = new MockHttpServletResponse();
        filter.doFilter(getReq, getRes, chain);
        assertEquals(200, getRes.getStatus());
        assertEquals(3, passedThrough.get());
    }

    @Test
    void ignoresSpoofedForwardedForWhenUntrusted() throws Exception {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-26T00:00:00Z"));
        AuthRateLimitFilter filter = new AuthRateLimitFilter(
                new SlidingWindowRateLimiter(1, Duration.ofSeconds(60), clock),
                new SlidingWindowRateLimiter(10, Duration.ofSeconds(60), clock),
                new SlidingWindowRateLimiter(10, Duration.ofSeconds(60), clock),
                new SlidingWindowRateLimiter(10, Duration.ofSeconds(60), clock),
                false
        );

        FilterChain chain = (req, res) -> {};

        MockHttpServletRequest first = post("/signup", "192.0.2.1", "a@example.edu");
        first.addHeader("X-Forwarded-For", "198.51.100.1");
        MockHttpServletResponse firstRes = new MockHttpServletResponse();
        filter.doFilter(first, firstRes, chain);
        assertEquals(200, firstRes.getStatus());

        // Spoofed X-Forwarded-For must NOT bypass IP limit when trustProxyHeaders=false.
        MockHttpServletRequest second = post("/signup", "192.0.2.1", "b@example.edu");
        second.addHeader("X-Forwarded-For", "203.0.113.55");
        MockHttpServletResponse secondRes = new MockHttpServletResponse();
        filter.doFilter(second, secondRes, chain);
        assertEquals(429, secondRes.getStatus());
    }

    private static MockHttpServletRequest post(String path, String remoteAddr, String email) {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", path);
        req.setServletPath(path);
        req.setRemoteAddr(remoteAddr);
        req.setParameter("email", email);
        return req;
    }

    private static final class MutableClock extends Clock {
        private Instant current;

        private MutableClock(Instant initial) {
            this.current = initial;
        }

        void advance(Duration duration) {
            this.current = this.current.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
