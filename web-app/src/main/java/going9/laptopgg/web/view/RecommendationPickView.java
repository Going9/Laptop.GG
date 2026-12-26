package going9.laptopgg.web.view;

import java.util.List;

public record RecommendationPickView(
        Long id,
        String name,
        String modelFamily,
        Integer priceWon,
        long totalCostWon,
        boolean windowsCostUnknown,
        String primaryFit,
        String primaryFitLabel,
        Integer cpuTier,
        Integer gpuTier,
        List<PurposeFitView> fits,
        List<NoteView> reasons,
        List<NoteView> cautions,
        List<NoteView> unknowns,
        List<DifferenceView> differences,
        String affiliateUrl,
        String imageUrl,
        String cpu,
        String gpu,
        Integer ramGb,
        Integer storageGb,
        Integer screenInch,
        Double weightKg,
        String os,
        String resolutionLabel,
        String priceDate,
        String detailUrl,
        String performanceLine,
        String capacityLine,
        String bodyLine,
        String unknownSummary
) {
}
