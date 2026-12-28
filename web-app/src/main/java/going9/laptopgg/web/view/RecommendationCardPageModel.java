package going9.laptopgg.web.view;

import java.util.List;

public record RecommendationCardPageModel(
        String question,
        String title,
        String field,
        String progress,
        int step,
        int total,
        List<Choice> choices,
        boolean budgetInput,
        String categoryLabel
) {
    public record Choice(String label, List<String> values) {
    }
}
