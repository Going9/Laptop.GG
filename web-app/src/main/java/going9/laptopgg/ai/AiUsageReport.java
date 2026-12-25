package going9.laptopgg.ai;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Component
public class AiUsageReport {
    private final AiUsageStore store;
    private final AiProperties properties;
    private final Clock clock;

    public AiUsageReport(AiUsageStore store, AiProperties properties, Clock clock) {
        this.store = store;
        this.properties = properties;
        this.clock = clock;
    }

    public Summary summary() {
        LocalDate today = AiText.seoulToday(clock);
        YearMonth month = YearMonth.from(today);
        LocalDate monthStart = month.atDay(1);
        LocalDate monthEnd = month.atEndOfMonth();
        List<FeatureUsage> todayUsage = store.usageByFeatureForDate(today).stream()
                .map(AiUsageReport::featureUsage)
                .toList();
        List<FeatureUsage> monthUsage = store.usageByFeatureBetween(monthStart, monthEnd).stream()
                .map(AiUsageReport::featureUsage)
                .toList();
        Limits limits = new Limits(
                properties.getDailyLimitUsd(),
                properties.getMonthlyLimitUsd(),
                properties.dailyLimitMicros(),
                properties.monthlyLimitMicros());
        return new Summary(today, monthStart, monthEnd, todayUsage, monthUsage, limits);
    }

    private static FeatureUsage featureUsage(AiUsageStore.UsageRow row) {
        return new FeatureUsage(
                row.feature(),
                row.calls(),
                row.failures(),
                row.inputTokens(),
                row.cachedInputTokens(),
                row.outputTokens(),
                row.costMicroUsd());
    }

    public record FeatureUsage(
            String feature,
            long calls,
            long failures,
            long inputTokens,
            long cachedInputTokens,
            long outputTokens,
            long costMicroUsd
    ) {
        public long totalTokens() {
            return inputTokens + outputTokens;
        }

        public double costUsd() {
            return costMicroUsd / 1_000_000.0;
        }
    }

    public record Limits(
            double dailyLimitUsd,
            double monthlyLimitUsd,
            long dailyLimitMicroUsd,
            long monthlyLimitMicroUsd
    ) {
    }

    public record Summary(
            LocalDate today,
            LocalDate monthStart,
            LocalDate monthEnd,
            List<FeatureUsage> todayByFeature,
            List<FeatureUsage> monthByFeature,
            Limits limits
    ) {
        public List<FeatureUsage> todayFeatures() {
            return todayByFeature;
        }

        public List<FeatureUsage> monthFeatures() {
            return monthByFeature;
        }

        public long todayCostMicroUsd() {
            return todayByFeature.stream().mapToLong(FeatureUsage::costMicroUsd).sum();
        }

        public long monthCostMicroUsd() {
            return monthByFeature.stream().mapToLong(FeatureUsage::costMicroUsd).sum();
        }
    }
}
