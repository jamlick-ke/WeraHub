package Util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class LoginRateLimiterTest {
    private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2024-01-01T00:00:00Z"));

    private LoginRateLimiter newLimiter() {
        return new LoginRateLimiter(3, Duration.ofMinutes(15), now::get);
    }

    @Test
    void countsDownRemainingAttemptsThenLocks() {
        LoginRateLimiter limiter = newLimiter();

        assertEquals(2, limiter.recordFailure("user@example.com"));
        assertEquals(1, limiter.recordFailure("user@example.com"));
        assertEquals(0, limiter.recordFailure("user@example.com"));
        assertTrue(limiter.isLocked("user@example.com"));
    }

    @Test
    void keysAreCaseAndWhitespaceInsensitive() {
        LoginRateLimiter limiter = newLimiter();

        limiter.recordFailure("User@Example.com");
        limiter.recordFailure(" user@example.com ");
        assertEquals(0, limiter.recordFailure("USER@EXAMPLE.COM"));
        assertTrue(limiter.isLocked("user@example.com"));
    }

    @Test
    void lockExpiresAfterWindow() {
        LoginRateLimiter limiter = newLimiter();
        for (int i = 0; i < 3; i++) {
            limiter.recordFailure("user@example.com");
        }
        assertTrue(limiter.isLocked("user@example.com"));

        now.set(now.get().plus(Duration.ofMinutes(16)));
        assertFalse(limiter.isLocked("user@example.com"));
        // After the window the counter restarts from scratch.
        assertEquals(2, limiter.recordFailure("user@example.com"));
    }

    @Test
    void resetClearsState() {
        LoginRateLimiter limiter = newLimiter();
        limiter.recordFailure("user@example.com");
        limiter.recordFailure("user@example.com");

        limiter.reset("user@example.com");

        assertFalse(limiter.isLocked("user@example.com"));
        assertEquals(2, limiter.recordFailure("user@example.com"));
    }
}
