package com.featureflags.server.ratelimit;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

// caps every request; logins have tighter limits of their own in LoginLimiter
@Component
public class RateLimiter {

    static final int PER_CLIENT_PER_SECOND = 20;
    static final int PER_CLIENT_BURST = 40;
    static final int SERVER_PER_SECOND = 100;
    static final int SERVER_BURST = 200;
    static final int DEMO_BURST = 30;
    private static final double DEMOS_PER_SECOND = 0.1;
    private static final long FORGET_AFTER_NANOS = Duration.ofMinutes(1).toNanos();
    static final int MAX_CLIENTS = 50_000;

    private final LongSupplier nanoTime;
    private final TokenBucket server;
    private final TokenBucket demos;
    private final Map<String, TokenBucket> clients = new ConcurrentHashMap<>();

    public RateLimiter() {
        this(System::nanoTime);
    }

    RateLimiter(LongSupplier nanoTime) {
        this.nanoTime = nanoTime;
        this.server = new TokenBucket(SERVER_PER_SECOND, SERVER_BURST, nanoTime.getAsLong());
        this.demos = new TokenBucket(DEMOS_PER_SECOND, DEMO_BURST, nanoTime.getAsLong());
    }

    // one limit for all visitors: their requests all come from Vercel
    public void checkDemo() {
        if (!demos.tryTake(nanoTime.getAsLong())) {
            throw new TooManyRequestsException(Duration.ofSeconds(10), "Many people are trying the demo. Try again in 10 seconds.");
        }
    }

    public void checkRequest(String clientIp) {
        long now = nanoTime.getAsLong();
        TokenBucket client = clients.size() < MAX_CLIENTS
                ? clients.computeIfAbsent(clientIp, ip -> new TokenBucket(PER_CLIENT_PER_SECOND, PER_CLIENT_BURST, now))
                : clients.get(clientIp);
        if (client == null || !client.tryTake(now) || !server.tryTake(now)) {
            throw new TooManyRequestsException(Duration.ofSeconds(1), "Too many requests. Try again in a moment.");
        }
    }

    @Scheduled(fixedRate = 1, timeUnit = TimeUnit.MINUTES)
    public void forgetIdleClients() {
        long now = nanoTime.getAsLong();
        clients.values().removeIf(bucket -> bucket.idleNanos(now) > FORGET_AFTER_NANOS);
    }
}
