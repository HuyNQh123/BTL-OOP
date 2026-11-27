package com.smartenvelope.service;

import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class LoginAttemptService {
    private static final long WINDOW_SECONDS = 60;
    private static final int MAX_FAILURES = 10;
    private final ConcurrentHashMap<String, Window> failures = new ConcurrentHashMap<>();

    public boolean isBlocked(String key) {
        long now = Instant.now().getEpochSecond();
        Window window = failures.get(key);
        if (window == null) return false;
        if (now - window.startedAt >= WINDOW_SECONDS) { failures.remove(key, window); return false; }
        return window.count >= MAX_FAILURES;
    }

    public void failed(String key) {
        long now = Instant.now().getEpochSecond();
        failures.compute(key, (ip, old) -> old == null || now - old.startedAt >= WINDOW_SECONDS
                ? new Window(now, 1) : new Window(old.startedAt, old.count + 1));
        if (failures.size() > 10_000) failures.entrySet().removeIf(e -> now - e.getValue().startedAt >= WINDOW_SECONDS);
    }

    public void succeeded(String key) { failures.remove(key); }
    private record Window(long startedAt, int count) { }
}
