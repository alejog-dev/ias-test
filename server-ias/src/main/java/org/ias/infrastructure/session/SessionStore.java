package org.ias.infrastructure.session;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.ias.infrastructure.config.SessionProperties;
import org.springframework.stereotype.Component;

// Simulates the bank's authentication component: idle sessions expire and every valid request renews them.
@Component
public class SessionStore {

    private static final int PURGE_THRESHOLD = 1000;

    private final Clock clock;
    private final Duration timeout;
    private final ConcurrentHashMap<String, Instant> lastActivity = new ConcurrentHashMap<>();

    public SessionStore(Clock clock, SessionProperties properties) {
        this.clock = clock;
        this.timeout = properties.timeout();
    }

    public String create() {
        if (lastActivity.size() > PURGE_THRESHOLD) {
            Instant now = clock.instant();
            lastActivity.values().removeIf(last -> isExpired(last, now));
        }
        String id = UUID.randomUUID().toString();
        lastActivity.put(id, clock.instant());
        return id;
    }

    // Returns true and renews the session when it is still valid; removes it otherwise.
    public boolean touch(String id) {
        Instant now = clock.instant();
        boolean[] valid = {false};
        lastActivity.computeIfPresent(id, (key, last) -> {
            if (isExpired(last, now)) {
                return null;
            }
            valid[0] = true;
            return now;
        });
        return valid[0];
    }

    private boolean isExpired(Instant last, Instant now) {
        return Duration.between(last, now).compareTo(timeout) > 0;
    }
}
