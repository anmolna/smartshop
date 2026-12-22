package com.shopsmart.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** Simple brute-force guard: 5 failures locks an email for 15 minutes. Use Redis if you run several instances. */
@Component
public class LoginAttempts {
    private static final int MAX = 5;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private record Entry(int count, Instant since) {}

    private final Map<String, Entry> failures = new ConcurrentHashMap<>();

    public boolean isLocked(String email) {
        Entry e = failures.get(email);
        if (e == null) return false;
        if (e.since().plus(WINDOW).isBefore(Instant.now())) {
            failures.remove(email);
            return false;
        }
        return e.count() >= MAX;
    }

    public void failed(String email) {
        failures.merge(email, new Entry(1, Instant.now()), (old, n) -> new Entry(old.count() + 1, old.since()));
    }

    public void succeeded(String email) {
        failures.remove(email);
    }
}
