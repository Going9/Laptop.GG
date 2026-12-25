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
        Candidate economical = best.get();
        Optional<Candidate> alternative = Evaluator.findAlternative(
                needs, economical, outcome.candidates(), policy);
        Pick economicalPick = NoteFactory.createPick(needs, economical, List.of());
        Optional<Pick> alternativePick = alternative.map(candidate -> NoteFactory.createPick(
                needs, candidate, Differences.compare(economical.offer(), candidate.offer())));
        Optional<BenefitKind> alternativeBenefit = alternative
                .map(candidate -> Evaluator.dominantBenefit(needs, economical, candidate));
        Optional<Relaxation> cheaperTradeoff = TradeoffRelaxations.findCheaperTradeoff(
                needs, economical, offers, now, policy);
        return new Recommendation(
                Optional.of(economicalPick),
                alternativePick,
                outcome.excluded(),
                List.of(),
                cheaperTradeoff,
                alternativeBenefit);
    }

    public Assessment assess(LaptopOffer offer) {
        Objects.requireNonNull(offer, "offer");
        return Assessor.profile(offer).assessment();
    }

    public List<Note> generalCautions(LaptopOffer offer) {
        Objects.requireNonNull(offer, "offer");
        return NoteFactory.generalCautions(offer);
    }

    public PurchaseCheck check(BuyerNeeds needs, LaptopOffer target, List<LaptopOffer> catalog, Instant now) {
        Objects.requireNonNull(needs, "needs");
        Objects.requireNonNull(now, "now");
        return Checker.check(needs, target, catalog, now, policy);
    }

    public List<Difference> compare(LaptopOffer base, LaptopOffer other) {
        Objects.requireNonNull(base, "base");
        Objects.requireNonNull(other, "other");
        return Differences.compare(base, other);
    }
}
