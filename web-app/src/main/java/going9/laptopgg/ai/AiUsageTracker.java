package going9.laptopgg.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.metadata.EmptyUsage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.Map;

@Component
public class AiUsageTracker {
    static final int MAX_INPUT_TOKENS_ESTIMATE = 2000;
    private static final Logger log = LoggerFactory.getLogger(AiUsageTracker.class);

    private final AiUsageStore store;
    private final AiProperties properties;
    private final Clock clock;
    private final Map<LocalDate, Long> dailyReservedMicros = new HashMap<>();
    private final Map<YearMonth, Long> monthlyReservedMicros = new HashMap<>();

    public AiUsageTracker(AiUsageStore store, AiProperties properties, Clock clock) {
        this.store = store;
        this.properties = properties;
        this.clock = clock;
    }

    public synchronized Reservation reserve(AiFeature feature, String model) {
        LocalDate today = AiText.seoulToday(clock);
        YearMonth month = YearMonth.from(today);
        dailyReservedMicros.keySet().removeIf(date -> date.isBefore(today));
        monthlyReservedMicros.keySet().removeIf(value -> value.isBefore(month));

        long estimated = estimateMaxCostMicros();
        long todaySpent = store.totalCostMicros(today);
        long monthSpent = store.totalCostMicrosBetween(month.atDay(1), month.atEndOfMonth());
        long reservedToday = dailyReservedMicros.getOrDefault(today, 0L);
        long reservedMonth = monthlyReservedMicros.getOrDefault(month, 0L);

        if (wouldExceed(properties.dailyLimitMicros(), todaySpent, reservedToday, estimated)
                || wouldExceed(properties.monthlyLimitMicros(), monthSpent, reservedMonth, estimated)) {
            return null;
        }
        add(dailyReservedMicros, today, estimated);
        add(monthlyReservedMicros, month, estimated);

        // ponytail: Reservation is serialized in this JVM only (single-server assumption);
        // a shared database row lock would be needed before running multiple instances.
        return new Reservation(today, month, AiText.truncate(feature.key(), 32),
                AiText.truncate(model, 64), estimated);
    }

    public synchronized void complete(Reservation reservation, boolean success, Usage usage) {
        long calls = 1;
        long failures = success ? 0 : 1;
        long inputTokens = 0;
        long cachedInputTokens = 0;
        long outputTokens = 0;
        long costMicroUsd = reservation.estimatedCostMicros;
        if (hasUsage(usage)) {
            inputTokens = Math.max(0, valueOrZero(usage.getPromptTokens()));
            outputTokens = Math.max(0, valueOrZero(usage.getCompletionTokens()));
            cachedInputTokens = Math.max(0, usage.getCacheReadInputTokens() == null
                    ? 0 : usage.getCacheReadInputTokens());
            costMicroUsd = costMicros(inputTokens, cachedInputTokens, outputTokens);
        }
        try {
            store.addUsage(
                    reservation.date,
                    reservation.feature,
                    reservation.model,
                    calls,
                    failures,
                    inputTokens,
                    cachedInputTokens,
                    outputTokens,
                    costMicroUsd);
            releaseLocked(reservation);
        } catch (RuntimeException ex) {
            // Keep the reservation so a failed usage write cannot reopen the daily/monthly limit.
            // Past-day and past-month reservations are pruned automatically on later calls.
            log.warn("AI usage write failed: {}", "USAGE_ERROR");
        }
    }

    public synchronized void release(Reservation reservation) {
        releaseLocked(reservation);
    }

    public long estimateMaxCostMicros() {
        double inputCost = MAX_INPUT_TOKENS_ESTIMATE * properties.effectiveInputUsdPerMillion();
        double outputCost = properties.effectiveMaxCompletionTokens() * properties.effectiveOutputUsdPerMillion();
        return Math.max(0, Math.round(inputCost + outputCost));
    }

    public long costMicros(long inputTokens, long cachedInputTokens, long outputTokens) {
        long input = Math.max(0, inputTokens);
        long cached = Math.max(0, cachedInputTokens);
        long billableCached = Math.min(cached, input);
        long uncached = input - billableCached;
        double cost = uncached * properties.effectiveInputUsdPerMillion()
                + billableCached * properties.effectiveCachedInputUsdPerMillion()
                + Math.max(0, outputTokens) * properties.effectiveOutputUsdPerMillion();
        return Math.max(0, Math.round(cost));
    }

    private void releaseLocked(Reservation reservation) {
        subtract(dailyReservedMicros, reservation.date, reservation.estimatedCostMicros);
        subtract(monthlyReservedMicros, reservation.month, reservation.estimatedCostMicros);
    }

    private static void add(Map<LocalDate, Long> map, LocalDate key, long value) {
        map.merge(key, value, Long::sum);
    }

    private static void add(Map<YearMonth, Long> map, YearMonth key, long value) {
        map.merge(key, value, Long::sum);
    }

    private static void subtract(Map<LocalDate, Long> map, LocalDate key, long value) {
        map.computeIfPresent(key, (ignored, current) -> current <= value ? null : current - value);
    }

    private static void subtract(Map<YearMonth, Long> map, YearMonth key, long value) {
        map.computeIfPresent(key, (ignored, current) -> current <= value ? null : current - value);
    }

    private static boolean wouldExceed(long limit, long spent, long reserved, long estimate) {
        long total = 0;
        for (long part : new long[]{spent, reserved, estimate}) {
            long value = Math.max(0, part);
            if (Long.MAX_VALUE - total < value) {
                return true;
            }
            total += value;
        }
        return total > limit;
    }

    private static boolean hasUsage(Usage usage) {
        if (usage == null || usage instanceof EmptyUsage) {
            return false;
        }
        Integer prompt = usage.getPromptTokens();
        Integer completion = usage.getCompletionTokens();
        Long cached = usage.getCacheReadInputTokens();
        long total = (prompt == null ? 0 : Math.max(0, prompt))
                + (completion == null ? 0 : Math.max(0, completion))
                + (cached == null ? 0 : Math.max(0, cached));
        return total > 0;
    }

    private static int valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }

    public record Reservation(
            LocalDate date,
            YearMonth month,
            String feature,
            String model,
            long estimatedCostMicros
    ) {
    }
}
