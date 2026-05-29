package io.projects.ratelimiter.api;

import io.projects.ratelimiter.core.RateLimitResult;
import io.projects.ratelimiter.core.RateLimitRule;
import io.projects.ratelimiter.core.SlidingWindowRateLimiter;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Map;

/**
 * Lets callers inspect their remaining quota for any custom key + rule.
 * Useful for dashboards and debugging.
 *
 * Example: GET /status?key=user-123&limit=10&windowSeconds=60
 */
@RestController
@RequestMapping("/status")
public class RateLimitStatusController {

    private final SlidingWindowRateLimiter limiter;

    public RateLimitStatusController(SlidingWindowRateLimiter limiter) {
        this.limiter = limiter;
    }

    @GetMapping
    public Map<String, Object> status(
            @RequestParam String key,
            @RequestParam(defaultValue = "60") int limit,
            @RequestParam(defaultValue = "60") int windowSeconds) {

        RateLimitRule rule = RateLimitRule.of("custom", limit, Duration.ofSeconds(windowSeconds));
        RateLimitResult result = limiter.check(key, rule);

        return Map.of(
            "key",           key,
            "limit",         limit,
            "windowSeconds", windowSeconds,
            "allowed",       result.allowed(),
            "remaining",     result.remaining(),
            "retryAfterMs",  result.retryAfterMs()
        );
    }
}
