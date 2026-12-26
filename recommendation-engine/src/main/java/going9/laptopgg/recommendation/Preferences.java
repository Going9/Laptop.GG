package going9.laptopgg.recommendation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class Preferences {
    private static final double EPS = 1e-9;
    private static final double HEAVY_WEIGHT_KG = 2.0;

    private Preferences() {
    }

    static boolean isHeavyWeight(double weightKg) {
        return weightKg >= HEAVY_WEIGHT_KG - EPS;
    }

    static Double carryWeightLimit(Carry carry) {
        return switch (carry) {
            case DAILY -> 1.6;
            case SOMETIMES -> 2.3;
            case HOME -> null;
        };
    }

    static Double mobilityAdvantageLimit(Carry carry) {
        return switch (carry) {
            case DAILY -> 1.6;
            case SOMETIMES -> 1.9;
            case HOME -> null;
        };
    }

    static List<Item> items(BuyerNeeds needs, LaptopOffer offer, Assessor.Profile profile) {
        return items(needs, offer, profile, true);
    }

    static List<Item> items(
            BuyerNeeds needs,
            LaptopOffer offer,
            Assessor.Profile profile,
            boolean includeSnapdragon
    ) {
        List<Item> items = new ArrayList<>();
        Double limit = carryWeightLimit(needs.carry());
        if (limit != null) {
            Double weight = offer.weightKg();
            boolean satisfied = weight != null && weight <= limit + EPS;
            items.add(new Item("carryWeight", Type.CARRY_WEIGHT, Numbers.compact(limit),
                    satisfied, weight == null ? null : Numbers.compact(weight)));
        }
        List<Purpose> secondary = needs.secondaryPurposes().stream()
                .sorted(Comparator.comparingInt(Enum::ordinal))
                .toList();
        for (Purpose purpose : secondary) {
            Fit fit = profile.assessment().fits().getOrDefault(purpose, Fit.UNKNOWN);
            items.add(new Item("secondary:" + purpose.name(), Type.SECONDARY, purpose.name(),
                    fit == Fit.POSSIBLE || fit == Fit.SUFFICIENT, fit.name()));
        }
        Constraints p = needs.preferred();
        if (p.maxWeightKg() != null) {
            Double weight = offer.weightKg();
            items.add(new Item("preferred:maxWeightKg", Type.PREFERRED, Numbers.compact(p.maxWeightKg()),
                    weight != null && weight <= p.maxWeightKg() + EPS,
                    weight == null ? null : Numbers.compact(weight)));
        }
        if (p.minRamGb() != null) {
            Integer ram = offer.ramGb();
            items.add(new Item("preferred:minRamGb", Type.PREFERRED, p.minRamGb().toString(),
                    ram != null && ram >= p.minRamGb(), ram == null ? null : ram.toString()));
        }
        if (p.ramUpgradeable() != null) {
            Boolean value = offer.ramUpgradeable();
            items.add(new Item("preferred:ramUpgradeable", Type.PREFERRED, p.ramUpgradeable().toString(),
                    value != null && p.ramUpgradeable().equals(value),
                    value == null ? null : value.toString()));
        }
        if (p.minStorageGb() != null) {
            Integer storage = offer.storageGb();
            items.add(new Item("preferred:minStorageGb", Type.PREFERRED, p.minStorageGb().toString(),
                    storage != null && storage >= p.minStorageGb(),
                    storage == null ? null : storage.toString()));
        }
        if (p.minScreenInch() != null) {
            Integer screen = offer.screenInch();
            items.add(new Item("preferred:minScreenInch", Type.PREFERRED, p.minScreenInch().toString(),
                    screen != null && screen >= p.minScreenInch(),
                    screen == null ? null : screen.toString()));
        }
        if (p.maxScreenInch() != null) {
            Integer screen = offer.screenInch();
            items.add(new Item("preferred:maxScreenInch", Type.PREFERRED, p.maxScreenInch().toString(),
                    screen != null && screen <= p.maxScreenInch(),
                    screen == null ? null : screen.toString()));
        }
        if (includeSnapdragon) {
            items.add(new Item("snapdragon", Type.SNAPDRAGON, "snapdragon",
                    !profile.snapdragon(), profile.snapdragon() ? "check" : "ok"));
        }
        return List.copyOf(items);
    }

    static int mismatches(List<Item> items) {
        int count = 0;
        for (Item item : items) {
            if (!item.satisfied()) {
                count++;
            }
        }
        return count;
    }

    enum Type {
        CARRY_WEIGHT,
        SECONDARY,
        PREFERRED,
        SNAPDRAGON
    }

    record Item(String key, Type type, String target, boolean satisfied, String actual) {
    }
}
