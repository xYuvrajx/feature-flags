package com.featureflags.server.auth;

import com.featureflags.server.ratelimit.TooManyRequestsException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// 5 wrong passwords lock an email for 15 min; the whole server does 8 BCrypt checks a second at most
// per email, not per IP: dashboard logins all come from Vercel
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

    void checkLogin(String email) {
        Instant now = clock.instant();
        refuseIfLocked(email, now);
        checkServerBudget(now);
    }

    private void refuseIfLocked(String email, Instant now) {
        Failures failed = failures.get(email);
        if (failed != null && failed.count() >= MAX_FAILURES && !expired(failed, now)) {
            Duration wait = Duration.between(now, failed.since().plus(WINDOW));
            throw new TooManyRequestsException(wait, "Too many wrong passwords for this email. Try again in " + minutes(wait) + ".");
        }
    }

    void checkSignUp() {
        checkServerBudget(clock.instant());
    }

    // tries sent together all pass checkLogin, so the lock is checked again before they get an answer
    synchronized void loginFailed(String email) {
        Instant now = clock.instant();
        refuseIfLocked(email, now);
        failures.compute(email, (key, failed) -> failed == null || expired(failed, now)
                ? new Failures(1, now)
                : new Failures(failed.count() + 1, failed.since()));

        // unknown emails count too
        if (failures.size() > CLEAN_UP_ABOVE) failures.values().removeIf(failed -> expired(failed, now));
    }

    synchronized void loginSucceeded(String email) {
        refuseIfLocked(email, clock.instant());
        failures.remove(email);
    }

    private synchronized void checkServerBudget(Instant now) {
        long second = now.getEpochSecond();
        if (second != currentSecond) {
            currentSecond = second;
            checksThisSecond = 0;
        }
        if (++checksThisSecond > CHECKS_PER_SECOND) {
            throw new TooManyRequestsException(Duration.ofSeconds(1), "Too many attempts right now. Try again in a moment.");
        }
    }

    private static boolean expired(Failures failed, Instant now) {
        return !now.isBefore(failed.since().plus(WINDOW));
    }

    private static String minutes(Duration wait) {
        long minutes = Math.max(1, (wait.toSeconds() + 59) / 60);
        return minutes == 1 ? "1 minute" : minutes + " minutes";
    }
}
