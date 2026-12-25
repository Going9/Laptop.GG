package going9.laptopgg.web.view;

import going9.laptopgg.advice.NeedsForm;

import java.util.List;

public record RecommendationResultPageModel(
        NeedsForm form,
        List<String> conditionSummary,
        String conditionLine,
        String editUrl,
        String trackingPurpose,
        Integer trackingBudgetWon,
        String trackingCarry,
        String trackingOs,
        RecommendationPickView a,
        RecommendationPickView b,
        Long priceDifferenceWon,
        DifferenceBandView differenceBand,
        List<ExclusionReasonView> noResultReasons,
        List<RelaxationSuggestionView> relaxations,
        RelaxationSuggestionView cheaperTradeoff,
        List<ConditionAdjustmentView> adjustments,
        List<String> selectedPurposes,
        List<String> errors
) {
    public record DifferenceBandView(
            String extraCostLabel,
            List<DifferenceView> better,
            List<DifferenceView> worse,
            List<DifferenceView> neutral,
            String advice
    ) {
    }
}
