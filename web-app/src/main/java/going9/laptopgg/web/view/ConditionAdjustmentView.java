package going9.laptopgg.web.view;

public record ConditionAdjustmentView(
        String key,
        String label,
        String resultUrl,
        boolean changed,
        String statusLabel,
        String adjustedAName,
        Long adjustedATotalCostWon,
        String resultText
) {
    public ConditionAdjustmentView(
            String key,
            String label,
            String resultUrl,
            boolean changed,
            String statusLabel,
            String adjustedAName,
            Long adjustedATotalCostWon
    ) {
        this(key, label, resultUrl, changed, statusLabel, adjustedAName, adjustedATotalCostWon, null);
    }
}
