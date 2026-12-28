package going9.laptopgg.web.view;

import going9.laptopgg.advice.RecommendationNeeds;

import java.util.List;

public record RecommendationResultPageModel(
        RecommendationNeeds needs,
        String conditionLine,
        String editUrl,
        List<ConditionChipView> topConditions,
        List<ConditionChipView> baseConditions,
        int baseConditionCount,
        String unmatchedMessage,
        String trackingPurpose,
        Integer trackingBudgetWon,
        String trackingCarry,
        String trackingOs,
        RecommendationPickView a,
        RecommendationPickView b,
        String aBadge,
        String bBadge,
        DifferenceBandView differenceBand,
        List<ExclusionReasonView> noResultReasons,
        List<RelaxationSuggestionView> relaxations,
        List<RelaxationCardView> proposals,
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

    public record RelaxationCardView(
            String cardId,
            String slot,
            String badge,
            String resultUrl,
            RecommendationPickView pick
    ) {
    }

    public boolean showsAffiliateNote() {
        if (a != null && a.affiliateUrl() != null) {
            return true;
        }
        if (b != null && b.affiliateUrl() != null) {
            return true;
        }
        if (proposals != null) {
            for (RelaxationCardView proposal : proposals) {
                if (proposal.pick() != null && proposal.pick().affiliateUrl() != null) {
                    return true;
                }
            }
        }
        return false;
    }
}
