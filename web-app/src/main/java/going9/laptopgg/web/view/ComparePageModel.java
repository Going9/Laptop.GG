package going9.laptopgg.web.view;

import java.util.List;

public record ComparePageModel(
        List<CompareProductView> products,
        List<CompareRow> rows,
        List<String> errors
) {
    public enum Standing {
        WIN("win", "우세"),
        LOSE("lose", "열세"),
        NONE(null, null);

        private final String cssClass;
        private final String label;

        Standing(String cssClass, String label) {
            this.cssClass = cssClass;
            this.label = label;
        }

        public String getCssClass() {
            return cssClass;
        }

        public String getLabel() {
            return label;
        }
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

    public record CompareRow(String label, List<CompareCell> cells) {
    }

    public record CompareCell(String value, String note, Standing standing) {
    }
}
