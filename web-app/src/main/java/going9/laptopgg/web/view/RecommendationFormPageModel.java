package going9.laptopgg.web.view;

import java.util.List;

public record RecommendationFormPageModel(
        List<Option> purposeOptions,
        List<Option> carryOptions,
        List<Option> osOptions,
        List<Option> priorityOptions,
        List<Option> mustOptions,
        List<Integer> budgetPresets,
        List<Double> weightPresets
) {
    public record Option(String value, String label, String description) {
    }
}
