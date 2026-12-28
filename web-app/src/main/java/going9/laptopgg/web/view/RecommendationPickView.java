package going9.laptopgg.web.view;

import java.util.List;

public record RecommendationPickView(
        Long id,
        String name,
        long totalCostWon,
        boolean windowsCostUnknown,
        String primaryFit,
        List<PurposeFitView> fits,
        List<NoteView> reasons,
        List<NoteView> cautions,
        String affiliateUrl,
        String imageUrl,
        String cpu,
        String gpu,
        Integer ramGb,
        boolean ramUpgradeable,
        Integer storageGb,
        Integer screenInch,
        Double weightKg,
        String os,
        String priceDate,
        String detailUrl,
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
