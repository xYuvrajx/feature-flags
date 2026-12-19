package com.featureflags.server.ratelimit;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

// Caps every request (see DECISIONS.md): 20 a second per client IP with bursts of 40, and 100 a second
// for the whole server with bursts of 200, so one client can't use up the small VM.
// Logins have tighter limits of their own in LoginLimiter.
@Component
public class RateLimiter {

    static final int PER_CLIENT_PER_SECOND = 20;
    static final int PER_CLIENT_BURST = 40;
    static final int SERVER_PER_SECOND = 100;
    static final int SERVER_BURST = 200;
    private static final long FORGET_AFTER_NANOS = Duration.ofMinutes(1).toNanos();
    private static final int CLEAN_UP_ABOVE = 10_000;

    private final LongSupplier nanoTime;
    private final TokenBucket server;
    private final Map<String, TokenBucket> clients = new ConcurrentHashMap<>();

    public RateLimiter() {
        this(System::nanoTime);
    }

    RateLimiter(LongSupplier nanoTime) {
        this.nanoTime = nanoTime;
        this.server = new TokenBucket(SERVER_PER_SECOND, SERVER_BURST, nanoTime.getAsLong());
    }

    public void checkRequest(String clientIp) {
        long now = nanoTime.getAsLong();
        TokenBucket client = clients.computeIfAbsent(clientIp, ip -> new TokenBucket(PER_CLIENT_PER_SECOND, PER_CLIENT_BURST, now));
        if (!client.tryTake(now) || !server.tryTake(now)) {
            throw new TooManyRequestsException(Duration.ofSeconds(1), "Too many requests. Try again in a moment.");
        }

        // Every new IP adds a bucket, so forget the ones that have been quiet for a while
        if (clients.size() > CLEAN_UP_ABOVE) clients.values().removeIf(bucket -> bucket.idleNanos(now) > FORGET_AFTER_NANOS);
    }
}
