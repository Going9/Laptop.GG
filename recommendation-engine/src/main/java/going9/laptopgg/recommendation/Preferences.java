package going9.laptopgg.recommendation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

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
        addConditionItems(items, needs.preferred(), Type.PREFERRED, offer, profile);
        addConditionItems(items, needs.categoryPreferred(), Type.CATEGORY_PREFERRED, offer, profile);
        if (includeSnapdragon) {
            items.add(new Item("snapdragon", Type.SNAPDRAGON, "snapdragon",
                    !profile.snapdragon(), profile.snapdragon() ? "check" : "ok"));
        }
        return List.copyOf(items);
    }

    private static void addConditionItems(
            List<Item> items,
            Conditions conditions,
            Type type,
            LaptopOffer offer,
            Assessor.Profile profile
    ) {
        for (Map.Entry<Condition, Object> entry : conditions.entries()) {
            Condition condition = entry.getKey();
            Object desired = entry.getValue();
            Object actual = condition.read(offer, profile);
            boolean satisfied = actual != null && condition.satisfied(desired, actual);
            items.add(new Item(
                    condition.key(),
                    type,
                    condition.format(desired),
                    satisfied,
                    actual == null ? null : condition.format(actual),
                    condition,
                    desired,
                    actual));
        }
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
        CATEGORY_PREFERRED,
        SNAPDRAGON
    }

    record Item(
            String key,
            Type type,
            String target,
            boolean satisfied,
            String actual,
            Condition condition,
            Object desiredValue,
            Object actualValue
    ) {
        Item(String key, Type type, String target, boolean satisfied, String actual) {
            this(key, type, target, satisfied, actual, null, null, null);
        }
    }
}
