package io.projects.ratelimiter.core;

/**
 * Result of a rate-limit check.
 *
 * @param allowed      true if the request is within the limit
 * @param remaining    how many more requests are allowed in the current window
 * @param retryAfterMs ms until the oldest request expires (only meaningful when denied)
 */
public record RateLimitResult(boolean allowed, long remaining, long retryAfterMs) {

    public static RateLimitResult allowed(long remaining) {
        return new RateLimitResult(true, remaining, 0);
    }

    public static RateLimitResult denied(long retryAfterMs) {
        return new RateLimitResult(false, 0, retryAfterMs);
    }
}
