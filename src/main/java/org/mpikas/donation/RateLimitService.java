
package org.mpikas.donation;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
public class RateLimitService {

    private final ConcurrentMap<String, RequestWindow> requests =
            new ConcurrentHashMap<>();

    public boolean isAllowed(
            String key, int maxRequests, int windowMinutes) {

        if (key == null || key.isBlank()
                || maxRequests < 1 || windowMinutes < 1) {
            return false;
        }

        Instant now = Instant.now();
        Instant cutoff = now.minusSeconds(windowMinutes * 60L);

        RequestWindow window = requests.compute(key, (ignored, current) -> {
            if (current == null
                    || !current.startedAt().isAfter(cutoff)) {
                return new RequestWindow(now, 1);
            }

            if (current.count() >= maxRequests) {
                return current;
            }

            return new RequestWindow(
                    current.startedAt(), current.count() + 1);
        });

        return window.count() <= maxRequests;
    }

    @Scheduled(fixedDelay = 300000)
    public void cleanExpiredEntries() {
        Instant cutoff = Instant.now().minusSeconds(15 * 60L);

        requests.entrySet().removeIf(entry ->
                !entry.getValue().startedAt().isAfter(cutoff));
    }

    private record RequestWindow(Instant startedAt, int count) {
    }
}
