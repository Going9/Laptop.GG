package going9.laptopgg.insight;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class EventRateLimiter {
    public static final int LIMIT_PER_MINUTE = 30;
    private static final long WINDOW_MILLIS = 60_000L;

    private final Clock clock;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final AtomicLong calls = new AtomicLong();

    public EventRateLimiter() {
        this(Clock.systemUTC());
    }

    public EventRateLimiter(Clock clock) {
        this.clock = Objects.requireNonNull(clock);
    }

    public boolean tryAcquire(String clientKey) {
        if (clientKey == null || clientKey.isBlank()) {
            return false;
        }
        long windowId = Math.floorDiv(clock.millis(), WINDOW_MILLIS);
        AtomicBoolean allowed = new AtomicBoolean(false);
        windows.compute(clientKey, (key, current) -> {
            if (current == null || current.windowId != windowId) {
                allowed.set(true);
                return new Window(windowId, 1);
            }
            if (current.count < LIMIT_PER_MINUTE) {
                allowed.set(true);
                current.count++;
                return current;
            }
            return current;
        });
        if ((calls.incrementAndGet() & 1023L) == 0) {
            windows.entrySet().removeIf(entry -> entry.getValue().windowId < windowId - 1);
        }
        return allowed.get();
    }

    private static final class Window {
        private final long windowId;
        private int count;

        private Window(long windowId, int count) {
            this.windowId = windowId;
            this.count = count;
        }
    }
}
