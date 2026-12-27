package going9.laptopgg.web.view;

import going9.laptopgg.advice.NeedsForm;

import java.util.List;

public record RecommendationResultPageModel(
        NeedsForm form,
        String conditionLine,
        String editUrl,
        String trackingPurpose,
        Integer trackingBudgetWon,
        String trackingCarry,
        String trackingOs,
        RecommendationPickView a,
        RecommendationPickView b,
        DifferenceBandView differenceBand,
        List<ExclusionReasonView> noResultReasons,
        List<RelaxationSuggestionView> relaxations,
        CheaperTradeoffView cheaperTradeoff,
        List<ConditionAdjustmentView> adjustments,
        List<String> selectedPurposes,
        List<String> errors
) {
    public record DifferenceBandView(
            String extraCostLabel,
            List<String> better,
            List<String> worse,
            List<String> neutral,
            String advice
    ) {
    }

    public record CheaperTradeoffView(
            String label,
            String resultUrl
    ) {
    }
}
