package com.featureflags.server.common;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.InetAddress;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

// Caps every request before anything else runs (see DECISIONS.md): 20 a second per client with bursts of 40,
// and 100 a second for the whole server with bursts of 200, so one client can't use up the small VM.
// Over either limit the answer is 429. Logins have tighter limits of their own in LoginLimiter.
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RateLimitFilter extends OncePerRequestFilter {

    static final int PER_CLIENT_PER_SECOND = 20;
    static final int PER_CLIENT_BURST = 40;
    static final int SERVER_PER_SECOND = 100;
    static final int SERVER_BURST = 200;
    private static final long FORGET_AFTER_NANOS = Duration.ofMinutes(1).toNanos();
    private static final int CLEAN_UP_ABOVE = 10_000;
    private static final String TOO_MANY = """
            {"type":"about:blank","title":"Too Many Requests","status":429,"detail":"Too many requests. Try again in a moment."}""";

    private final LongSupplier nanoTime;
    private final TokenBucket server;
    private final Map<String, TokenBucket> clients = new ConcurrentHashMap<>();

    public RateLimitFilter() {
        this(System::nanoTime);
    }

    RateLimitFilter(LongSupplier nanoTime) {
        this.nanoTime = nanoTime;
        this.server = new TokenBucket(SERVER_PER_SECOND, SERVER_BURST, nanoTime.getAsLong());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        long now = nanoTime.getAsLong();
        TokenBucket client = clients.computeIfAbsent(clientIp(request), ip -> new TokenBucket(PER_CLIENT_PER_SECOND, PER_CLIENT_BURST, now));
        if (!client.tryTake(now) || !server.tryTake(now)) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader(HttpHeaders.RETRY_AFTER, "1");
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            response.getWriter().write(TOO_MANY);
            return;
        }

        // Every new IP adds a bucket, so forget the ones that have been quiet for a while
        if (clients.size() > CLEAN_UP_ABOVE) clients.values().removeIf(bucket -> bucket.idleNanos(now) > FORGET_AFTER_NANOS);
        chain.doFilter(request, response);
    }

    // Behind Caddy every request comes from 127.0.0.1, and Caddy puts the real client in X-Forwarded-For.
    // Caddy writes that header itself instead of passing on one the client sent, so it can't be faked.
    // Requests that didn't come through Caddy are keyed by their own address, whatever header they send.
    static String clientIp(HttpServletRequest request) {
        String remote = request.getRemoteAddr();
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded == null || forwarded.isBlank() || !isLoopback(remote)) return remote;

        String[] hops = forwarded.split(",");
        return hops[hops.length - 1].trim();
    }

    private static boolean isLoopback(String address) {
        try {
            return InetAddress.ofLiteral(address).isLoopbackAddress();
        } catch (IllegalArgumentException notAnIp) {
            return false;
        }
    }
}
