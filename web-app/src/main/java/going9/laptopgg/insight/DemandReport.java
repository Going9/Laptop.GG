package going9.laptopgg.insight;

import java.time.LocalDate;
import java.util.List;

public record DemandReport(
        int days,
        LocalDate from,
        LocalDate to,
        List<EmptyCondition> emptyConditions,
        List<PurposeDistribution> purposeDistribution,
        List<BudgetDistribution> budgetDistribution,
        List<SlotConversion> slotConversion,
        List<ProductActivity> products,
        List<Gap> gaps
) {
    public static final long MIN_RATIO_SAMPLE = 20;

    public DemandReport {
        emptyConditions = List.copyOf(emptyConditions);
        purposeDistribution = List.copyOf(purposeDistribution);
        budgetDistribution = List.copyOf(budgetDistribution);
        slotConversion = List.copyOf(slotConversion);
        products = List.copyOf(products);
        gaps = List.copyOf(gaps);
    }

    public record EmptyCondition(
            String purpose,
            int budgetBand,
            long budgetUpperWon,
            String carry,
            String os,
            long count
    ) {
    }

    public record PurposeDistribution(String purpose, long count) {
    }

    public record BudgetDistribution(int budgetBand, long budgetUpperWon, long count) {
    }

    public record SlotConversion(
            String slot,
            long resultShown,
            long buyClicks,
            Double buyClickRate,
            long sampleSize
    ) {
    }

    public record ProductActivity(long laptopId, long detailViews, long buyClicks) {
    }

    public record Gap(
            String purpose,
            long budgetUpperWon,
            String carry,
            String os,
            long count,
            long priority
    ) {
    }
}
