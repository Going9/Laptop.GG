package going9.laptopgg.recommendation;

/** Preference penalty weights and missing-degree scaling constants. */
final class PreferenceScore {
    static final double USER_WEIGHT = 14.0;
    static final double CATEGORY_WEIGHT = 2.0;
    static final double AS_TIER_HIGH_WEIGHT = 16.0;
    static final double AS_TIER_NORMAL_WEIGHT = 3.0;
    static final double AS_TIER_LOW_WEIGHT = 0.0;
    static final double AS_TIER_USER_WEIGHT = 20.0;

    static final double MIN_DEFICIT_DENOMINATOR = 0.5;
    static final double MAX_DEFICIT_DENOMINATOR = 0.3;
    static final double GRADE_MISSING_ONE_STEP = 0.6;
    static final double GRADE_MISSING_TWO_STEPS = 1.0;
    static final double BOOLEAN_OR_BRAND_MISSING = 1.0;
    static final double UNKNOWN_MISSING = 0.5;
    static final double MAX_MISSING = 1.0;

    private static final double EPS = 1e-9;

    private PreferenceScore() {
    }

    static double penalty(BuyerNeeds needs, LaptopOffer offer, Assessor.Profile profile) {
        double total = 0;
        for (var entry : needs.preferred().entries()) {
            total += userWeight(entry.getKey())
                    * missing(entry.getKey(), entry.getValue(), entry.getKey().read(offer, profile));
        }
        for (var entry : needs.categoryPreferred().entries()) {
            total += categoryWeight(needs, entry.getKey())
                    * missing(entry.getKey(), entry.getValue(), entry.getKey().read(offer, profile));
        }
        return total;
    }

    static double userWeight(Condition condition) {
        return condition == Condition.AS_TIER ? AS_TIER_USER_WEIGHT : USER_WEIGHT;
    }

    static double categoryWeight(BuyerNeeds needs, Condition condition) {
        if (condition != Condition.AS_TIER) {
            return CATEGORY_WEIGHT;
        }
        return switch (needs.asWeight()) {
            case HIGH -> AS_TIER_HIGH_WEIGHT;
            case NORMAL -> AS_TIER_NORMAL_WEIGHT;
            case LOW -> AS_TIER_LOW_WEIGHT;
        };
    }

    static double missing(Condition condition, Object desired, Object actual) {
        if (actual == null) {
            return UNKNOWN_MISSING;
        }
        if (condition.satisfied(desired, actual)) {
            return 0.0;
        }
        if (!(desired instanceof Number) || !(actual instanceof Number)) {
            return condition.direction() == Condition.Direction.MIN
                    || condition.direction() == Condition.Direction.MAX
                    ? MAX_MISSING : BOOLEAN_OR_BRAND_MISSING;
        }
        double wanted = ((Number) desired).doubleValue();
        double value = ((Number) actual).doubleValue();
        return switch (condition.direction()) {
            case MIN -> {
                if (condition.kind() == Condition.ValueKind.GRADE) {
                    yield gradeMissing(wanted - value);
                }
                yield wanted <= EPS ? MAX_MISSING
                        : clamp((wanted - value) / (wanted * MIN_DEFICIT_DENOMINATOR));
            }
            case MAX -> {
                if (condition.kind() == Condition.ValueKind.GRADE) {
                    yield gradeMissing(value - wanted);
                }
                yield wanted <= EPS ? MAX_MISSING
                        : clamp((value - wanted) / (wanted * MAX_DEFICIT_DENOMINATOR));
            }
            case EQUALS, INCLUDE, EXCLUDE -> BOOLEAN_OR_BRAND_MISSING;
        };
    }

    private static double gradeMissing(double deficit) {
        return deficit <= 1.0 + EPS ? GRADE_MISSING_ONE_STEP : GRADE_MISSING_TWO_STEPS;
    }

    private static double clamp(double value) {
        if (value <= 0) {
            return 0;
        }
        return Math.min(MAX_MISSING, value);
    }
}
