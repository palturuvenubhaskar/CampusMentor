package com.ccmms.identity;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * In-memory sliding-window limiter for sign-in attempts. Single deployable (D-15),
 * so no external store is needed; state resets on restart.
 */
@Service
public class LoginAttemptService {

    static final int MAX_FAILURES = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);

    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();

    public String key(String remoteAddress, String username) {
        String ip = remoteAddress == null || remoteAddress.isBlank() ? "unknown" : remoteAddress;
        String user = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        return ip + "|" + user;
    }

    public boolean isBlocked(String key) {
        Deque<Instant> attempts = failures.get(key);
        if (attempts == null) {
            return false;
        }
        Instant cutoff = Instant.now().minus(WINDOW);
        synchronized (attempts) {
            prune(attempts, cutoff);
            return attempts.size() >= MAX_FAILURES;
        }
    }

    public void onFailure(String key) {
        if (failures.size() > 10_000) {
            Instant cutoff = Instant.now().minus(WINDOW);
            failures.entrySet().removeIf(entry -> {
                Deque<Instant> q = entry.getValue();
                synchronized (q) {
                    prune(q, cutoff);
                    return q.isEmpty();
                }
            });
        }
        Deque<Instant> attempts = failures.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (attempts) {
            prune(attempts, Instant.now().minus(WINDOW));
            attempts.addLast(Instant.now());
        }
    }

    public void onSuccess(String key) {
        failures.remove(key);
    }

    private static void prune(Deque<Instant> attempts, Instant cutoff) {
        while (!attempts.isEmpty() && attempts.peekFirst().isBefore(cutoff)) {
            attempts.removeFirst();
        }
    }
}
