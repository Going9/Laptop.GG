package going9.laptopgg.ai;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

@Component
public class AiCallLimiter {
    private static final int CLIENT_LIMIT = 10;
    private static final Duration CLIENT_WINDOW = Duration.ofMinutes(10);
    private static final int GLOBAL_LIMIT = 30;
    private static final Duration GLOBAL_WINDOW = Duration.ofMinutes(1);

    private final Clock clock;
    private final Map<String, Deque<Long>> clients = new HashMap<>();
    private final Deque<Long> global = new ArrayDeque<>();

    public AiCallLimiter(Clock clock) {
        this.clock = clock;
    }

    public synchronized boolean tryAcquire(String clientKey) {
        long now = clock.millis();
        long clientCutoff = now - CLIENT_WINDOW.toMillis();
        long globalCutoff = now - GLOBAL_WINDOW.toMillis();
        prune(global, globalCutoff);
        pruneClients(clientCutoff);

        if (global.size() >= GLOBAL_LIMIT) {
            return false;
        }
        String key = clientKey == null || clientKey.isBlank() ? "anonymous" : clientKey;
        Deque<Long> timestamps = clients.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        prune(timestamps, clientCutoff);
        if (timestamps.size() >= CLIENT_LIMIT) {
            if (timestamps.isEmpty()) {
                clients.remove(key);
            }
            return false;
        }
        timestamps.addLast(now);
        global.addLast(now);
        return true;
    }

    private void pruneClients(long cutoff) {
        Iterator<Map.Entry<String, Deque<Long>>> iterator = clients.entrySet().iterator();
        while (iterator.hasNext()) {
            Deque<Long> timestamps = iterator.next().getValue();
            prune(timestamps, cutoff);
            if (timestamps.isEmpty()) {
                iterator.remove();
            }
        }
    }

    private static void prune(Deque<Long> timestamps, long cutoff) {
        while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoff) {
            timestamps.removeFirst();
        }
    }

    // ponytail: Counters live in this JVM only, which assumes a single app server.
    // A second instance would give every clientKey/global window its own allowance.
}
