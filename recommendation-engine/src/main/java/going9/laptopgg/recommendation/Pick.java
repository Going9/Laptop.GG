package going9.laptopgg.recommendation;

import java.util.List;
import java.util.Map;

public record Pick(
        LaptopOffer offer,
        long totalCostWon,
        boolean windowsCostUnknown,
        Fit primaryFit,
        Map<Purpose, Fit> fits,
        List<Note> reasons,
        List<Note> cautions,
        List<Note> unknowns,
        List<Difference> differences,
        double score
) {
    public Pick {
        fits = fits == null ? Map.of() : Map.copyOf(fits);
        reasons = reasons == null ? List.of() : List.copyOf(reasons);
        cautions = cautions == null ? List.of() : List.copyOf(cautions);
        unknowns = unknowns == null ? List.of() : List.copyOf(unknowns);
        differences = differences == null ? List.of() : List.copyOf(differences);
    }

    public Pick(
            LaptopOffer offer,
            long totalCostWon,
            boolean windowsCostUnknown,
            Fit primaryFit,
            Map<Purpose, Fit> fits,
            List<Note> reasons,
            List<Note> cautions,
            List<Note> unknowns,
            List<Difference> differences
    ) {
        this(offer, totalCostWon, windowsCostUnknown, primaryFit, fits, reasons, cautions,
                unknowns, differences, 0);
    }
}
