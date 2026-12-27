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
        List<AiUsageStore.UsageRow> todayUsage = store.usageByFeatureBetween(today, today);
        List<AiUsageStore.UsageRow> monthUsage = store.usageByFeatureBetween(monthStart, monthEnd);
        Limits limits = new Limits(properties.getDailyLimitUsd(), properties.getMonthlyLimitUsd());
        return new Summary(today, monthStart, monthEnd, todayUsage, monthUsage, limits);
    }

    public record Limits(
            double dailyLimitUsd,
            double monthlyLimitUsd
    ) {
    }

    public record Summary(
            LocalDate today,
            LocalDate monthStart,
            LocalDate monthEnd,
            List<AiUsageStore.UsageRow> todayByFeature,
            List<AiUsageStore.UsageRow> monthByFeature,
            Limits limits
    ) {
        public long todayCostMicroUsd() {
            return todayByFeature.stream().mapToLong(AiUsageStore.UsageRow::costMicroUsd).sum();
        }

        public long monthCostMicroUsd() {
            return monthByFeature.stream().mapToLong(AiUsageStore.UsageRow::costMicroUsd).sum();
        }
    }
}
