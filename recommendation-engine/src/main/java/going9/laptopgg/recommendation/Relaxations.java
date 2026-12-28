package going9.laptopgg.recommendation;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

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
        addConditionRelaxations(needs, safeOffers, now, policy, result);
        addAllowedOs(needs, safeOffers, now, policy, result, OsChoice.MACOS,
                Relaxation.Kind.ALLOW_MACOS);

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
                    needs.allowedOs(), needs.required(), needs.preferred(), needs.categoryPreferred(),
                    remaining);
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
                needs.allowedOs(), needs.required(), needs.preferred(), needs.categoryPreferred(),
                needs.secondaryPurposes());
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
                needs.required(), needs.preferred(), needs.categoryPreferred(), needs.secondaryPurposes());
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
                needs.required(), needs.preferred(), needs.categoryPreferred(), needs.secondaryPurposes());
        bestCandidate(modified, offers, now, policy).ifPresent(best ->
                out.add(new Relaxation(kind, extra.name(), best.offer().id(), best.totalCostWon())));
    }

    private static void addConditionRelaxations(
            BuyerNeeds needs,
            List<LaptopOffer> offers,
            Instant now,
            EnginePolicy policy,
            List<Relaxation> out
    ) {
        List<ConditionRelaxation> relaxations = new ArrayList<>();
        for (Map.Entry<Condition, Object> entry : needs.required().entries()) {
            ConditionRelaxation relaxed = relaxCondition(
                    needs, entry.getKey(), entry.getValue(), offers, now, policy);
            if (relaxed != null) {
                relaxations.add(relaxed);
            }
        }
        relaxations.sort(Comparator
                .comparingDouble(ConditionRelaxation::changeRatio)
                .thenComparingInt(item -> item.relaxation().condition().ordinal())
                .thenComparing(item -> item.relaxation().value())
                .thenComparingLong(item -> item.relaxation().exampleLaptopId()));
        for (ConditionRelaxation relaxed : relaxations) {
            out.add(relaxed.relaxation());
        }
    }

    private static ConditionRelaxation relaxCondition(
            BuyerNeeds needs,
            Condition condition,
            Object current,
            List<LaptopOffer> offers,
            Instant now,
            EnginePolicy policy
    ) {
        Conditions withoutRequired = needs.required().without(condition);
        BuyerNeeds without = copy(needs, needs.budgetWon(), needs.carry(), needs.allowedOs(),
                withoutRequired, needs.preferred(), needs.categoryPreferred(), needs.secondaryPurposes());

        if (condition.direction() == Condition.Direction.MIN
                || condition.direction() == Condition.Direction.MAX) {
            if (!(current instanceof Number)) {
                return null;
            }
            Object nearest = null;
            double nearestDelta = Double.POSITIVE_INFINITY;
            long nearestId = Long.MAX_VALUE;
            for (LaptopOffer offer : offers) {
                if (offer == null) {
                    continue;
                }
                Assessor.Profile profile = Assessor.profile(offer);
                if (Evaluator.exclusionFor(without, offer, profile, now, policy) != null) {
                    continue;
                }
                Object actual = condition.read(offer, profile);
                if (!(actual instanceof Number) || condition.satisfied(current, actual)) {
                    continue;
                }
                double delta = Math.abs(((Number) actual).doubleValue()
                        - ((Number) current).doubleValue());
                if (delta < nearestDelta - 1e-9
                        || (Math.abs(delta - nearestDelta) <= 1e-9 && offer.id() < nearestId)) {
                    nearest = actual;
                    nearestDelta = delta;
                    nearestId = offer.id();
                }
            }
            if (nearest == null) {
                return null;
            }
            Conditions changed = needs.required().with(condition, nearest);
            BuyerNeeds modified = copy(needs, needs.budgetWon(), needs.carry(), needs.allowedOs(),
                    changed, needs.preferred(), needs.categoryPreferred(), needs.secondaryPurposes());
            Optional<Candidate> best = bestCandidate(modified, offers, now, policy);
            if (best.isEmpty()) {
                return null;
            }
            Candidate candidate = best.get();
            return new ConditionRelaxation(
                    new Relaxation(Relaxation.Kind.CONDITION, condition.format(nearest),
                            candidate.offer().id(), candidate.totalCostWon(), condition),
                    changeRatio(current, nearest));
        }

        Candidate chosen = bestFailingCandidate(without, condition, current, offers, now, policy);
        if (chosen == null) {
            return null;
        }
        Object actual = condition.read(chosen.offer(), chosen.profile());
        if (actual == null) {
            return null;
        }
        Conditions changedRequired = needs.required();
        Object newValue = actual;
        if (condition.direction() == Condition.Direction.INCLUDE) {
            LinkedHashSet<Manufacturer> brands = brandSet(current);
            if (actual instanceof Manufacturer manufacturer) {
                brands.add(manufacturer);
            } else {
                return null;
            }
            newValue = brands;
            changedRequired = changedRequired.with(condition, newValue);
        } else if (condition.direction() == Condition.Direction.EXCLUDE) {
            LinkedHashSet<Manufacturer> brands = brandSet(current);
            if (actual instanceof Manufacturer manufacturer) {
                brands.remove(manufacturer);
            } else {
                return null;
            }
            newValue = brands;
            changedRequired = brands.isEmpty()
                    ? changedRequired.without(condition)
                    : changedRequired.with(condition, newValue);
        } else {
            changedRequired = changedRequired.with(condition, newValue);
        }
        BuyerNeeds modified = copy(needs, needs.budgetWon(), needs.carry(), needs.allowedOs(),
                changedRequired, needs.preferred(), needs.categoryPreferred(), needs.secondaryPurposes());
        Optional<Candidate> best = bestCandidate(modified, offers, now, policy);
        if (best.isEmpty()) {
            return null;
        }
        Candidate candidate = best.get();
        return new ConditionRelaxation(
                new Relaxation(Relaxation.Kind.CONDITION, condition.format(newValue),
                        candidate.offer().id(), candidate.totalCostWon(), condition),
                changeRatio(current, newValue));
    }

    private static Candidate bestFailingCandidate(
            BuyerNeeds without,
            Condition condition,
            Object current,
            List<LaptopOffer> offers,
            Instant now,
            EnginePolicy policy
    ) {
        Candidate best = null;
        for (LaptopOffer offer : offers) {
            if (offer == null) {
                continue;
            }
            Assessor.Profile profile = Assessor.profile(offer);
            if (Evaluator.exclusionFor(without, offer, profile, now, policy) != null) {
                continue;
            }
            Object actual = condition.read(offer, profile);
            if (actual == null || condition.satisfied(current, actual)) {
                continue;
            }
            Candidate candidate = Evaluator.toCandidate(without, offer, profile, policy, false);
            if (best == null || Evaluator.PICK_ORDER.compare(candidate, best) < 0) {
                best = candidate;
            }
        }
        return best;
    }

    private static LinkedHashSet<Manufacturer> brandSet(Object value) {
        LinkedHashSet<Manufacturer> result = new LinkedHashSet<>();
        if (value instanceof Collection<?> collection) {
            for (Object item : collection) {
                Object normalized = normalizeManufacturer(item);
                if (normalized instanceof Manufacturer manufacturer) {
                    result.add(manufacturer);
                }
            }
        } else if (normalizeManufacturer(value) instanceof Manufacturer manufacturer) {
            result.add(manufacturer);
        }
        return result;
    }

    private static Object normalizeManufacturer(Object value) {
        if (value instanceof Manufacturer manufacturer) {
            return manufacturer;
        }
        if (value instanceof String text) {
            return Manufacturer.fromText(text).orElse(null);
        }
        return null;
    }

    private static double changeRatio(Object current, Object changed) {
        if (current instanceof Number && changed instanceof Number) {
            double original = ((Number) current).doubleValue();
            if (Math.abs(original) <= 1e-9) {
                return 1.0;
            }
            return Math.abs(((Number) changed).doubleValue() - original) / Math.abs(original);
        }
        return 1.0;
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
            Conditions required,
            Conditions preferred,
            Conditions categoryPreferred,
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
                preferred,
                categoryPreferred,
                needs.asWeight());
    }

    static BuyerNeeds copy(
            BuyerNeeds needs,
            int budgetWon,
            Carry carry,
            Set<OsChoice> allowedOs,
            Conditions required,
            Conditions preferred,
            Set<Purpose> secondaryPurposes
    ) {
        return copy(needs, budgetWon, carry, allowedOs, required, preferred,
                needs.categoryPreferred(), secondaryPurposes);
    }

    private record ConditionRelaxation(Relaxation relaxation, double changeRatio) {
    }

    private record OfferCost(LaptopOffer offer, long costWon) {
    }
}
