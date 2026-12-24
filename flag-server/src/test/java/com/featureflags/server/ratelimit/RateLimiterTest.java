package com.featureflags.server.ratelimit;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;

class RateLimiterTest {

    private long now = 1_000_000_000L;
    private final RateLimiter limiter = new RateLimiter(() -> now);

    @Test
    void burstThenRefused() {
        for (int i = 0; i < RateLimiter.PER_CLIENT_BURST; i++) limiter.checkRequest("203.0.113.7");

        assertThatThrownBy(() -> limiter.checkRequest("203.0.113.7"))
                .isInstanceOfSatisfying(TooManyRequestsException.class, ex -> {
                    assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                    assertThat(ex.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("1");
                    assertThat(ex.getBody().getDetail()).contains("Too many requests");
                });
    }

    @Test
    void steadyRefill() {
        for (int i = 0; i < RateLimiter.PER_CLIENT_BURST; i++) limiter.checkRequest("203.0.113.7");
        now += Duration.ofSeconds(1).toNanos();

        for (int i = 0; i < RateLimiter.PER_CLIENT_PER_SECOND; i++) limiter.checkRequest("203.0.113.7");
        assertThatThrownBy(() -> limiter.checkRequest("203.0.113.7")).isInstanceOf(TooManyRequestsException.class);
    }

    @Test
    void clientsIndependent() {
        for (int i = 0; i < RateLimiter.PER_CLIENT_BURST; i++) limiter.checkRequest("203.0.113.7");

        assertThatCode(() -> limiter.checkRequest("198.51.100.4")).doesNotThrowAnyException();
    }

    @Test
    void serverCap() {
        for (int i = 0; i < RateLimiter.SERVER_BURST; i++) limiter.checkRequest("10.0." + (i / 250) + "." + (i % 250));

        assertThatThrownBy(() -> limiter.checkRequest("198.51.100.4")).isInstanceOf(TooManyRequestsException.class);
    }

    @Test
    void bucketsCapped() {
        for (int i = 0; i < RateLimiter.MAX_CLIENTS; i++) {
            now += Duration.ofMillis(10).toNanos();
            limiter.checkRequest("client-" + i);
        }
        now += Duration.ofSeconds(50).toNanos();

        assertThatThrownBy(() -> limiter.checkRequest("198.51.100.4")).isInstanceOf(TooManyRequestsException.class);
        limiter.forgetIdleClients();
        assertThatCode(() -> limiter.checkRequest("198.51.100.4")).doesNotThrowAnyException();
    }

    @Test
    void demoCap() {
        for (int i = 0; i < RateLimiter.DEMO_BURST; i++) limiter.checkDemo();
        assertThatThrownBy(limiter::checkDemo).isInstanceOf(TooManyRequestsException.class);

        now += Duration.ofSeconds(10).toNanos();
        assertThatCode(limiter::checkDemo).doesNotThrowAnyException();
    }
}
