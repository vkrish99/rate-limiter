package io.projects.ratelimiter;

import com.redis.testcontainers.RedisContainer;
import io.projects.ratelimiter.core.RateLimitResult;
import io.projects.ratelimiter.core.RateLimitRule;
import io.projects.ratelimiter.core.SlidingWindowRateLimiter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
class SlidingWindowRateLimiterTest {

    @Container
    static RedisContainer redis = new RedisContainer("redis:7-alpine");

    @DynamicPropertySource
    static void redisProps(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
    }

    @Autowired
    SlidingWindowRateLimiter limiter;

    @Test
    void allowsRequestsUpToLimit() {
        RateLimitRule rule = RateLimitRule.of("test-allow", 5, Duration.ofMinutes(1));

        for (int i = 0; i < 5; i++) {
            RateLimitResult result = limiter.check("user-1", rule);
            assertThat(result.allowed()).isTrue();
            assertThat(result.remaining()).isEqualTo(4 - i);
        }
    }

    @Test
    void blocksRequestsOverLimit() {
        RateLimitRule rule = RateLimitRule.of("test-block", 3, Duration.ofMinutes(1));

        limiter.check("user-2", rule);
        limiter.check("user-2", rule);
        limiter.check("user-2", rule);

        RateLimitResult denied = limiter.check("user-2", rule);
        assertThat(denied.allowed()).isFalse();
        assertThat(denied.remaining()).isZero();
        assertThat(denied.retryAfterMs()).isPositive();
    }

    @Test
    void differentIdentifiersAreIndependent() {
        RateLimitRule rule = RateLimitRule.of("test-isolation", 2, Duration.ofMinutes(1));

        limiter.check("ip-A", rule);
        limiter.check("ip-A", rule);
        // ip-A is now at limit

        // ip-B should still be allowed
        RateLimitResult result = limiter.check("ip-B", rule);
        assertThat(result.allowed()).isTrue();
    }

    @Test
    void remainingDecrementsCorrectly() {
        RateLimitRule rule = RateLimitRule.of("test-remaining", 10, Duration.ofMinutes(1));

        RateLimitResult first = limiter.check("user-3", rule);
        assertThat(first.remaining()).isEqualTo(9);

        RateLimitResult second = limiter.check("user-3", rule);
        assertThat(second.remaining()).isEqualTo(8);
    }
}
