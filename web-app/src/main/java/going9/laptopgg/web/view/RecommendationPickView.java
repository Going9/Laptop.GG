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
    public String priceDateLabel() {
        if (priceDate == null || priceDate.isBlank()) {
            return null;
        }
        try {
            java.time.LocalDate date = java.time.LocalDate.parse(priceDate);
            return date.getMonthValue() + "월 " + date.getDayOfMonth() + "일 확인";
        } catch (java.time.format.DateTimeParseException ex) {
            return priceDate + " 확인";
        }
    }

    public String cpuDisplay() {
        return ResultShortCopy.performanceLine(cpu, null);
    }

    public String weightLabel() {
        if (weightKg == null) {
            return null;
        }
        return java.math.BigDecimal.valueOf(weightKg).stripTrailingZeros().toPlainString() + "kg";
    }
}
