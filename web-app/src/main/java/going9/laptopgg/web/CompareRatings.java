package going9.laptopgg.web;

import going9.laptopgg.catalog.LaptopDisplayTextPolicy;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.RecommendationEngine;
import going9.laptopgg.web.view.ComparePageModel.Standing;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Marks table cells as better/worse by comparing product values directly. */
final class CompareRatings {
    static final String PRICE = "price";
    static final String WEIGHT = "weight";
    static final String CPU_TIER = "cpuTier";
    static final String GPU_TIER = "gpuTier";
    static final String RAM = "ram";
    static final String STORAGE = "storage";
    static final String BATTERY = "battery";
    static final String OS = "os";

    private static final BigDecimal PRICE_TOLERANCE = BigDecimal.valueOf(10_000);
    private static final BigDecimal WEIGHT_TOLERANCE = new BigDecimal("0.05");
    private static final BigDecimal BATTERY_TOLERANCE = BigDecimal.valueOf(5);

    private CompareRatings() {
    }

    static Map<String, List<Standing>> evaluate(
            List<LaptopOffer> offers, RecommendationEngine engine) {
        int size = offers.size();
        Map<String, Rule> rules = rules(engine);
        Map<String, List<Standing>> result = new LinkedHashMap<>();
        for (String field : rules.keySet()) {
            result.put(field, none(size));
        }
        if (size < 2) {
            return result;
        }
        boolean mixedWindowsCost = mixedWindowsCost(offers);
        for (Map.Entry<String, Rule> entry : rules.entrySet()) {
            String field = entry.getKey();
            if (PRICE.equals(field) && mixedWindowsCost) {
                continue;
            }
            Rule rule = entry.getValue();
            BigDecimal[] values = new BigDecimal[size];
            for (int i = 0; i < size; i++) {
                values[i] = rule.value().apply(offers.get(i));
            }
            result.put(field, standings(values, rule.higherBetter(), rule.tolerance()));
        }
        return result;
    }

    private static Map<String, Rule> rules(RecommendationEngine engine) {
        Map<String, Rule> rules = new LinkedHashMap<>();
        rules.put(PRICE, new Rule(false, PRICE_TOLERANCE,
                offer -> offer.priceWon() == null || offer.priceWon() <= 0
                        ? null : BigDecimal.valueOf(offer.priceWon())));
        rules.put(WEIGHT, new Rule(false, WEIGHT_TOLERANCE,
                offer -> offer.weightKg() == null ? null : BigDecimal.valueOf(offer.weightKg())));
        rules.put(CPU_TIER, new Rule(true, BigDecimal.ZERO,
                offer -> integer(engine.assess(offer).cpuTier())));
        rules.put(GPU_TIER, new Rule(true, BigDecimal.ZERO,
                offer -> integer(engine.assess(offer).gpuTier())));
        rules.put(RAM, new Rule(true, BigDecimal.ZERO,
                offer -> integer(offer.ramGb())));
        rules.put(STORAGE, new Rule(true, BigDecimal.ZERO,
                offer -> integer(offer.storageGb())));
        rules.put(BATTERY, new Rule(true, BATTERY_TOLERANCE,
                offer -> offer.batteryWh() == null ? null : BigDecimal.valueOf(offer.batteryWh())));
        rules.put(OS, new Rule(true, BigDecimal.ZERO, offer -> {
            Boolean included = engine.osIncluded(offer);
            return included == null ? null : included ? BigDecimal.ONE : BigDecimal.ZERO;
        }));
        return rules;
    }

    private static BigDecimal integer(Integer value) {
        return value == null ? null : BigDecimal.valueOf(value);
    }

    private static List<Standing> standings(
            BigDecimal[] values, boolean higherBetter, BigDecimal tolerance) {
        int size = values.length;
        BigDecimal best = null;
        BigDecimal worst = null;
        int participants = 0;
        for (BigDecimal value : values) {
            if (value == null) {
                continue;
            }
            participants++;
            if (best == null || (higherBetter ? value.compareTo(best) > 0 : value.compareTo(best) < 0)) {
                best = value;
            }
            if (worst == null || (higherBetter ? value.compareTo(worst) < 0 : value.compareTo(worst) > 0)) {
                worst = value;
            }
        }
        if (participants < 2 || best == null || best.compareTo(worst) == 0) {
            return none(size);
        }
        List<Standing> standings = none(size);
        for (int i = 0; i < size; i++) {
            if (values[i] == null) {
                continue;
            }
            boolean inTop = within(values[i], best, tolerance);
            boolean inBottom = within(values[i], worst, tolerance);
            if (inTop && inBottom) {
                standings.set(i, Standing.NONE);
            } else if (inTop) {
                standings.set(i, Standing.WIN);
            } else if (inBottom) {
                standings.set(i, Standing.LOSE);
            }
        }
        return List.copyOf(standings);
    }

    private static boolean within(BigDecimal value, BigDecimal target, BigDecimal tolerance) {
        BigDecimal difference = value.subtract(target).abs();
        if (tolerance.signum() == 0) {
            return difference.signum() == 0;
        }
        return difference.compareTo(tolerance) < 0;
    }

    private static boolean mixedWindowsCost(List<LaptopOffer> offers) {
        boolean anySeparate = false;
        boolean anyIncluded = false;
        for (LaptopOffer offer : offers) {
            if (LaptopDisplayTextPolicy.needsSeparateWindowsCost(offer.os())) {
                anySeparate = true;
            } else {
                anyIncluded = true;
            }
        }
        return anySeparate && anyIncluded;
    }

    private static List<Standing> none(int size) {
        List<Standing> standings = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            standings.add(Standing.NONE);
        }
        return standings;
    }

    private record Rule(boolean higherBetter, BigDecimal tolerance, Function<LaptopOffer, BigDecimal> value) {
    }
}
