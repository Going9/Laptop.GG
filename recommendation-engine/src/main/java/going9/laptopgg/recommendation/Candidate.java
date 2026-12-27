package going9.laptopgg.recommendation;

import java.util.List;

record Candidate(
        LaptopOffer offer,
        Assessor.Profile profile,
        long totalCostWon,
        boolean windowsCostUnknown,
        Fit primaryFit,
        List<Preferences.Item> preferences,
        int mismatches,
        MatchScore matchScore
) {
}
