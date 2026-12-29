package going9.laptopgg.recommendation;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class Evaluator {
    static final Comparator<Candidate> PICK_ORDER = Comparator
            .comparingDouble((Candidate c) -> -c.matchScore().score())
            .thenComparingLong(Candidate::totalCostWon)
            .thenComparing((Candidate c) -> c.offer().priceCheckedAt(), Comparator.reverseOrder())
            .thenComparingLong(c -> c.offer().id());

    private static final Set<Purpose> GRAPHICS_PURPOSES = EnumSet.of(
            Purpose.LIGHT_GAME, Purpose.HEAVY_GAME, Purpose.VIDEO_EDIT, Purpose.CAD_3D);
    private static final double CHEAPER_RATIO = .88;
    private static final double CHEAPER_SCORE_GAP = 14;
    private static final double OTHER_SCORE_GAP = 7;
    private static final double CHEAPER_SAVING_WEIGHT = 25;
    private static final double SERVICE_SCORE_GAP = 10;
    private static final double HIGH_SERVICE_SCORE_GAP = 12;
    private static final int SERVICE_A_AS_GRADE = 3;
    private static final int SERVICE_MAX_B_AS_GRADE = 2;

    private Evaluator() {
    }

    static Outcome evaluate(BuyerNeeds needs, List<LaptopOffer> offers, Instant now, EnginePolicy policy) {
        return evaluate(needs, offers, now, policy, false);
    }

    static Outcome evaluate(
            BuyerNeeds needs,
            List<LaptopOffer> offers,
            Instant now,
            EnginePolicy policy,
            boolean ignoreSnapdragonPreference
    ) {
        List<Candidate> candidates = new ArrayList<>();
        Map<Exclusion, Integer> excluded = new EnumMap<>(Exclusion.class);
        if (offers != null) {
            for (LaptopOffer offer : offers) {
                if (offer == null) {
                    continue;
                }
                Assessor.Profile profile = Assessor.profile(offer);
                Exclusion exclusion = exclusionFor(needs, offer, profile, now, policy);
                if (exclusion != null) {
                    excluded.merge(exclusion, 1, Integer::sum);
                } else {
                    candidates.add(toCandidate(needs, offer, profile, policy, ignoreSnapdragonPreference));
                }
            }
        }
        return new Outcome(List.copyOf(candidates), Map.copyOf(excluded));
    }

    static Candidate toCandidate(
            BuyerNeeds needs,
            LaptopOffer offer,
            Assessor.Profile profile,
            EnginePolicy policy,
            boolean ignoreSnapdragonPreference
    ) {
        long cost = totalCost(needs, offer, profile.os(), policy);
        boolean unknownWindows = windowsCostUnknown(needs, profile.os(), policy);
        List<Preferences.Item> preferences = Preferences.items(
                needs, offer, profile, !ignoreSnapdragonPreference);
        return new Candidate(
                offer,
                profile,
                cost,
                unknownWindows,
                profile.assessment().fits().getOrDefault(needs.primaryPurpose(), Fit.UNKNOWN),
                preferences,
                Preferences.mismatches(preferences),
                MatchScore.of(needs, offer, profile, cost));
    }

    static Exclusion exclusionFor(
            BuyerNeeds needs,
            LaptopOffer offer,
            Assessor.Profile profile,
            Instant now,
            EnginePolicy policy
    ) {
        if (!offer.active() || !AffiliateLinks.isPartnerLink(offer.affiliateUrl())) {
            return Exclusion.NOT_LINKED;
        }
        if (!AffiliateLinks.identifiesOption(offer.sourceProductUrl())) {
            return Exclusion.OPTION_UNVERIFIED;
        }
        if (offer.offerStatus() != OfferStatus.AVAILABLE) {
            return Exclusion.NOT_AVAILABLE;
        }
        if (!isPriceFresh(offer, now, policy)) {
            return Exclusion.STALE_PRICE;
        }
        if (!profile.assessment().specIssues().isEmpty()) {
            return Exclusion.SPEC_HELD;
        }
        Exclusion required = Requirements.firstIssue(needs.required(), offer, profile);
        if (required != null) {
            return required;
        }
        if (needs.carry() == Carry.DAILY && offer.weightKg() == null) {
            return Exclusion.REQUIRED_UNKNOWN;
        }
        if (!OsKind.accepts(profile.os(), needs.allowedOs())) {
            return Exclusion.OS_MISMATCH;
        }
        if (totalCost(needs, offer, profile.os(), policy) > needs.budgetWon()) {
            return Exclusion.OVER_BUDGET;
        }
        return purposeExclusion(needs, profile);
    }

    static boolean allPurposesFit(BuyerNeeds needs, Assessor.Profile profile) {
        return purposeExclusion(needs, profile) == null;
    }

    private static Exclusion purposeExclusion(BuyerNeeds needs, Assessor.Profile profile) {
        Exclusion primary = purposeExclusion(profile, needs.primaryPurpose());
        if (primary != null) {
            return primary;
        }
        for (Purpose purpose : needs.secondaryPurposes().stream()
                .sorted(Comparator.comparingInt(Enum::ordinal)).toList()) {
            Exclusion secondary = purposeExclusion(profile, purpose);
            if (secondary != null) {
                return secondary;
            }
        }
        return null;
    }

    private static Exclusion purposeExclusion(Assessor.Profile profile, Purpose purpose) {
        Fit fit = profile.assessment().fits().getOrDefault(purpose, Fit.UNKNOWN);
        return switch (fit) {
            case UNKNOWN -> Exclusion.PURPOSE_UNKNOWN;
            case INSUFFICIENT -> Exclusion.PURPOSE_INSUFFICIENT;
            case POSSIBLE, SUFFICIENT -> null;
        };
    }

    static boolean isPriceFresh(LaptopOffer offer, Instant now, EnginePolicy policy) {
        if (offer.priceWon() == null || offer.priceWon() <= 0 || offer.priceCheckedAt() == null || now == null) {
            return false;
        }
        if (offer.priceCheckedAt().isAfter(now)) {
            return false;
        }
        Duration age = Duration.between(offer.priceCheckedAt(), now);
        return age.compareTo(policy.priceMaxAge()) <= 0;
    }

    static long totalCost(BuyerNeeds needs, LaptopOffer offer, OsKind os, EnginePolicy policy) {
        long base = offer.priceWon() == null ? 0L : offer.priceWon();
        if (os == OsKind.NONE && !needs.hasWindowsLicense() && policy.windowsLicenseWon() != null) {
            return base + policy.windowsLicenseWon();
        }
        return base;
    }

    static boolean windowsCostUnknown(BuyerNeeds needs, OsKind os, EnginePolicy policy) {
        return os == OsKind.NONE && !needs.hasWindowsLicense() && policy.windowsLicenseWon() == null;
    }

    static Optional<Candidate> best(List<Candidate> candidates) {
        return candidates.stream().min(PICK_ORDER);
    }

    static Optional<Alternative> findAlternative(
            BuyerNeeds needs,
            Candidate a,
            List<Candidate> candidates
    ) {
        List<Candidate> ranked = new ArrayList<>(candidates);
        ranked.sort(PICK_ORDER);
        Candidate best = null;
        BenefitKind bestKind = null;
        double bestObjective = Double.NEGATIVE_INFINITY;
        boolean prioritizeService = needs.asWeight() == AsWeight.HIGH
                && asGrade(a.offer()) != null && asGrade(a.offer()) == SERVICE_A_AS_GRADE;
        int passes = prioritizeService ? 3 : 2;
        boolean prioritizeLight = needs.carry() == Carry.DAILY && a.offer().weightKg() != null
                && Preferences.isHeavyWeight(a.offer().weightKg());
        List<Candidate> light = prioritizeLight ? ranked.stream()
                .filter(c -> c != a && c.offer().weightKg() != null && c.offer().weightKg() < 2)
                .filter(c -> !c.profile().snapdragon() || a.profile().snapdragon())
                .toList() : List.of();
        for (List<Candidate> pool : prioritizeLight ? List.of(light, ranked) : List.of(ranked)) {
            for (int pass = 0; pass < passes && best == null; pass++) {
                for (Candidate candidate : pool) {
                    if (candidate == a) {
                        continue;
                    }
                    Double aWeight = a.offer().weightKg();
                    Double candidateWeight = candidate.offer().weightKg();
                    if (needs.carry() == Carry.DAILY && aWeight != null && candidateWeight != null
                            && candidateWeight >= 2 && candidateWeight > aWeight) {
                        continue;
                    }
                    if (candidate.profile().snapdragon() && !a.profile().snapdragon()) {
                        continue;
                    }
                    if (prioritizeService && pass == 0) {
                        if (!isHighServiceCandidate(a, candidate)) {
                            continue;
                        }
                        double objective = candidate.matchScore().score();
                        if (objective > bestObjective) {
                            bestObjective = objective;
                            best = candidate;
                            bestKind = BenefitKind.SERVICE;
                        }
                        continue;
                    }
                    int kindPass = prioritizeService ? pass - 1 : pass;
                    BenefitKind kind = alternativeKind(needs, a, candidate);
                    if (kind == null || (kindPass == 0) != (kind == BenefitKind.CHEAPER)) {
                        continue;
                    }
                    double objective = candidate.matchScore().score()
                            + (kindPass == 0 ? CHEAPER_SAVING_WEIGHT
                            * (1 - (double) candidate.totalCostWon() / a.totalCostWon()) : 0);
                    if (objective > bestObjective) {
                        bestObjective = objective;
                        best = candidate;
                        bestKind = kind;
                    }
                }
            }
            if (best != null) {
                break;
            }
            if (pool == light) {
                Optional<Candidate> fallback = light.stream()
                        .filter(c -> c.matchScore().score() >= a.matchScore().score() - CHEAPER_SCORE_GAP)
                        .min(PICK_ORDER);
                if (fallback.isPresent()) {
                    return Optional.of(new Alternative(fallback.get(), BenefitKind.LIGHTER));
                }
            }
        }
        return best == null ? Optional.empty() : Optional.of(new Alternative(best, bestKind));
    }

    private static boolean isHighServiceCandidate(Candidate a, Candidate b) {
        Integer aGrade = asGrade(a.offer());
        Integer bGrade = asGrade(b.offer());
        return aGrade != null && aGrade == SERVICE_A_AS_GRADE
                && bGrade != null && bGrade <= SERVICE_MAX_B_AS_GRADE
                && b.matchScore().score() >= a.matchScore().score() - HIGH_SERVICE_SCORE_GAP;
    }

    static BenefitKind alternativeKind(BuyerNeeds needs, Candidate a, Candidate b) {
        double aCost = a.totalCostWon();
        double bCost = b.totalCostWon();
        double aScore = a.matchScore().score();
        double bScore = b.matchScore().score();
        if (needs.asWeight() == AsWeight.HIGH && isHighServiceCandidate(a, b)) {
            return BenefitKind.SERVICE;
        }
        if (bCost <= aCost * CHEAPER_RATIO && bScore >= aScore - CHEAPER_SCORE_GAP) {
            return BenefitKind.CHEAPER;
        }
        if (needs.asWeight() == AsWeight.NORMAL
                && asGrade(a.offer()) != null && asGrade(a.offer()) == SERVICE_A_AS_GRADE
                && asGrade(b.offer()) != null && asGrade(b.offer()) <= SERVICE_MAX_B_AS_GRADE
                && Math.abs(aScore - bScore) <= SERVICE_SCORE_GAP) {
            return BenefitKind.SERVICE;
        }
        if (bScore < aScore - OTHER_SCORE_GAP) {
            return null;
        }
        LaptopOffer x = a.offer();
        LaptopOffer y = b.offer();
        if (needs.carry() != Carry.HOME && x.weightKg() != null && y.weightKg() != null
                && y.weightKg() <= x.weightKg() - (needs.carry() == Carry.DAILY ? .2 : .3)) {
            return BenefitKind.LIGHTER;
        }
        if (anyGraphicsPurpose(needs)
                && b.matchScore().gpu() >= 1.2 * a.matchScore().gpu()) {
            return BenefitKind.FASTER;
        }
        if (x.ramGb() != null && y.ramGb() != null && y.ramGb() >= 1.5 * x.ramGb()) {
            return BenefitKind.RAM;
        }
        if (b.matchScore().features()[MatchScore.BATTERY]
                >= a.matchScore().features()[MatchScore.BATTERY] + .2
                && needs.carry() != Carry.HOME) {
            return BenefitKind.BATTERY;
        }
        if (x.screenInch() != null && y.screenInch() != null
                && y.screenInch() >= x.screenInch() + 2) {
            return BenefitKind.BIGGER_SCREEN;
        }
        if (b.matchScore().features()[MatchScore.DISPLAY]
                >= a.matchScore().features()[MatchScore.DISPLAY] + .2) {
            return BenefitKind.BETTER_DISPLAY;
        }
        return null;
    }

    private static Integer asGrade(LaptopOffer offer) {
        return offer.manufacturer() == null ? null : offer.manufacturer().asGrade();
    }

    private static boolean anyGraphicsPurpose(BuyerNeeds needs) {
        if (GRAPHICS_PURPOSES.contains(needs.primaryPurpose())) {
            return true;
        }
        for (Purpose purpose : needs.secondaryPurposes()) {
            if (GRAPHICS_PURPOSES.contains(purpose)) {
                return true;
            }
        }
        return false;
    }

    static int fitStrength(Fit fit) {
        return switch (fit) {
            case UNKNOWN, INSUFFICIENT -> 0;
            case POSSIBLE -> 1;
            case SUFFICIENT -> 2;
        };
    }

    record Alternative(Candidate candidate, BenefitKind kind) {
    }

    record Outcome(List<Candidate> candidates, Map<Exclusion, Integer> excluded) {
    }
}
