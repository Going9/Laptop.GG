package going9.laptopgg.recommendation;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

final class TradeoffRelaxations {
    private static final long CHEAPER_TRADEOFF_WON = 50_000L;

    private TradeoffRelaxations() {
    }

    static Optional<Relaxation> findCheaperTradeoff(
            BuyerNeeds needs,
            Candidate best,
            Candidate alternative,
            List<LaptopOffer> offers,
            Instant now,
            EnginePolicy policy
    ) {
        long baselineCost = alternative == null
                ? best.totalCostWon() : Math.min(best.totalCostWon(), alternative.totalCostWon());
        List<Choice> choices = new ArrayList<>();
        List<Preferences.Item> items = best.preferences();
        for (Preferences.Item item : items) {
            if (!item.satisfied()) {
                continue;
            }
            // Snapdragon preference cannot be expressed as a web condition, so never propose waiving it.
            if (item.type() == Preferences.Type.SNAPDRAGON
                    || item.type() == Preferences.Type.CATEGORY_PREFERRED) {
                continue;
            }
            BuyerNeeds modified = waive(needs, item);
            if (modified == null) {
                continue;
            }
            Optional<Candidate> relaxedBest = Evaluator.best(
                    Evaluator.evaluate(modified, offers, now, policy).candidates());
            if (relaxedBest.isEmpty()) {
                continue;
            }
            Candidate candidate = relaxedBest.get();
            if (candidate.offer().id() == best.offer().id()) {
                continue;
            }
            long savings = baselineCost - candidate.totalCostWon();
            if (savings < CHEAPER_TRADEOFF_WON) {
                continue;
            }
            if (Evaluator.fitStrength(candidate.primaryFit()) < Evaluator.fitStrength(best.primaryFit())) {
                continue;
            }
            Relaxation.Kind kind;
            String value;
            switch (item.type()) {
                case CARRY_WEIGHT -> {
                    kind = Relaxation.Kind.HEAVIER;
                    value = candidate.offer().weightKg() == null
                            ? "HOME" : Numbers.compact(candidate.offer().weightKg());
                }
                case SECONDARY -> {
                    kind = Relaxation.Kind.SECONDARY_PURPOSE;
                    value = item.target();
                }
                case PREFERRED -> {
                    kind = Relaxation.Kind.PREFERRED_CONDITION;
                    value = item.condition() == null ? item.key() : item.condition().key();
                }
                default -> throw new IllegalStateException("Unhandled preference type");
            }
            choices.add(new Choice(
                    new Relaxation(kind, value, candidate.offer().id(), candidate.totalCostWon()),
                    savings));
        }
        return choices.stream()
                .sorted(Comparator.comparingLong((Choice c) -> c.savings()).reversed()
                        .thenComparingInt(c -> c.relaxation().kind().ordinal())
                        .thenComparing(c -> c.relaxation().value())
                        .thenComparingLong(c -> c.relaxation().exampleLaptopId()))
                .map(Choice::relaxation)
                .findFirst();
    }

    private static BuyerNeeds waive(BuyerNeeds needs, Preferences.Item item) {
        return switch (item.type()) {
            case CARRY_WEIGHT -> needs.carry() == Carry.HOME ? null
                    : Relaxations.copy(needs, needs.budgetWon(), Carry.HOME, needs.allowedOs(),
                    needs.required(), needs.preferred(), needs.categoryPreferred(),
                    needs.secondaryPurposes());
            case SECONDARY -> {
                Purpose purpose = Purpose.valueOf(item.target());
                Set<Purpose> secondary = new LinkedHashSet<>(needs.secondaryPurposes());
                secondary.remove(purpose);
                yield Relaxations.copy(needs, needs.budgetWon(), needs.carry(), needs.allowedOs(),
                        needs.required(), needs.preferred(), needs.categoryPreferred(), secondary);
            }
            case PREFERRED -> {
                if (item.condition() == null) {
                    yield null;
                }
                Conditions changed = needs.preferred().without(item.condition());
                yield Relaxations.copy(needs, needs.budgetWon(), needs.carry(), needs.allowedOs(),
                        needs.required(), changed, needs.categoryPreferred(), needs.secondaryPurposes());
            }
            case CATEGORY_PREFERRED -> needs;
            case SNAPDRAGON -> needs;
        };
    }

    private record Choice(Relaxation relaxation, long savings) {
    }
}
