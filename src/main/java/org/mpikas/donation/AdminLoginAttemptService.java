
package org.mpikas.donation;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
public class AdminLoginAttemptService {

    private static final int MAX_ATTEMPTS = 5;
    private static final long LOCKOUT_MINUTES = 15;

    private final ConcurrentMap<String, LoginAttempt> attempts =
            new ConcurrentHashMap<>();

    public boolean isBlocked(String username) {
        if (username == null || username.isBlank()) {
            return false;
        }

        LoginAttempt attempt = attempts.get(normalize(username));

        if (attempt == null) {
            return false;
        }

        if (attempt.lockedUntil() != null) {
            if (Instant.now().isBefore(attempt.lockedUntil())) {
                return true;
            }

            attempts.remove(normalize(username), attempt);
        }

        return false;
    }

    public void loginFailed(String username) {
        if (username == null || username.isBlank()) {
            return;
        }

        String key = normalize(username);
        Instant now = Instant.now();

        attempts.compute(key, (ignored, current) -> {
            if (current != null
                    && current.lockedUntil() != null
                    && now.isBefore(current.lockedUntil())) {
                return current;
            }

            int count = current == null ? 1 : current.count() + 1;

            Instant lockedUntil = count >= MAX_ATTEMPTS
                    ? now.plusSeconds(LOCKOUT_MINUTES * 60)
                    : null;

            return new LoginAttempt(count, lockedUntil);
        });
    }

    public void loginSucceeded(String username) {
        if (username != null && !username.isBlank()) {
            attempts.remove(normalize(username));
        }
    }
    public void clearAttempts(String username) {
        if (username != null && !username.isBlank()) {
            attempts.remove(normalize(username));
        }
    }

    private String normalize(String username) {
        return username.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private record LoginAttempt(int count, Instant lockedUntil) {
    }
}
