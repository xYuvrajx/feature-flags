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
    void blocksAnEmailAfterFiveWrongPasswords() {
        failLogins("bob@example.com", 5);

        assertThatThrownBy(() -> limiter.checkLogin("bob@example.com"))
                .isInstanceOfSatisfying(TooManyRequestsException.class, ex -> {
                    assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                    // the first failure was 5 seconds ago, so 895 seconds of the 15 minutes are left
                    assertThat(ex.getBody().getDetail()).contains("Try again in 15 minutes");
                    assertThat(ex.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("895");
                });
    }

    @Test
    void otherEmailsStillLogIn() {
        failLogins("bob@example.com", 5);

        assertThatCode(() -> limiter.checkLogin("alice@example.com")).doesNotThrowAnyException();
    }

    @Test
    void allowsTheEmailAgainWhenTheWindowEnds() {
        failLogins("bob@example.com", 5);
        clock.advance(LoginLimiter.WINDOW);

        assertThatCode(() -> limiter.checkLogin("bob@example.com")).doesNotThrowAnyException();
    }

    @Test
    void aSuccessfulLoginClearsTheCount() {
        failLogins("bob@example.com", 4);
        limiter.loginSucceeded("bob@example.com");
        failLogins("bob@example.com", 4);

        assertThatCode(() -> limiter.checkLogin("bob@example.com")).doesNotThrowAnyException();
    }

    @Test
    void capsPasswordChecksPerSecondForTheWholeServer() {
        for (int i = 0; i < LoginLimiter.CHECKS_PER_SECOND; i++) limiter.checkSignUp();

        assertThatThrownBy(limiter::checkSignUp).isInstanceOf(TooManyRequestsException.class);
        assertThatThrownBy(() -> limiter.checkLogin("bob@example.com")).isInstanceOf(TooManyRequestsException.class);

        clock.advance(Duration.ofSeconds(1));
        assertThatCode(limiter::checkSignUp).doesNotThrowAnyException();
    }

    // Each attempt in its own second, so the server-wide cap doesn't get in the way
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
