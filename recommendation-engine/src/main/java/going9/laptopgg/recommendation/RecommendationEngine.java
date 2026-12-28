package going9.laptopgg.recommendation;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class RecommendationEngine {
    private final EnginePolicy policy;

    public RecommendationEngine(EnginePolicy policy) {
        this.policy = Objects.requireNonNull(policy, "policy");
    }

    public Recommendation recommend(BuyerNeeds needs, List<LaptopOffer> offers, Instant now) {
        Objects.requireNonNull(needs, "needs");
        Objects.requireNonNull(now, "now");
        Evaluator.Outcome outcome = Evaluator.evaluate(needs, offers, now, policy);
        Optional<Candidate> best = Evaluator.best(outcome.candidates());
        if (best.isEmpty()) {
            List<Relaxation> relaxations = Relaxations.findForNoResult(needs, offers, now, policy);
            return new Recommendation(
                    Optional.empty(),
                    Optional.empty(),
                    outcome.excluded(),
                    relaxations,
                    Optional.empty());
        }
        Candidate pickA = best.get();
        Optional<Evaluator.Alternative> alternative = Evaluator.findAlternative(
                needs, pickA, outcome.candidates());
        Pick bestPick = NoteFactory.createPick(needs, pickA, List.of());
        Optional<Pick> alternativePick = alternative.map(found -> NoteFactory.createPick(
                needs, found.candidate(), Differences.compare(pickA.offer(), found.candidate().offer())));
        Optional<BenefitKind> alternativeBenefit = alternative.map(Evaluator.Alternative::kind);
        Candidate pickB = alternative.map(Evaluator.Alternative::candidate).orElse(null);
        Optional<Relaxation> cheaperTradeoff = TradeoffRelaxations.findCheaperTradeoff(
                needs, pickA, pickB, offers, now, policy);
        return new Recommendation(
                Optional.of(bestPick),
                alternativePick,
                outcome.excluded(),
                List.of(),
                cheaperTradeoff,
                alternativeBenefit);
    }

    /** Lowest total cost among all candidates that pass non-budget exclusions for these needs. */
    public Optional<Long> lowestRecommendedCostWon(BuyerNeeds needs, List<LaptopOffer> offers, Instant now) {
        Objects.requireNonNull(needs, "needs");
        Objects.requireNonNull(now, "now");
        BuyerNeeds unlimited = new BuyerNeeds(
                Integer.MAX_VALUE,
                needs.primaryPurpose(),
                needs.secondaryPurposes(),
                needs.carry(),
                needs.allowedOs(),
                needs.hasWindowsLicense(),
                needs.priority(),
                needs.carryCharger(),
                needs.required(),
                needs.preferred(),
                needs.categoryPreferred(),
                needs.asWeight());
        Evaluator.Outcome outcome = Evaluator.evaluate(unlimited, offers, now, policy);
        return outcome.candidates().stream().map(Candidate::totalCostWon).min(Long::compareTo);
    }

    public Assessment assess(LaptopOffer offer) {
        Objects.requireNonNull(offer, "offer");
        return Assessor.profile(offer).assessment();
    }

    public List<Note> generalCautions(LaptopOffer offer) {
        Objects.requireNonNull(offer, "offer");
        return NoteFactory.generalCautions(offer);
    }

    public List<Difference> compare(LaptopOffer base, LaptopOffer other) {
        Objects.requireNonNull(base, "base");
        Objects.requireNonNull(other, "other");
        return Differences.compare(base, other);
    }

    public Boolean osIncluded(LaptopOffer offer) {
        Objects.requireNonNull(offer, "offer");
        OsKind kind = OsKind.parse(offer.os());
        return kind == OsKind.UNKNOWN ? null : kind.included();
    }
}
