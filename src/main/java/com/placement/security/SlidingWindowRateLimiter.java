package com.placement.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thread-safe, bounded in-memory sliding-window rate limiter.
 * Keys are hashed before storage so raw email addresses or IPs are not retained in memory.
 */
public final class SlidingWindowRateLimiter {

    public record Decision(boolean allowed, long retryAfterSeconds) {
    }

    private static final int DEFAULT_MAX_KEYS = 10_000;
    private static final int EVICTION_INTERVAL = 256;

    private final int maxRequests;
    private final Duration window;
    private final Clock clock;
    private final int maxKeys;
    private final ConcurrentHashMap<String, Deque<Instant>> buckets = new ConcurrentHashMap<>();
    private final AtomicInteger calls = new AtomicInteger();

    public SlidingWindowRateLimiter(int maxRequests, Duration window) {
        this(maxRequests, window, Clock.systemUTC(), DEFAULT_MAX_KEYS);
    }

    public SlidingWindowRateLimiter(int maxRequests, Duration window, Clock clock) {
        this(maxRequests, window, clock, DEFAULT_MAX_KEYS);
    }

    public SlidingWindowRateLimiter(int maxRequests, Duration window, Clock clock, int maxKeys) {
        if (maxRequests < 1) {
            throw new IllegalArgumentException("maxRequests must be >= 1");
        }
        if (window == null || window.isZero() || window.isNegative()) {
            throw new IllegalArgumentException("window must be positive");
        }
        if (maxKeys < 1) {
            throw new IllegalArgumentException("maxKeys must be >= 1");
        }
        this.maxRequests = maxRequests;
        this.window = window;
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.maxKeys = maxKeys;
    }

    public Decision tryAcquire(String rawKey) {
        String hashedKey = hashKey(rawKey);
        Instant now = clock.instant();
        Instant cutoff = now.minus(window);

        if (calls.incrementAndGet() % EVICTION_INTERVAL == 0 || buckets.size() >= maxKeys) {
            evictExpired(cutoff);
        }

        if (!buckets.containsKey(hashedKey) && buckets.size() >= maxKeys) {
            // Bounded memory safeguard under abusive cardinality floods.
            long retrySeconds = Math.max(1L, window.toSeconds());
            return new Decision(false, retrySeconds);
        }

        Deque<Instant> timestamps = buckets.computeIfAbsent(hashedKey, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            prune(timestamps, cutoff);
            if (timestamps.size() >= maxRequests) {
                Instant oldest = timestamps.peekFirst();
                long millisUntilReset = oldest == null
                        ? window.toMillis()
                        : Math.max(1000L, Duration.between(now, oldest.plus(window)).toMillis());
                long retryAfterSeconds = (millisUntilReset + 999L) / 1000L;
                return new Decision(false, retryAfterSeconds);
            }
            timestamps.addLast(now);
            return new Decision(true, 0L);
        }
    }

    private void evictExpired(Instant cutoff) {
        Iterator<Map.Entry<String, Deque<Instant>>> iterator = buckets.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Deque<Instant>> entry = iterator.next();
            Deque<Instant> deque = entry.getValue();
            synchronized (deque) {
                prune(deque, cutoff);
                if (deque.isEmpty()) {
                    iterator.remove();
                }
            }
        }
    }

    private static void prune(Deque<Instant> deque, Instant cutoff) {
        while (!deque.isEmpty() && !deque.peekFirst().isAfter(cutoff)) {
            deque.pollFirst();
        }
    }

    private static String hashKey(String rawKey) {
        String value = rawKey == null ? "" : rawKey;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable.", ex);
        }
    }
}
