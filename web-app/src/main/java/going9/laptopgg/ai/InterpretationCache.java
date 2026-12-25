package going9.laptopgg.ai;

import java.time.Clock;
import java.time.Duration;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

final class InterpretationCache<T> {
    static final int MAX_ENTRIES = 500;
    static final Duration TTL = Duration.ofHours(1);

    private final Clock clock;
    private final LinkedHashMap<String, Entry<T>> entries = new LinkedHashMap<>(16, 0.75f, true);

    InterpretationCache(Clock clock) {
        this.clock = clock;
    }

    synchronized T get(String key) {
        Entry<T> entry = entries.get(key);
        if (entry == null) {
            return null;
        }
        if (isExpired(entry, clock.millis())) {
            entries.remove(key);
            return null;
        }
        return entry.value;
    }

    synchronized void put(String key, T value) {
        long now = clock.millis();
        removeExpired(now);
        entries.put(key, new Entry<>(value, now));
        Iterator<Map.Entry<String, Entry<T>>> iterator = entries.entrySet().iterator();
        while (entries.size() > MAX_ENTRIES && iterator.hasNext()) {
            iterator.next();
            iterator.remove();
        }
    }

    private void removeExpired(long now) {
        Iterator<Map.Entry<String, Entry<T>>> iterator = entries.entrySet().iterator();
        while (iterator.hasNext()) {
            if (isExpired(iterator.next().getValue(), now)) {
                iterator.remove();
            }
        }
    }

    private static boolean isExpired(Entry<?> entry, long now) {
        return now - entry.storedAtMillis >= TTL.toMillis();
    }

    private record Entry<T>(T value, long storedAtMillis) {
    }
}
