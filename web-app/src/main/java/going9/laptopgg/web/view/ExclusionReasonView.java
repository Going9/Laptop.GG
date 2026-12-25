package going9.laptopgg.web.view;

import going9.laptopgg.recommendation.Exclusion;

public record ExclusionReasonView(String code, String label, int count) {
    public static ExclusionReasonView of(Exclusion exclusion, int count) {
        return new ExclusionReasonView(exclusion.name(), Labels.exclusion(exclusion), count);
    }
}
