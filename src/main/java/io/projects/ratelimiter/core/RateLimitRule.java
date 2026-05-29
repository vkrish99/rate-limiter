package io.projects.ratelimiter.core;

import java.time.Duration;

/**
 * Defines a rate-limit policy: how many requests are allowed per window.
 */
public record RateLimitRule(String name, int limit, Duration window) {

    /** Convenience factory for the most common case. */
    public static RateLimitRule of(String name, int limit, Duration window) {
        return new RateLimitRule(name, limit, window);
    }

    public long windowMillis() {
        return window.toMillis();
    }
}
