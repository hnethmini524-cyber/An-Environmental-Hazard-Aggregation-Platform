package com.openhazard.app.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import org.springframework.beans.factory.annotation.Value;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.util.List;

import java.io.IOException;
import java.time.Duration;

@Component
@RequiredArgsConstructor
@Slf4j
public class RateLimitFilter extends OncePerRequestFilter {

    private static final int GENERAL_LIMIT_PER_MINUTE = 30;
    private static final int EXPLORE_LIMIT_PER_MINUTE = 10;
    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final StringRedisTemplate redisTemplate;
    
    @Value("${app.rate-limit.trusted-proxies:}")
    private String trustedProxyConfig;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        String method = request.getMethod();
        return "OPTIONS".equalsIgnoreCase(method)
                || !path.startsWith("/api/")
                || path.endsWith("/alerts/stream");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String path = request.getRequestURI();
        boolean isExplore = path.contains("/locations/explore");
        int limit = isExplore ? EXPLORE_LIMIT_PER_MINUTE : GENERAL_LIMIT_PER_MINUTE;
        String bucket = isExplore ? "explore" : "general";

        String clientIp = extractClientIp(request);
        String key = "ratelimit:" + bucket + ":" + clientIp;

        try {
        	Long count = redisTemplate.execute(
        	        INCREMENT_WITH_EXPIRY,
        	        List.of(key),
        	        String.valueOf(WINDOW.toSeconds())
        	);

        	if (count != null && count > limit) {

        	    Long ttlSeconds = redisTemplate.getExpire(key);

        	    long retryAfter = (ttlSeconds != null && ttlSeconds > 0)
        	            ? ttlSeconds
        	            : WINDOW.toSeconds();

        	    log.warn(
        	            "Rate limit exceeded for IP: {} on bucket: {} ({}/{})",
        	            clientIp,
        	            bucket,
        	            count,
        	            limit
        	    );

        	    response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        	    response.setHeader("Retry-After", String.valueOf(retryAfter));
        	    response.setContentType(MediaType.APPLICATION_JSON_VALUE);

        	    response.getWriter().write("""
        	            {"status":429,"error":"Too Many Requests","message":"Too many requests. Please wait %d seconds before trying again."}
        	            """.formatted(retryAfter));

        	    return;
            }
        } catch (Exception ex) {
            // Fail open: do not block legitimate users if Redis is temporarily unavailable
            log.warn("Rate limiter skipped due to Redis error: {}", ex.getMessage());
        }

        filterChain.doFilter(request, response);
    }

    private String extractClientIp(HttpServletRequest request) {
        String remoteAddress = request.getRemoteAddr();

        Set<String> trustedProxies = Arrays.stream(trustedProxyConfig.split(","))
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .collect(Collectors.toSet());

        // Never trust forwarding headers from an unknown remote address.
        if (!trustedProxies.contains(remoteAddress)) {
            return remoteAddress;
        }

        String forwardedFor = request.getHeader("X-Forwarded-For");

        if (forwardedFor == null || forwardedFor.isBlank()) {
            return remoteAddress;
        }

        // The trusted ingress proxy must overwrite the incoming header,
        // rather than append to a client-supplied X-Forwarded-For value.
        String clientIp = forwardedFor.split(",")[0].trim();

        return isValidIpAddress(clientIp) ? clientIp : remoteAddress;
    }

    private boolean isValidIpAddress(String ip) {
        if (ip == null || ip.isBlank() || ip.length() > 45) {
            return false;
        }

        // Accept numeric IPv4/IPv6 representations only; do not resolve hostnames.
        return ip.matches("[0-9a-fA-F:.]+")
                && (ip.contains(".") || ip.contains(":"));
    }
    
    private static final DefaultRedisScript<Long> INCREMENT_WITH_EXPIRY =
            new DefaultRedisScript<>(
                    """
                    local count = redis.call('INCR', KEYS[1])

                    local ttl = redis.call('TTL', KEYS[1])

                    if count == 1 or ttl < 0 then
                        redis.call('EXPIRE', KEYS[1], ARGV[1])
                    end

                    return count
                    """,
                    Long.class
            );
}