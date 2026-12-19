package com.featureflags.server.auth;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Slows down password guessing. Kept in memory because there's one server (see DECISIONS.md):
// - per email: after 5 wrong passwords, that email can't log in until 15 minutes after the first one
// - for the whole server: at most 8 BCrypt checks a second. Each costs about 200 ms of CPU on the VM,
//   so a flood of logins or sign-ups would otherwise starve every other request
// Not per IP: dashboard logins all reach the server from Vercel's machines.
@Component
public class LoginLimiter {

    static final int MAX_FAILURES = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);
    static final int CHECKS_PER_SECOND = 8;
    private static final int CLEAN_UP_ABOVE = 1_000;

    private record Failures(int count, Instant since) { }

    private final Clock clock;
    private final Map<String, Failures> failures = new ConcurrentHashMap<>();
    private long currentSecond;
    private int checksThisSecond;

    public LoginLimiter() {
        this(Clock.systemUTC());
    }

    LoginLimiter(Clock clock) {
        this.clock = clock;
    }

    // Before a login's password check: 429 if this email failed too often or the server is busy
    void checkLogin(String email) {
        Instant now = clock.instant();
        Failures failed = failures.get(email);
        if (failed != null && failed.count() >= MAX_FAILURES && !expired(failed, now)) {
            Duration wait = Duration.between(now, failed.since().plus(WINDOW));
            throw new TooManyRequestsException(wait, "Too many wrong passwords for this email. Try again in " + minutes(wait) + ".");
        }
        checkServerBudget(now);
    }

    // Before hashing a new password at sign-up
    void checkSignUp() {
        checkServerBudget(clock.instant());
    }

    void loginFailed(String email) {
        Instant now = clock.instant();
        failures.compute(email, (key, failed) -> failed == null || expired(failed, now)
                ? new Failures(1, now)
                : new Failures(failed.count() + 1, failed.since()));

        // Unknown emails count too, so drop old entries before the map grows without limit
        if (failures.size() > CLEAN_UP_ABOVE) failures.values().removeIf(failed -> expired(failed, now));
    }

    void loginSucceeded(String email) {
        failures.remove(email);
    }

    private synchronized void checkServerBudget(Instant now) {
        long second = now.getEpochSecond();
        if (second != currentSecond) {
            currentSecond = second;
            checksThisSecond = 0;
        }
        if (++checksThisSecond > CHECKS_PER_SECOND) {
            throw new TooManyRequestsException(Duration.ofSeconds(1), "Too many logins right now. Try again in a moment.");
        }
    }

    private static boolean expired(Failures failed, Instant now) {
        return !now.isBefore(failed.since().plus(WINDOW));
    }

    private static String minutes(Duration wait) {
        long minutes = Math.max(1, (wait.toSeconds() + 59) / 60);
        return minutes == 1 ? "1 minute" : minutes + " minutes";
    }

    // 429 with a Retry-After header, so a client knows how long to wait
    static final class TooManyRequestsException extends ResponseStatusException {

        private final long retryAfterSeconds;

        TooManyRequestsException(Duration wait, String message) {
            super(HttpStatus.TOO_MANY_REQUESTS, message);
            this.retryAfterSeconds = Math.max(1, wait.toSeconds());
        }

        @Override
        public HttpHeaders getHeaders() {
            HttpHeaders headers = new HttpHeaders();
            headers.set(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
            return headers;
        }
    }
}
