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
            .comparingInt((Candidate c) -> c.primaryFit().ordinal()).reversed()
            .thenComparingInt(Candidate::mismatches)
            .thenComparingLong(Candidate::totalCostWon)
            .thenComparing((Candidate c) -> c.offer().priceCheckedAt(), Comparator.reverseOrder())
            .thenComparingLong(c -> c.offer().id());

    private static final Set<Purpose> GPU_PURPOSES = EnumSet.of(
            Purpose.LIGHT_GAME, Purpose.HEAVY_GAME, Purpose.VIDEO_EDIT, Purpose.CAD_3D);
    private static final Set<Purpose> CPU_PURPOSES = EnumSet.of(
            Purpose.CODING, Purpose.VIDEO_EDIT, Purpose.CAD_3D);
    private static final double EPS = 1e-9;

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
            EnginePolicy policy
    ) {
        return toCandidate(needs, offer, profile, policy, false);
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
                Preferences.mismatches(preferences));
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
        Exclusion required = Requirements.firstIssue(needs.required(), offer);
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

    static boolean eligible(LaptopOffer offer, Instant now, EnginePolicy policy, Assessor.Profile profile) {
        if (offer == null || profile == null) {
            return false;
        }
        return offer.active()
                && AffiliateLinks.isPartnerLink(offer.affiliateUrl())
                && AffiliateLinks.identifiesOption(offer.sourceProductUrl())
                && offer.offerStatus() == OfferStatus.AVAILABLE
                && isPriceFresh(offer, now, policy)
                && profile.assessment().specIssues().isEmpty();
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

    static Optional<Candidate> findAlternative(
            BuyerNeeds needs,
            Candidate a,
            List<Candidate> candidates,
            EnginePolicy policy
    ) {
        Candidate best = null;
        double bestObjective = Double.NEGATIVE_INFINITY;
        for (Candidate candidate : candidates) {
            if (candidate == a || candidate.offer().id() == a.offer().id()) {
                continue;
            }
            if (needs.carry() == Carry.DAILY && isHeavyAlternative(a, candidate)) {
                continue;
            }
            if (candidate.totalCostWon() <= a.totalCostWon()) {
                continue;
            }
            if (!fitsNoWorse(needs, a, candidate)) {
                continue;
            }
            if (!preferencesNoRegression(a, candidate)) {
                continue;
            }
            double score = benefitScore(needs, a, candidate);
            if (score + EPS < 2.0) {
                continue;
            }
            long extraCost = candidate.totalCostWon() - a.totalCostWon();
            double value = score * policy.wonPerBenefitPoint();
            if (value + EPS < extraCost) {
                continue;
            }
            double objective = value - extraCost;
            if (best == null || objective > bestObjective + EPS
                    || (Math.abs(objective - bestObjective) <= EPS
                    && candidate.offer().id() < best.offer().id())) {
                best = candidate;
                bestObjective = objective;
            }
        }
        return Optional.ofNullable(best);
    }

    private static boolean isHeavyAlternative(Candidate a, Candidate candidate) {
        Double weight = candidate.offer().weightKg();
        Double baseWeight = a.offer().weightKg();
        return weight != null && baseWeight != null
                && Preferences.isHeavyWeight(weight) && weight > baseWeight;
    }

    static boolean fitsNoWorse(BuyerNeeds needs, Candidate base, Candidate other) {
        if (!fitNoWorse(needs.primaryPurpose(), base, other)) {
            return false;
        }
        for (Purpose purpose : needs.secondaryPurposes()) {
            if (!fitNoWorse(purpose, base, other)) {
                return false;
            }
        }
        return true;
    }

    private static boolean fitNoWorse(Purpose purpose, Candidate base, Candidate other) {
        return fitOrdinal(other, purpose) >= fitOrdinal(base, purpose);
    }

    static int fitOrdinal(Candidate candidate, Purpose purpose) {
        return fitStrength(candidate.profile().assessment().fits().getOrDefault(purpose, Fit.UNKNOWN));
    }

    static int fitStrength(Fit fit) {
        return switch (fit) {
            case UNKNOWN, INSUFFICIENT -> 0;
            case POSSIBLE -> 1;
            case SUFFICIENT -> 2;
        };
    }

    static boolean preferencesNoRegression(Candidate base, Candidate other) {
        List<Preferences.Item> a = base.preferences();
        List<Preferences.Item> b = other.preferences();
        int size = Math.min(a.size(), b.size());
        for (int i = 0; i < size; i++) {
            if (a.get(i).satisfied() && !b.get(i).satisfied()) {
                return false;
            }
        }
        return a.size() == b.size();
    }

    static double benefitScore(BuyerNeeds needs, Candidate a, Candidate b) {
        return breakdown(needs, a, b).total();
    }

    static BenefitKind dominantBenefit(BuyerNeeds needs, Candidate a, Candidate b) {
        return breakdown(needs, a, b).dominant();
    }

    private static BenefitBreakdown breakdown(BuyerNeeds needs, Candidate a, Candidate b) {
        LaptopOffer base = a.offer();
        LaptopOffer other = b.offer();

        double weight = 0.0;
        Double carryLimit = Preferences.carryWeightLimit(needs.carry());
        if (carryLimit != null && base.weightKg() != null && other.weightKg() != null) {
            double lighter = base.weightKg() - other.weightKg();
            if (lighter >= 0.15 - EPS) {
                double unit = needs.carry() == Carry.DAILY ? 0.1 : 0.2;
                int points = (int) Math.floor(lighter / unit + EPS);
                points = Math.max(1, Math.min(4, points));
                if (needs.priority() == Priority.PORTABILITY) {
                    points *= 2;
                }
                weight = points;
            }
        }

        double primaryFit = 0.0;
        if (fitOrdinal(b, needs.primaryPurpose()) > fitOrdinal(a, needs.primaryPurpose())) {
            primaryFit = 4.0;
        }
        double secondary = 0.0;
        for (Purpose purpose : needs.secondaryPurposes()) {
            if (fitOrdinal(b, purpose) > fitOrdinal(a, purpose)) {
                secondary += 2.0;
            }
        }

        boolean gpuRelevant = anyPurpose(needs, GPU_PURPOSES);
        boolean cpuRelevant = anyPurpose(needs, CPU_PURPOSES);
        double gpuPoints = 0.0;
        double cpuPoints = 0.0;
        Integer aGpu = a.profile().assessment().gpuTier();
        Integer bGpu = b.profile().assessment().gpuTier();
        if (gpuRelevant && aGpu != null && bGpu != null && bGpu > aGpu) {
            gpuPoints = Math.min(14.0, (bGpu - aGpu) * 7.0);
        }
        Integer aCpu = a.profile().assessment().cpuTier();
        Integer bCpu = b.profile().assessment().cpuTier();
        if (cpuRelevant && aCpu != null && bCpu != null && bCpu > aCpu) {
            cpuPoints = 2.0;
        }
        if (needs.priority() == Priority.PERFORMANCE) {
            gpuPoints *= 1.5;
            cpuPoints *= 1.5;
        }

        double ram = 0.0;
        if (base.ramGb() != null && other.ramGb() != null && base.ramGb() > 0
                && other.ramGb() >= base.ramGb() * 2) {
            boolean documentOnly = needs.primaryPurpose() == Purpose.DOCUMENT
                    && needs.secondaryPurposes().isEmpty();
            ram = documentOnly ? 1.0 : 2.0;
        }
        double storage = 0.0;
        if (base.storageGb() != null && other.storageGb() != null && base.storageGb() > 0
                && other.storageGb() >= base.storageGb() * 2) {
            storage = 1.0;
        }
        double windows = 0.0;
        if (a.profile().os() == OsKind.NONE && b.profile().os() == OsKind.WINDOWS) {
            windows = 2.0;
        }
        int improvedPreferences = 0;
        int size = Math.min(a.preferences().size(), b.preferences().size());
        for (int i = 0; i < size; i++) {
            if (!a.preferences().get(i).satisfied() && b.preferences().get(i).satisfied()) {
                improvedPreferences++;
            }
        }
        double preferences = improvedPreferences * 2.0;

        double battery = 0.0;
        if (needs.carry() == Carry.DAILY
                && base.batteryWh() != null && other.batteryWh() != null
                && base.batteryWh() > 0 && other.batteryWh() >= base.batteryWh() * 1.2 - EPS) {
            battery = 1.0;
        }
        return new BenefitBreakdown(weight, primaryFit, secondary, gpuPoints, cpuPoints,
                ram, storage, windows, preferences, battery);
    }

    private record BenefitBreakdown(
            double weight,
            double primaryFit,
            double secondary,
            double gpu,
            double cpu,
            double ram,
            double storage,
            double windows,
            double preferences,
            double battery
    ) {
        double total() {
            return weight + primaryFit + secondary + gpu + cpu + ram + storage
                    + windows + preferences + battery;
        }

        BenefitKind dominant() {
            double best = 0.0;
            BenefitKind kind = null;
            if (weight > best + EPS) { best = weight; kind = BenefitKind.WEIGHT; }
            if (primaryFit > best + EPS) { best = primaryFit; kind = BenefitKind.PRIMARY_FIT; }
            if (secondary > best + EPS) { best = secondary; kind = BenefitKind.SECONDARY_PURPOSE; }
            if (gpu > best + EPS) { best = gpu; kind = BenefitKind.GPU; }
            if (cpu > best + EPS) { best = cpu; kind = BenefitKind.CPU; }
            if (ram > best + EPS) { best = ram; kind = BenefitKind.RAM; }
            if (storage > best + EPS) { best = storage; kind = BenefitKind.STORAGE; }
            if (windows > best + EPS) { best = windows; kind = BenefitKind.WINDOWS; }
            if (preferences > best + EPS) { best = preferences; kind = BenefitKind.PREFERENCE; }
            if (battery > best + EPS) { best = battery; kind = BenefitKind.BATTERY; }
            return kind;
        }
    }

    private static boolean anyPurpose(BuyerNeeds needs, Set<Purpose> purposes) {
        if (purposes.contains(needs.primaryPurpose())) {
            return true;
        }
        for (Purpose purpose : needs.secondaryPurposes()) {
            if (purposes.contains(purpose)) {
                return true;
            }
        }
        return false;
    }

    record Outcome(List<Candidate> candidates, Map<Exclusion, Integer> excluded) {
    }
}
