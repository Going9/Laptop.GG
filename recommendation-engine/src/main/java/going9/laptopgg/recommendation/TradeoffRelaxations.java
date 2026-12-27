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
            if (item.type() == Preferences.Type.SNAPDRAGON) {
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
                    value = item.key().startsWith("preferred:")
                            ? item.key().substring("preferred:".length()) : item.key();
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
                    needs.required(), needs.preferred(), needs.secondaryPurposes());
            case SECONDARY -> {
                Purpose purpose = Purpose.valueOf(item.target());
                Set<Purpose> secondary = new LinkedHashSet<>(needs.secondaryPurposes());
                secondary.remove(purpose);
                yield Relaxations.copy(needs, needs.budgetWon(), needs.carry(), needs.allowedOs(),
                        needs.required(), needs.preferred(), secondary);
            }
            case PREFERRED -> {
                Constraints p = needs.preferred();
                String field = item.key().substring("preferred:".length());
                Constraints changed = switch (field) {
                    case "maxWeightKg" -> new Constraints(null, p.minRamGb(), p.ramUpgradeable(),
                            p.minStorageGb(), p.minScreenInch(), p.maxScreenInch());
                    case "minRamGb" -> new Constraints(p.maxWeightKg(), null, p.ramUpgradeable(),
                            p.minStorageGb(), p.minScreenInch(), p.maxScreenInch());
                    case "ramUpgradeable" -> new Constraints(p.maxWeightKg(), p.minRamGb(), null,
                            p.minStorageGb(), p.minScreenInch(), p.maxScreenInch());
                    case "minStorageGb" -> new Constraints(p.maxWeightKg(), p.minRamGb(),
                            p.ramUpgradeable(), null, p.minScreenInch(), p.maxScreenInch());
                    case "minScreenInch" -> new Constraints(p.maxWeightKg(), p.minRamGb(),
                            p.ramUpgradeable(), p.minStorageGb(), null, p.maxScreenInch());
                    case "maxScreenInch" -> new Constraints(p.maxWeightKg(), p.minRamGb(),
                            p.ramUpgradeable(), p.minStorageGb(), p.minScreenInch(), null);
                    default -> null;
                };
                yield changed == null ? null
                        : Relaxations.copy(needs, needs.budgetWon(), needs.carry(), needs.allowedOs(),
                        needs.required(), changed, needs.secondaryPurposes());
            }
            case SNAPDRAGON -> needs;
        };
    }

    private record Choice(Relaxation relaxation, long savings) {
    }
}
