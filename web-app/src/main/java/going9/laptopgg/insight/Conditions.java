package going9.laptopgg.insight;

import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Purpose;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public record Conditions(Purpose purpose, Integer budgetWon, Carry carry, Set<OsChoice> os) {
    public static final int BUDGET_STEP_WON = 100_000;
    public static final int MAX_BUDGET_BAND = 500;

    public Conditions {
        EnumSet<OsChoice> copy = EnumSet.noneOf(OsChoice.class);
        if (os != null) {
            for (OsChoice choice : os) {
                if (choice != null) {
                    copy.add(choice);
                }
            }
        }
        os = Collections.unmodifiableSet(copy);
    }

    public static Conditions none() {
        return new Conditions(null, null, null, Set.of());
    }

    public int budgetBand() {
        return budgetBand(budgetWon);
    }

    public static int budgetBand(Integer budgetWon) {
        if (budgetWon == null || budgetWon <= 0) {
            return 0;
        }
        long band = ((long) budgetWon + BUDGET_STEP_WON - 1) / BUDGET_STEP_WON;
        return (int) Math.min(MAX_BUDGET_BAND, band);
    }

    public static long budgetUpperWon(int budgetBand) {
        return (long) Math.max(0, budgetBand) * BUDGET_STEP_WON;
    }

    public String osKey() {
        return os.stream().map(Enum::name).collect(Collectors.joining(","));
    }

    public String purposeKey() {
        return purpose == null ? "" : purpose.name();
    }

    public String carryKey() {
        return carry == null ? "" : carry.name();
    }

    public boolean hasOs(OsChoice choice) {
        return os.contains(Objects.requireNonNull(choice));
    }
}
