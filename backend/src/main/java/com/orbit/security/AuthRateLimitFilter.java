package com.orbit.security;

import com.orbit.exception.TooManyRequestsException;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.beans.factory.annotation.*;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;
import java.io.IOException;
import java.time.Instant;
import java.util.*;

/** Single-instance beta limiter. Uses socket peer only, never untrusted forwarded headers. */
@Component @Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class AuthRateLimitFilter extends OncePerRequestFilter {
    private record Window(long expires, int count) {}
    private final Map<String, Window> windows = new HashMap<>();
    private final HandlerExceptionResolver errors;
    private final boolean enabled;
    public AuthRateLimitFilter(@Qualifier("handlerExceptionResolver") HandlerExceptionResolver errors,
                              @Value("${orbit.auth.rate-limit-enabled:true}") boolean enabled) {
        this.errors = errors; this.enabled = enabled;
    }
    private synchronized boolean allow(String key, int limit) {
        long now = Instant.now().getEpochSecond();
        windows.values().removeIf(window -> window.expires() <= now);
        if (!windows.containsKey(key) && windows.size() >= 10000) return false;
        var previous = windows.getOrDefault(key, new Window(now + 900, 0));
        if (previous.count() >= limit) return false;
        windows.put(key, new Window(previous.expires(), previous.count() + 1));
        return true;
    }
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        int limit = switch (path) {
            case "/api/v1/auth/login" -> 60;
            case "/api/v1/auth/register" -> 20;
            case "/api/v1/auth/refresh" -> 180;
            case "/api/v1/auth/change-password", "/api/v1/auth/forgot-password", "/api/v1/auth/reset-password", "/api/v1/auth/me/delete-code" -> 10;
            default -> 0;
        };
        if (enabled && limit > 0 && "POST".equals(request.getMethod())
                && !allow(path + "|" + request.getRemoteAddr(), limit)) {
            response.setHeader("Retry-After", "900");
            errors.resolveException(request, response, null, new TooManyRequestsException());
            return;
        }
        chain.doFilter(request, response);
    }
}
