package going9.laptopgg.recommendation;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;

final class Relaxations {
    private Relaxations() {
    }

    static List<Relaxation> findForNoResult(
            BuyerNeeds needs,
            List<LaptopOffer> offers,
            Instant now,
            EnginePolicy policy
    ) {
        List<Relaxation> result = new ArrayList<>();
        List<LaptopOffer> safeOffers = offers == null ? List.of() : offers;

        addAllowedOs(needs, safeOffers, now, policy, result, OsChoice.WINDOWS_SELF_INSTALL,
                Relaxation.Kind.ALLOW_SELF_INSTALL);
        addDropSecondaryPurpose(needs, safeOffers, now, policy, result);
        addBudget(needs, safeOffers, now, policy, result);
        addSelfInstallAndRaiseBudget(needs, safeOffers, now, policy, result);
        addAllowedOs(needs, safeOffers, now, policy, result, OsChoice.MACOS,
                Relaxation.Kind.ALLOW_MACOS);
        addRaiseWeight(needs, safeOffers, now, policy, result);
        addDropRamUpgrade(needs, safeOffers, now, policy, result);
        addLowerRam(needs, safeOffers, now, policy, result);
        addLowerStorage(needs, safeOffers, now, policy, result);
        addWidenScreen(needs, safeOffers, now, policy, result);

        return result.size() <= 3 ? List.copyOf(result) : List.copyOf(result.subList(0, 3));
    }

    private static void addDropSecondaryPurpose(
            BuyerNeeds needs,
            List<LaptopOffer> offers,
            Instant now,
            EnginePolicy policy,
            List<Relaxation> out
    ) {
        if (needs.secondaryPurposes().isEmpty()) {
            return;
        }
        Relaxation best = null;
        for (Purpose purpose : needs.secondaryPurposes().stream()
                .sorted(Comparator.comparingInt(Enum::ordinal)).toList()) {
            Set<Purpose> remaining = new HashSet<>(needs.secondaryPurposes());
            remaining.remove(purpose);
            BuyerNeeds modified = copy(needs, needs.budgetWon(), needs.carry(),
                    needs.allowedOs(), needs.required(), needs.preferred(), remaining);
            Optional<Candidate> candidate = bestCandidate(modified, offers, now, policy);
            if (candidate.isEmpty()) {
                continue;
            }
            Relaxation suggestion = new Relaxation(Relaxation.Kind.SECONDARY_PURPOSE,
                    purpose.name(), candidate.get().offer().id(), candidate.get().totalCostWon());
            if (best == null || isCheaperSuggestion(suggestion, best)) {
                best = suggestion;
            }
        }
        if (best != null) {
            out.add(best);
        }
    }

    private static boolean isCheaperSuggestion(Relaxation candidate, Relaxation current) {
        if (candidate.exampleTotalCostWon() != current.exampleTotalCostWon()) {
            return candidate.exampleTotalCostWon() < current.exampleTotalCostWon();
        }
        int candidatePurpose = Purpose.valueOf(candidate.value()).ordinal();
        int currentPurpose = Purpose.valueOf(current.value()).ordinal();
        if (candidatePurpose != currentPurpose) {
            return candidatePurpose < currentPurpose;
        }
        return candidate.exampleLaptopId() < current.exampleLaptopId();
    }

    private static void addBudget(
            BuyerNeeds needs,
            List<LaptopOffer> offers,
            Instant now,
            EnginePolicy policy,
            List<Relaxation> out
    ) {
        OfferCost cheapest = cheapestOverBudget(needs, offers, now, policy);
        if (cheapest == null || cheapest.costWon() > Integer.MAX_VALUE
                || cheapest.costWon() <= needs.budgetWon()) {
            return;
        }
        long raisedBudget = cheapest.costWon();
        BuyerNeeds modified = copy(needs, (int) raisedBudget, needs.carry(),
                needs.allowedOs(), needs.required(), needs.preferred(), needs.secondaryPurposes());
        bestCandidate(modified, offers, now, policy).ifPresent(best ->
                out.add(new Relaxation(Relaxation.Kind.RAISE_BUDGET,
                        String.valueOf(raisedBudget), best.offer().id(), best.totalCostWon())));
    }

    private static void addSelfInstallAndRaiseBudget(
            BuyerNeeds needs,
            List<LaptopOffer> offers,
            Instant now,
            EnginePolicy policy,
            List<Relaxation> out
    ) {
        if (!needs.allowedOs().contains(OsChoice.WINDOWS_PREINSTALLED)
                || needs.allowedOs().contains(OsChoice.WINDOWS_SELF_INSTALL)) {
            return;
        }
        Set<OsChoice> allowed = EnumSet.noneOf(OsChoice.class);
        allowed.addAll(needs.allowedOs());
        allowed.add(OsChoice.WINDOWS_SELF_INSTALL);
        BuyerNeeds withSelfInstall = copy(needs, needs.budgetWon(), needs.carry(), allowed,
                needs.required(), needs.preferred(), needs.secondaryPurposes());
        if (bestCandidate(withSelfInstall, offers, now, policy).isPresent()) {
            return;
        }
        OfferCost cheapest = cheapestOverBudget(withSelfInstall, offers, now, policy);
        if (cheapest == null || cheapest.costWon() > Integer.MAX_VALUE
                || Assessor.profile(cheapest.offer()).os() != OsKind.NONE) {
            return;
        }
        Relaxation raiseBudget = out.stream()
                .filter(item -> item.kind() == Relaxation.Kind.RAISE_BUDGET)
                .findFirst()
                .orElse(null);
        if (raiseBudget != null && cheapest.costWon() >= raiseBudget.exampleTotalCostWon()) {
            return;
        }
        out.add(new Relaxation(Relaxation.Kind.ALLOW_SELF_INSTALL_AND_RAISE_BUDGET,
                String.valueOf(cheapest.costWon()), cheapest.offer().id(), cheapest.costWon()));
    }

    private static OfferCost cheapestOverBudget(
            BuyerNeeds needs,
            List<LaptopOffer> offers,
            Instant now,
            EnginePolicy policy
    ) {
        OfferCost cheapest = null;
        for (LaptopOffer offer : offers) {
            if (offer == null) {
                continue;
            }
            Assessor.Profile profile = Assessor.profile(offer);
            Exclusion exclusion = Evaluator.exclusionFor(needs, offer, profile, now, policy);
            if (exclusion == Exclusion.OVER_BUDGET
                    && Evaluator.allPurposesFit(needs, profile)) {
                long cost = Evaluator.totalCost(needs, offer, profile.os(), policy);
                if (cheapest == null || cost < cheapest.costWon()
                        || (cost == cheapest.costWon() && offer.id() < cheapest.offer().id())) {
                    cheapest = new OfferCost(offer, cost);
                }
            }
        }
        return cheapest;
    }

    private static void addAllowedOs(
            BuyerNeeds needs,
            List<LaptopOffer> offers,
            Instant now,
            EnginePolicy policy,
            List<Relaxation> out,
            OsChoice extra,
            Relaxation.Kind kind
    ) {
        if (needs.allowedOs().contains(extra)) {
            return;
        }
        if (extra == OsChoice.WINDOWS_SELF_INSTALL
                && !needs.allowedOs().contains(OsChoice.WINDOWS_PREINSTALLED)) {
            return;
        }
        Set<OsChoice> allowed = EnumSet.noneOf(OsChoice.class);
        allowed.addAll(needs.allowedOs());
        allowed.add(extra);
        BuyerNeeds modified = copy(needs, needs.budgetWon(), needs.carry(), allowed,
                needs.required(), needs.preferred(), needs.secondaryPurposes());
        bestCandidate(modified, offers, now, policy).ifPresent(best ->
                out.add(new Relaxation(kind, extra.name(), best.offer().id(), best.totalCostWon())));
    }

    private static void addRaiseWeight(
            BuyerNeeds needs,
            List<LaptopOffer> offers,
            Instant now,
            EnginePolicy policy,
            List<Relaxation> out
    ) {
        relax(needs, offers, now, policy, needs.required().maxWeightKg(),
                LaptopOffer::weightKg, Direction.UP,
                (constraints, value) -> new Constraints(value, constraints.minRamGb(),
                        constraints.ramUpgradeable(), constraints.minStorageGb(),
                        constraints.minScreenInch(), constraints.maxScreenInch()))
                .ifPresent(relaxed -> out.add(new Relaxation(Relaxation.Kind.RAISE_WEIGHT,
                        Numbers.compact(relaxed.value()), relaxed.best().offer().id(),
                        relaxed.best().totalCostWon())));
    }

    private static void addDropRamUpgrade(
            BuyerNeeds needs,
            List<LaptopOffer> offers,
            Instant now,
            EnginePolicy policy,
            List<Relaxation> out
    ) {
        if (!Boolean.TRUE.equals(needs.required().ramUpgradeable())) {
            return;
        }
        Constraints changed = new Constraints(needs.required().maxWeightKg(),
                needs.required().minRamGb(), null, needs.required().minStorageGb(),
                needs.required().minScreenInch(), needs.required().maxScreenInch());
        BuyerNeeds modified = copy(needs, needs.budgetWon(), needs.carry(),
                needs.allowedOs(), changed, needs.preferred(), needs.secondaryPurposes());
        bestCandidate(modified, offers, now, policy).ifPresent(best ->
                out.add(new Relaxation(Relaxation.Kind.DROP_RAM_UPGRADE,
                        "false", best.offer().id(), best.totalCostWon())));
    }

    private static void addLowerRam(
            BuyerNeeds needs,
            List<LaptopOffer> offers,
            Instant now,
            EnginePolicy policy,
            List<Relaxation> out
    ) {
        relax(needs, offers, now, policy, needs.required().minRamGb(),
                LaptopOffer::ramGb, Direction.DOWN,
                (constraints, value) -> new Constraints(constraints.maxWeightKg(), value,
                        constraints.ramUpgradeable(), constraints.minStorageGb(),
                        constraints.minScreenInch(), constraints.maxScreenInch()))
                .ifPresent(relaxed -> out.add(new Relaxation(Relaxation.Kind.LOWER_RAM,
                        String.valueOf(relaxed.value()), relaxed.best().offer().id(),
                        relaxed.best().totalCostWon())));
    }

    private static void addLowerStorage(
            BuyerNeeds needs,
            List<LaptopOffer> offers,
            Instant now,
            EnginePolicy policy,
            List<Relaxation> out
    ) {
        relax(needs, offers, now, policy, needs.required().minStorageGb(),
                LaptopOffer::storageGb, Direction.DOWN,
                (constraints, value) -> new Constraints(constraints.maxWeightKg(),
                        constraints.minRamGb(), constraints.ramUpgradeable(), value,
                        constraints.minScreenInch(), constraints.maxScreenInch()))
                .ifPresent(relaxed -> out.add(new Relaxation(Relaxation.Kind.LOWER_STORAGE,
                        String.valueOf(relaxed.value()), relaxed.best().offer().id(),
                        relaxed.best().totalCostWon())));
    }

    private static void addWidenScreen(
            BuyerNeeds needs,
            List<LaptopOffer> offers,
            Instant now,
            EnginePolicy policy,
            List<Relaxation> out
    ) {
        Integer currentMin = needs.required().minScreenInch();
        Integer currentMax = needs.required().maxScreenInch();
        if (currentMin == null && currentMax == null) {
            return;
        }
        ScreenChoice lower = lowerScreen(needs, offers, now, policy, currentMin, currentMax);
        ScreenChoice upper = upperScreen(needs, offers, now, policy, currentMin, currentMax);
        if (lower != null && upper != null) {
            out.add(lower.delta() <= upper.delta() ? lower.relaxation() : upper.relaxation());
        } else if (lower != null) {
            out.add(lower.relaxation());
        } else if (upper != null) {
            out.add(upper.relaxation());
        }
    }

    private static ScreenChoice lowerScreen(
            BuyerNeeds needs,
            List<LaptopOffer> offers,
            Instant now,
            EnginePolicy policy,
            Integer currentMin,
            Integer currentMax
    ) {
        return relax(needs, offers, now, policy, currentMin, LaptopOffer::screenInch,
                Direction.DOWN,
                (constraints, value) -> new Constraints(constraints.maxWeightKg(),
                        constraints.minRamGb(), constraints.ramUpgradeable(),
                        constraints.minStorageGb(), value, constraints.maxScreenInch()))
                .map(relaxed -> new ScreenChoice((double) currentMin - relaxed.value(),
                        new Relaxation(Relaxation.Kind.WIDEN_SCREEN, String.valueOf(relaxed.value()),
                                relaxed.best().offer().id(), relaxed.best().totalCostWon())))
                .orElse(null);
    }

    private static ScreenChoice upperScreen(
            BuyerNeeds needs,
            List<LaptopOffer> offers,
            Instant now,
            EnginePolicy policy,
            Integer currentMin,
            Integer currentMax
    ) {
        return relax(needs, offers, now, policy, currentMax, LaptopOffer::screenInch,
                Direction.UP,
                (constraints, value) -> new Constraints(constraints.maxWeightKg(),
                        constraints.minRamGb(), constraints.ramUpgradeable(),
                        constraints.minStorageGb(), constraints.minScreenInch(), value))
                .map(relaxed -> new ScreenChoice((double) relaxed.value() - currentMax,
                        new Relaxation(Relaxation.Kind.WIDEN_SCREEN, String.valueOf(relaxed.value()),
                                relaxed.best().offer().id(), relaxed.best().totalCostWon())))
                .orElse(null);
    }

    private static <T extends Number> Optional<Relaxed<T>> relax(
            BuyerNeeds needs,
            List<LaptopOffer> offers,
            Instant now,
            EnginePolicy policy,
            T current,
            Function<LaptopOffer, T> valueOf,
            Direction direction,
            BiFunction<Constraints, T, Constraints> condition
    ) {
        if (current == null) {
            return Optional.empty();
        }
        BuyerNeeds without = copy(needs, needs.budgetWon(), needs.carry(), needs.allowedOs(),
                condition.apply(needs.required(), null), needs.preferred(),
                needs.secondaryPurposes());
        T nearest = null;
        for (LaptopOffer offer : offers) {
            if (offer == null) {
                continue;
            }
            T value = valueOf.apply(offer);
            if (value == null || !direction.beyond(value.doubleValue(), current.doubleValue())) {
                continue;
            }
            Assessor.Profile profile = Assessor.profile(offer);
            if (Evaluator.exclusionFor(without, offer, profile, now, policy) == null
                    && (nearest == null
                            || direction.closer(value.doubleValue(), nearest.doubleValue()))) {
                nearest = value;
            }
        }
        if (nearest == null) {
            return Optional.empty();
        }
        T relaxedValue = nearest;
        BuyerNeeds modified = copy(needs, needs.budgetWon(), needs.carry(), needs.allowedOs(),
                condition.apply(needs.required(), relaxedValue), needs.preferred(),
                needs.secondaryPurposes());
        return bestCandidate(modified, offers, now, policy)
                .map(best -> new Relaxed<>(relaxedValue, best));
    }

    private enum Direction {
        UP {
            @Override
            boolean beyond(double value, double current) {
                return value > current + 1e-9;
            }

            @Override
            boolean closer(double candidate, double best) {
                return candidate < best;
            }
        },
        DOWN {
            @Override
            boolean beyond(double value, double current) {
                return value < current - 1e-9;
            }

            @Override
            boolean closer(double candidate, double best) {
                return candidate > best;
            }
        };

        abstract boolean beyond(double value, double current);

        abstract boolean closer(double candidate, double best);
    }

    private record Relaxed<T extends Number>(T value, Candidate best) {
    }

    private static Optional<Candidate> bestCandidate(
            BuyerNeeds needs,
            List<LaptopOffer> offers,
            Instant now,
            EnginePolicy policy
    ) {
        return Evaluator.best(Evaluator.evaluate(needs, offers, now, policy).candidates());
    }

    static BuyerNeeds copy(
            BuyerNeeds needs,
            int budgetWon,
            Carry carry,
            Set<OsChoice> allowedOs,
            Constraints required,
            Constraints preferred,
            Set<Purpose> secondaryPurposes
    ) {
        return new BuyerNeeds(
                budgetWon,
                needs.primaryPurpose(),
                secondaryPurposes,
                carry,
                allowedOs,
                needs.hasWindowsLicense(),
                needs.priority(),
                needs.carryCharger(),
                required,
                preferred);
    }

    private record ScreenChoice(double delta, Relaxation relaxation) {
    }

    private record OfferCost(LaptopOffer offer, long costWon) {
    }
}
