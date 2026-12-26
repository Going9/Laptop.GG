package going9.laptopgg.web.view;

import java.util.List;

public record ComparePageModel(
        List<CompareProductView> products,
        List<DifferenceGroup> differenceGroups,
        List<CompareRow> rows,
        List<String> errors
) {
    public boolean hasWindowsCostSeparate() {
        return products.stream().anyMatch(CompareProductView::windowsCostSeparate);
    }

    public record CompareProductView(
            Long id,
            String name,
            String modelFamily,
            Integer priceWon,
            String priceDate,
            String imageUrl,
            String cpu,
            String gpu,
            Integer ramGb,
            Integer storageGb,
            Integer screenInch,
            Double weightKg,
            Double batteryWh,
            String os,
            boolean windowsCostSeparate,
            String colorGamut,
            String affiliateUrl,
            String detailUrl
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
    }

    public record DifferenceGroup(Long otherId, String otherName, List<DifferenceView> differences) {
    }

    public record CompareRow(String label, List<CompareCell> cells, boolean different) {
    }

    public record CompareCell(String value, boolean different, String note) {
        public CompareCell(String value, boolean different) {
            this(value, different, null);
        }
    }
}
