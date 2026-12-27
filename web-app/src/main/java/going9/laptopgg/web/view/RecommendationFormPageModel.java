package going9.laptopgg.web.view;

import java.util.List;

public record RecommendationFormPageModel(
        List<Option> purposeOptions,
        List<Option> carryOptions,
        List<Option> osOptions,
        List<Option> priorityOptions,
        List<Integer> budgetPresets
) {
    public record Option(String value, String label) {
    }
}
