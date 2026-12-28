package going9.laptopgg.recommendation;

import java.util.Map;

final class Requirements {
    private Requirements() {
    }

    static Exclusion firstIssue(Conditions conditions, LaptopOffer offer, Assessor.Profile profile) {
        if (conditions == null) {
            return null;
        }
        for (Map.Entry<Condition, Object> entry : conditions.entries()) {
            Condition condition = entry.getKey();
            Object actual = condition.read(offer, profile);
            if (actual == null) {
                return Exclusion.REQUIRED_UNKNOWN;
            }
            if (!condition.satisfied(entry.getValue(), actual)) {
                return Exclusion.REQUIRED_VIOLATED;
            }
        }
        return null;
    }
}
