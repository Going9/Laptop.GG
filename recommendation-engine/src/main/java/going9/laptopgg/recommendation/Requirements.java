package going9.laptopgg.recommendation;

import java.util.ArrayList;
import java.util.List;

final class Requirements {
    private Requirements() {
    }

    static Exclusion firstIssue(Constraints constraints, LaptopOffer offer) {
        for (FieldCheck check : check(constraints, offer)) {
            if (!check.satisfied()) {
                return check.unknown() ? Exclusion.REQUIRED_UNKNOWN : Exclusion.REQUIRED_VIOLATED;
            }
        }
        return null;
    }

    static List<FieldCheck> check(Constraints constraints, LaptopOffer offer) {
        List<FieldCheck> checks = new ArrayList<>();
        if (constraints == null) {
            return checks;
        }
        if (constraints.maxWeightKg() != null) {
            checks.add(weightCheck(constraints.maxWeightKg(), offer.weightKg()));
        }
        if (constraints.minRamGb() != null) {
            checks.add(minCheck("minRamGb", constraints.minRamGb(), offer.ramGb(), "GB"));
        }
        if (constraints.ramUpgradeable() != null) {
            Boolean actual = offer.ramUpgradeable();
            boolean unknown = actual == null;
            boolean satisfied = !unknown && constraints.ramUpgradeable().equals(actual);
            checks.add(new FieldCheck("ramUpgradeable",
                    actual == null ? null : actual.toString(),
                    constraints.ramUpgradeable().toString(),
                    satisfied, unknown));
        }
        if (constraints.minStorageGb() != null) {
            checks.add(minCheck("minStorageGb", constraints.minStorageGb(), offer.storageGb(), "GB"));
        }
        if (constraints.minScreenInch() != null) {
            checks.add(minCheck("minScreenInch", constraints.minScreenInch(), offer.screenInch(), "형"));
        }
        if (constraints.maxScreenInch() != null) {
            Integer actual = offer.screenInch();
            boolean unknown = actual == null;
            boolean satisfied = !unknown && actual <= constraints.maxScreenInch();
            checks.add(new FieldCheck("maxScreenInch",
                    actual == null ? null : actual + "형",
                    constraints.maxScreenInch() + "형",
                    satisfied, unknown));
        }
        return checks;
    }

    private static FieldCheck weightCheck(double max, Double actual) {
        boolean unknown = actual == null;
        boolean satisfied = !unknown && actual <= max + 1e-9;
        return new FieldCheck("maxWeightKg",
                unknown ? null : Numbers.compact(actual) + "kg",
                Numbers.compact(max) + "kg",
                satisfied, unknown);
    }

    private static FieldCheck minCheck(String field, int min, Integer actual, String unit) {
        boolean unknown = actual == null;
        boolean satisfied = !unknown && actual >= min;
        return new FieldCheck(field,
                unknown ? null : actual + unit,
                min + unit,
                satisfied, unknown);
    }

    record FieldCheck(String field, String actual, String expected, boolean satisfied, boolean unknown) {
    }
}
