package io.projects.ratelimiter.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

/**
 * Demo endpoints to show the rate limiter in action.
 * All /api/** routes are automatically gated by RateLimitFilter.
 *
 * Try hammering GET /api/ping more than 60 times in a minute
 * to see a 429 with Retry-After headers.
 */
@RestController
@RequestMapping("/api")
public class DemoController {

    @GetMapping("/ping")
    public Map<String, Object> ping() {
        return Map.of(
            "message", "pong",
            "timestamp", Instant.now().toString()
        );
    }

    @GetMapping("/data")
    public Map<String, Object> data() {
        return Map.of(
            "items", new int[]{1, 2, 3, 4, 5},
            "count", 5
        );
    }
}
