package com.featureflags.server.auth;

import com.featureflags.server.ratelimit.TooManyRequestsException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoginLimiterTest {

    private final TestClock clock = new TestClock();
    private final LoginLimiter limiter = new LoginLimiter(clock);

    @Test
    void lockedAfterFiveFailures() {
        failLogins("bob@example.com", 5);

        assertThatThrownBy(() -> limiter.checkLogin("bob@example.com"))
                .isInstanceOfSatisfying(TooManyRequestsException.class, ex -> {
                    assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                    // 5 seconds after the first failure: 895 of the 900 seconds are left
                    assertThat(ex.getBody().getDetail()).contains("Try again in 15 minutes");
                    assertThat(ex.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("895");
                });
    }

    @Test
    void otherEmailsUnaffected() {
        failLogins("bob@example.com", 5);

        assertThatCode(() -> limiter.checkLogin("alice@example.com")).doesNotThrowAnyException();
    }

    @Test
    void unlockedWhenWindowEnds() {
        failLogins("bob@example.com", 5);
        clock.advance(LoginLimiter.WINDOW);

        assertThatCode(() -> limiter.checkLogin("bob@example.com")).doesNotThrowAnyException();
    }

    @Test
    void successClearsCount() {
        failLogins("bob@example.com", 4);
        limiter.loginSucceeded("bob@example.com");
        failLogins("bob@example.com", 4);

        assertThatCode(() -> limiter.checkLogin("bob@example.com")).doesNotThrowAnyException();
    }

    @Test
    void parallelTriesStopAtFive() {
        for (int i = 0; i < 7; i++) limiter.checkLogin("bob@example.com");
        for (int i = 0; i < LoginLimiter.MAX_FAILURES; i++) limiter.loginFailed("bob@example.com");

        assertThatThrownBy(() -> limiter.loginFailed("bob@example.com")).isInstanceOf(TooManyRequestsException.class);
        assertThatThrownBy(() -> limiter.loginSucceeded("bob@example.com")).isInstanceOf(TooManyRequestsException.class);
    }

    @Test
    void serverWideCheckCap() {
        for (int i = 0; i < LoginLimiter.CHECKS_PER_SECOND; i++) limiter.checkSignUp();

        assertThatThrownBy(limiter::checkSignUp).isInstanceOf(TooManyRequestsException.class);
        assertThatThrownBy(() -> limiter.checkLogin("bob@example.com")).isInstanceOf(TooManyRequestsException.class);

        clock.advance(Duration.ofSeconds(1));
        assertThatCode(limiter::checkSignUp).doesNotThrowAnyException();
    }

    // one attempt a second, clear of the server-wide cap
    private void failLogins(String email, int times) {
        for (int i = 0; i < times; i++) {
            limiter.checkLogin(email);
            limiter.loginFailed(email);
            clock.advance(Duration.ofSeconds(1));
        }
    }

    private static final class TestClock extends Clock {

        private Instant now = Instant.parse("2026-12-20T10:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
