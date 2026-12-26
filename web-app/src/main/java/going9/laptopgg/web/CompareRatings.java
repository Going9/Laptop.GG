package going9.laptopgg.web;

import going9.laptopgg.catalog.LaptopDisplayTextPolicy;
import going9.laptopgg.recommendation.Difference;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.web.view.ComparePageModel.Standing;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/** Marks table cells as better/worse using the engine's pairwise Difference directions. */
final class CompareRatings {
    static final String PRICE = "price";
    static final String WEIGHT = "weight";
    static final String CPU_TIER = "cpuTier";
    static final String GPU_TIER = "gpuTier";
    static final String RAM = "ram";
    static final String STORAGE = "storage";
    static final String BATTERY = "battery";
    static final String OS = "os";

    private static final List<String> FIELDS = List.of(
            PRICE, WEIGHT, CPU_TIER, GPU_TIER, RAM, STORAGE, BATTERY, OS);
    private static final BigDecimal PRICE_TOLERANCE = BigDecimal.valueOf(10_000);
    private static final BigDecimal WEIGHT_TOLERANCE = new BigDecimal("0.05");
    private static final BigDecimal BATTERY_TOLERANCE = BigDecimal.valueOf(5);

    private CompareRatings() {
    }

    static Map<String, List<Standing>> evaluate(
            List<LaptopOffer> offers,
            BiFunction<LaptopOffer, LaptopOffer, List<Difference>> compare) {
        int size = offers.size();
        Map<String, List<Standing>> result = new LinkedHashMap<>();
        for (String field : FIELDS) {
            result.put(field, none(size));
        }
        if (size < 2) {
            return result;
        }
        Map<Integer, List<Difference>> pairs = new HashMap<>();
        for (int i = 0; i < size; i++) {
            for (int j = i + 1; j < size; j++) {
                pairs.put(pairKey(i, j), compare.apply(offers.get(i), offers.get(j)));
            }
        }
        boolean mixedWindowsCost = mixedWindowsCost(offers);
        for (String field : FIELDS) {
            if (PRICE.equals(field) && mixedWindowsCost) {
                continue;
            }
            List<Standing> standings = switch (field) {
                case PRICE, WEIGHT, BATTERY -> toleranceStandings(field, offers, pairs, size);
                case OS -> osStandings(pairs, size);
                default -> relationStandings(field, pairs, size);
            };
            result.put(field, standings);
        }
        return result;
    }

    private static List<Standing> toleranceStandings(
            String field, List<LaptopOffer> offers,
            Map<Integer, List<Difference>> pairs, int size) {
        BigDecimal[] values = new BigDecimal[size];
        for (int i = 0; i < size; i++) {
            values[i] = numericValue(field, offers.get(i));
        }
        if (participantCount(values) < 2) {
            return none(size);
        }
        Boolean higherBetter = null;
        for (int i = 0; i < size && higherBetter == null; i++) {
            if (values[i] == null) {
                continue;
            }
            for (int j = i + 1; j < size; j++) {
                if (values[j] == null) {
                    continue;
                }
                Difference difference = storedDifference(field, i, j, pairs);
                if (difference == null || difference.direction() == Difference.Direction.NEUTRAL) {
                    continue;
                }
                int comparison = values[i].compareTo(values[j]);
                if (comparison == 0) {
                    continue;
                }
                higherBetter = difference.direction() == Difference.Direction.BETTER
                        ? comparison < 0 : comparison > 0;
                break;
            }
        }
        if (higherBetter == null) {
            return none(size);
        }
        BigDecimal best = null;
        BigDecimal worst = null;
        for (BigDecimal value : values) {
            if (value == null) {
                continue;
            }
            if (best == null || (higherBetter ? value.compareTo(best) > 0 : value.compareTo(best) < 0)) {
                best = value;
            }
            if (worst == null || (higherBetter ? value.compareTo(worst) < 0 : value.compareTo(worst) > 0)) {
                worst = value;
            }
        }
        if (best == null || worst == null || best.compareTo(worst) == 0) {
            return none(size);
        }
        BigDecimal tolerance = tolerance(field);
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

    private static List<Standing> relationStandings(
            String field, Map<Integer, List<Difference>> pairs, int size) {
        boolean[] missing = missingFromDiffs(field, pairs, size);
        List<Standing> standings = none(size);
        int participants = 0;
        for (boolean value : missing) {
            if (!value) {
                participants++;
            }
        }
        if (participants < 2) {
            return standings;
        }
        for (int i = 0; i < size; i++) {
            if (missing[i]) {
                continue;
            }
            boolean someoneBetter = false;
            boolean iBetterThanSomeone = false;
            for (int j = 0; j < size; j++) {
                if (i == j || missing[j]) {
                    continue;
                }
                int relation = relation(field, i, j, pairs);
                if (relation > 0) {
                    someoneBetter = true;
                } else if (relation < 0) {
                    iBetterThanSomeone = true;
                }
            }
            if (!someoneBetter && iBetterThanSomeone) {
                standings.set(i, Standing.WIN);
            } else if (someoneBetter && !iBetterThanSomeone) {
                standings.set(i, Standing.LOSE);
            }
        }
        return List.copyOf(standings);
    }

    private static List<Standing> osStandings(Map<Integer, List<Difference>> pairs, int size) {
        boolean[] missing = missingFromDiffs(OS, pairs, size);
        List<Standing> standings = none(size);
        int participants = 0;
        for (boolean value : missing) {
            if (!value) {
                participants++;
            }
        }
        if (participants < 2) {
            return standings;
        }
        Boolean[] included = new Boolean[size];
        int anchor = -1;
        for (int i = 0; i < size && anchor < 0; i++) {
            if (missing[i]) {
                continue;
            }
            for (int j = i + 1; j < size; j++) {
                if (missing[j]) {
                    continue;
                }
                int relation = relation(OS, i, j, pairs);
                if (relation == 0) {
                    continue;
                }
                if (relation > 0) {
                    included[i] = false;
                    included[j] = true;
                    anchor = i;
                } else {
                    included[i] = true;
                    included[j] = false;
                    anchor = j;
                }
                break;
            }
        }
        if (anchor < 0) {
            return standings;
        }
        for (int i = 0; i < size; i++) {
            if (missing[i] || i == anchor || included[i] != null) {
                continue;
            }
            int relation = relation(OS, i, anchor, pairs);
            if (relation > 0) {
                included[i] = false;
            } else if (relation < 0) {
                included[i] = true;
            } else {
                included[i] = included[anchor];
            }
        }
        boolean anyIncluded = false;
        boolean anyExcluded = false;
        for (int i = 0; i < size; i++) {
            if (missing[i]) {
                continue;
            }
            if (Boolean.TRUE.equals(included[i])) {
                anyIncluded = true;
            } else if (Boolean.FALSE.equals(included[i])) {
                anyExcluded = true;
            }
        }
        if (!anyIncluded || !anyExcluded) {
            return standings;
        }
        for (int i = 0; i < size; i++) {
            if (missing[i] || included[i] == null) {
                continue;
            }
            standings.set(i, included[i] ? Standing.WIN : Standing.LOSE);
        }
        return List.copyOf(standings);
    }

    private static boolean[] missingFromDiffs(
            String field, Map<Integer, List<Difference>> pairs, int size) {
        boolean[] missing = new boolean[size];
        for (int i = 0; i < size; i++) {
            for (int j = i + 1; j < size; j++) {
                Difference difference = storedDifference(field, i, j, pairs);
                if (difference == null || difference.direction() != Difference.Direction.NEUTRAL) {
                    continue;
                }
                if (difference.baseValue() == null) {
                    missing[i] = true;
                }
                if (difference.otherValue() == null) {
                    missing[j] = true;
                }
            }
        }
        return missing;
    }

    private static int relation(
            String field, int base, int other, Map<Integer, List<Difference>> pairs) {
        Difference difference = difference(field, base, other, pairs);
        if (difference == null || difference.direction() == Difference.Direction.NEUTRAL) {
            return 0;
        }
        return difference.direction() == Difference.Direction.BETTER ? 1 : -1;
    }

    private static Difference difference(
            String field, int base, int other, Map<Integer, List<Difference>> pairs) {
        int low = Math.min(base, other);
        int high = Math.max(base, other);
        Difference stored = storedDifference(field, low, high, pairs);
        if (stored == null || base == low) {
            return stored;
        }
        Difference.Direction flipped = switch (stored.direction()) {
            case BETTER -> Difference.Direction.WORSE;
            case WORSE -> Difference.Direction.BETTER;
            case NEUTRAL -> Difference.Direction.NEUTRAL;
        };
        return new Difference(stored.field(), stored.otherValue(), stored.baseValue(),
                flipped, stored.text());
    }

    private static Difference storedDifference(
            String field, int low, int high, Map<Integer, List<Difference>> pairs) {
        List<Difference> differences = pairs.get(pairKey(low, high));
        if (differences == null) {
            return null;
        }
        for (Difference difference : differences) {
            if (field.equals(difference.field())) {
                return difference;
            }
        }
        return null;
    }

    private static BigDecimal numericValue(String field, LaptopOffer offer) {
        return switch (field) {
            case PRICE -> offer.priceWon() == null || offer.priceWon() <= 0
                    ? null : BigDecimal.valueOf(offer.priceWon());
            case WEIGHT -> offer.weightKg() == null ? null : BigDecimal.valueOf(offer.weightKg());
            case BATTERY -> offer.batteryWh() == null ? null : BigDecimal.valueOf(offer.batteryWh());
            default -> null;
        };
    }

    private static BigDecimal tolerance(String field) {
        return switch (field) {
            case PRICE -> PRICE_TOLERANCE;
            case WEIGHT -> WEIGHT_TOLERANCE;
            case BATTERY -> BATTERY_TOLERANCE;
            default -> BigDecimal.ZERO;
        };
    }

    private static boolean within(BigDecimal value, BigDecimal target, BigDecimal tolerance) {
        BigDecimal difference = value.subtract(target).abs();
        if (tolerance.signum() == 0) {
            return difference.signum() == 0;
        }
        return difference.compareTo(tolerance) < 0;
    }

    private static int participantCount(BigDecimal[] values) {
        int count = 0;
        for (BigDecimal value : values) {
            if (value != null) {
                count++;
            }
        }
        return count;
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

    private static int pairKey(int low, int high) {
        return low * 100 + high;
    }
}
