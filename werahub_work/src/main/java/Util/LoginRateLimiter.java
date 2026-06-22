package Util;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Best-effort, in-memory brute-force guard for the login endpoint.
 *
 * <p>It counts consecutive failed attempts per key (the normalised email) and temporarily locks the
 * key once {@code maxAttempts} is reached. The state lives only in the JVM heap, so it resets on
 * redeploy and is not shared across a cluster &mdash; it is a lightweight mitigation, not a
 * replacement for a durable, distributed rate limiter. It exists primarily so the lockout messaging
 * already present in {@code login.html} reflects real behaviour.
 *
 * <p>The class is thread-safe and the clock is injectable so the locking window can be unit tested
 * without sleeping.
 */
public final class LoginRateLimiter {
    private static final int DEFAULT_MAX_ATTEMPTS = 5;
    private static final Duration DEFAULT_LOCK_DURATION = Duration.ofMinutes(15);

    /**
     * Shared instance used by the servlet layer. Declared after the default constants above so the
     * non-compile-time-constant {@link Duration} is initialised before this field is constructed.
     */
    public static final LoginRateLimiter SHARED = new LoginRateLimiter();

    private final int maxAttempts;
    private final Duration lockDuration;
    private final Supplier<Instant> clock;
    private final Map<String, Counter> counters = new ConcurrentHashMap<>();

    public LoginRateLimiter() {
        this(DEFAULT_MAX_ATTEMPTS, DEFAULT_LOCK_DURATION, Instant::now);
    }

    LoginRateLimiter(int maxAttempts, Duration lockDuration, Supplier<Instant> clock) {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be positive");
        }
        this.maxAttempts = maxAttempts;
        this.lockDuration = lockDuration;
        this.clock = clock;
    }

    /** @return {@code true} if the key is currently locked out. */
    public boolean isLocked(String key) {
        Counter counter = counters.get(normalize(key));
        return counter != null && counter.isLocked(clock.get());
    }

    /**
     * Records a failed attempt for the key.
     *
     * @return the number of attempts remaining before the key is locked (0 once locked).
     */
    public int recordFailure(String key) {
        Counter counter = counters.computeIfAbsent(normalize(key), ignored -> new Counter());
        return counter.recordFailure(clock.get(), maxAttempts, lockDuration);
    }

    /** Clears all recorded state for the key, e.g. after a successful login or password reset. */
    public void reset(String key) {
        counters.remove(normalize(key));
    }

    private static String normalize(String key) {
        return key == null ? "" : key.trim().toLowerCase();
    }

    private static final class Counter {
        private int failures;
        private Instant lockedUntil;

        synchronized boolean isLocked(Instant now) {
            if (lockedUntil == null) {
                return false;
            }
            if (now.isBefore(lockedUntil)) {
                return true;
            }
            // Lock window elapsed: forget the previous burst of failures.
            failures = 0;
            lockedUntil = null;
            return false;
        }

        synchronized int recordFailure(Instant now, int maxAttempts, Duration lockDuration) {
            if (isLocked(now)) {
                return 0;
            }
            failures++;
            if (failures >= maxAttempts) {
                lockedUntil = now.plus(lockDuration);
                return 0;
            }
            return maxAttempts - failures;
        }
    }
}
