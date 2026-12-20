package com.medipulse.config;

import com.medipulse.store.RateLimiterStore;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimiterStore rateLimiterStore;
    private final int requestsPerMinute;

    public RateLimitFilter(RateLimiterStore rateLimiterStore,
                           @Value("${medipulse.rate-limit.requests-per-minute:60}") int requestsPerMinute) {
        this.rateLimiterStore = rateLimiterStore;
        this.requestsPerMinute = requestsPerMinute;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !path.startsWith("/api/v1/") || path.equals("/api/v1/auth/login");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String subject = (auth != null && auth.isAuthenticated()) ? auth.getName() : request.getRemoteAddr();
        if (!rateLimiterStore.allowRequest(subject, requestsPerMinute, Duration.ofMinutes(1))) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader("Retry-After", "60");
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write("{\"error\":\"Rate limit exceeded\",\"retryAfterSeconds\":60}");
            return;
        }
        filterChain.doFilter(request, response);
    }
}
