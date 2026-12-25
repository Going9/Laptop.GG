package going9.laptopgg.recommendation;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public record Recommendation(
        Optional<Pick> economical,
        Optional<Pick> alternative,
        Map<Exclusion, Integer> excluded,
        List<Relaxation> relaxations,
        Optional<Relaxation> cheaperTradeoff,
        Optional<BenefitKind> alternativeBenefit
) {
    public Recommendation {
        economical = economical == null ? Optional.empty() : economical;
        alternative = alternative == null ? Optional.empty() : alternative;
        excluded = excluded == null ? Map.of() : Map.copyOf(excluded);
        relaxations = relaxations == null ? List.of() : List.copyOf(relaxations);
        cheaperTradeoff = cheaperTradeoff == null ? Optional.empty() : cheaperTradeoff;
        alternativeBenefit = alternativeBenefit == null ? Optional.empty() : alternativeBenefit;
    }

    public Recommendation(
            Optional<Pick> economical,
            Optional<Pick> alternative,
            Map<Exclusion, Integer> excluded,
            List<Relaxation> relaxations,
            Optional<Relaxation> cheaperTradeoff
    ) {
        this(economical, alternative, excluded, relaxations, cheaperTradeoff, Optional.empty());
    }
}
