package io.projects.ratelimiter.core;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Sliding-window rate limiter backed by Redis.
 *
 * <p>Uses an atomic Lua script (scripts/sliding_window.lua) to evaluate and
 * record each request in a single round-trip — no TOCTOU race conditions.
 *
 * <p>Data model: each unique (key, rule) pair maps to a Redis Sorted Set where
 * each member is a unique request ID and its score is the request timestamp in
 * milliseconds. Old entries are pruned inside the Lua script on every call.
 */
@Component
public class SlidingWindowRateLimiter {

    private static final Logger log = LoggerFactory.getLogger(SlidingWindowRateLimiter.class);

    private final StringRedisTemplate redis;
    private final RedisScript<List<Long>> script;

    public SlidingWindowRateLimiter(StringRedisTemplate redis) {
        this.redis = redis;
        this.script = RedisScript.of(
                new ClassPathResource("scripts/sliding_window.lua"),
                (Class<List<Long>>) (Class<?>) List.class
        );
    }

    /**
     * Check and record a request for the given identifier against the given rule.
     *
     * @param identifier uniquely identifies the caller (e.g. userId, IP, API key)
     * @param rule       the rate-limit policy to apply
     * @return result indicating whether the request is allowed and how many remain
     */
    public RateLimitResult check(String identifier, RateLimitRule rule) {
        String redisKey = buildKey(identifier, rule);
        long nowMs       = Instant.now().toEpochMilli();
        String requestId = UUID.randomUUID().toString();

        List<Long> result = redis.execute(
                script,
                List.of(redisKey),
                String.valueOf(nowMs),
                String.valueOf(rule.windowMillis()),
                String.valueOf(rule.limit()),
                requestId
        );

        if (result == null || result.size() < 3) {
            log.error("Unexpected Lua script response for key {}", redisKey);
            // Fail open — don't block requests if Redis misbehaves
            return RateLimitResult.allowed(0);
        }

        boolean allowed      = result.get(0) == 1L;
        long    remaining    = result.get(1);
        long    retryAfterMs = result.get(2);

        log.debug("RateLimit [{}] allowed={} remaining={} retryAfterMs={}",
                redisKey, allowed, remaining, retryAfterMs);

        return allowed
                ? RateLimitResult.allowed(remaining)
                : RateLimitResult.denied(retryAfterMs);
    }

    private String buildKey(String identifier, RateLimitRule rule) {
        return String.format("rl:%s:%s", rule.name(), identifier);
    }
}
