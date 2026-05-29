package io.projects.ratelimiter.filter;

import io.projects.ratelimiter.core.RateLimitResult;
import io.projects.ratelimiter.core.RateLimitRule;
import io.projects.ratelimiter.core.SlidingWindowRateLimiter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;

/**
 * Servlet filter that applies per-IP sliding-window rate limiting to every
 * request hitting /api/** endpoints.
 *
 * Standard response headers follow the IETF draft-ietf-httpapi-ratelimit-headers spec:
 *   RateLimit-Limit, RateLimit-Remaining, RateLimit-Reset
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    // 60 requests per minute per IP — adjust via application.yml in production
    private static final RateLimitRule DEFAULT_RULE =
            RateLimitRule.of("global", 60, Duration.ofMinutes(1));

    private final SlidingWindowRateLimiter limiter;

    public RateLimitFilter(SlidingWindowRateLimiter limiter) {
        this.limiter = limiter;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // Only rate-limit /api/** — let actuator and other paths through
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain)
            throws ServletException, IOException {

        String clientIp = resolveClientIp(request);
        RateLimitResult result = limiter.check(clientIp, DEFAULT_RULE);

        // Always set informational headers
        response.setHeader("RateLimit-Limit",     String.valueOf(DEFAULT_RULE.limit()));
        response.setHeader("RateLimit-Remaining", String.valueOf(result.remaining()));

        if (!result.allowed()) {
            long resetSec = (result.retryAfterMs() / 1000) + 1;
            response.setHeader("RateLimit-Reset",  String.valueOf(resetSec));
            response.setHeader("Retry-After",      String.valueOf(resetSec));
            response.setStatus(429);
            response.setContentType("application/json");
            response.getWriter().write(
                String.format("{\"error\":\"Too Many Requests\",\"retryAfterSeconds\":%d}", resetSec)
            );
            return;
        }

        chain.doFilter(request, response);
    }

    private String resolveClientIp(HttpServletRequest request) {
        // Respect X-Forwarded-For when behind a load balancer / API Gateway
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
