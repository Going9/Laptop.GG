package going9.laptopgg.advice;

import java.util.List;

public record NeedsParseResult(
        RecommendationNeeds needs,
        List<String> errors,
        boolean legacy
) {
    public NeedsParseResult {
        needs = needs == null ? RecommendationNeeds.empty() : needs;
        errors = errors == null ? List.of() : List.copyOf(errors);
    }

    public boolean valid() {
        return errors.isEmpty();
    }
}
