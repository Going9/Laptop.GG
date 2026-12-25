package going9.laptopgg.web.view;

public record RelaxationSuggestionView(
        String kind,
        String label,
        String resultUrl,
        String value,
        long exampleLaptopId,
        long exampleTotalCostWon,
        String shortLabel,
        String amountText
) {
}
