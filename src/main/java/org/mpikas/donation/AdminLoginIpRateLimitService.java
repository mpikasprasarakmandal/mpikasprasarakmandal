
package org.mpikas.donation;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
public class AdminLoginIpRateLimitService {

    private static final int MAX_FAILED_ATTEMPTS = 10;
    private static final int WINDOW_MINUTES = 15;
    private static final int BLOCK_MINUTES = 15;

    private final ConcurrentMap<String, IpAttempt> attempts =
            new ConcurrentHashMap<>();

    public boolean isBlocked(String ipAddress) {
        if (ipAddress == null || ipAddress.isBlank()) {
            return true;
        }

        IpAttempt attempt = attempts.get(ipAddress);
        if (attempt == null) {
            return false;
        }

        Instant now = Instant.now();

        if (attempt.blockedUntil() != null) {
            if (now.isBefore(attempt.blockedUntil())) {
                return true;
            }

            attempts.remove(ipAddress, attempt);
            return false;
        }

        if (!now.isBefore(attempt.windowStartedAt()
                .plusSeconds(WINDOW_MINUTES * 60L))) {
            attempts.remove(ipAddress, attempt);
        }

        return false;
    }

    public void loginFailed(String ipAddress) {
        if (ipAddress == null || ipAddress.isBlank()) {
            return;
        }

        Instant now = Instant.now();

        attempts.compute(ipAddress, (key, current) -> {
            if (current == null
                    || (!now.isBefore(current.windowStartedAt()
                    .plusSeconds(WINDOW_MINUTES * 60L))
                    && current.blockedUntil() == null)) {
                return new IpAttempt(now, 1, null);
            }

            if (current.blockedUntil() != null
                    && now.isBefore(current.blockedUntil())) {
                return current;
            }

            int count = current.count() + 1;

            Instant blockedUntil = count >= MAX_FAILED_ATTEMPTS
                    ? now.plusSeconds(BLOCK_MINUTES * 60L)
                    : null;

            return new IpAttempt(
                    current.windowStartedAt(),
                    count,
                    blockedUntil
            );
        });
    }

    public void loginSucceeded(String ipAddress) {
        if (ipAddress != null && !ipAddress.isBlank()) {
            attempts.remove(ipAddress);
        }
    }

    @Scheduled(fixedDelay = 300000)
    public void cleanExpiredEntries() {
        Instant now = Instant.now();

        attempts.entrySet().removeIf(entry -> {
            IpAttempt attempt = entry.getValue();

            if (attempt.blockedUntil() != null) {
                return !now.isBefore(attempt.blockedUntil());
            }

            return !now.isBefore(attempt.windowStartedAt()
                    .plusSeconds(WINDOW_MINUTES * 60L));
        });
    }

    private record IpAttempt(
            Instant windowStartedAt,
            int count,
            Instant blockedUntil) {
    }
}
