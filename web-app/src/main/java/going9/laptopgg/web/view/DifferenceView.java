package going9.laptopgg.web.view;

import going9.laptopgg.catalog.LaptopDisplayTextPolicy;
import going9.laptopgg.recommendation.Difference;
import going9.laptopgg.recommendation.LaptopOffer;

public record DifferenceView(String field, String baseValue, String otherValue, String direction,
                             String directionLabel, String text) {
    public static DifferenceView from(Difference difference) {
        return from(difference, null, null);
    }

    public static DifferenceView from(Difference difference, LaptopOffer base, LaptopOffer other) {
        String label = switch (difference.direction()) {
            case BETTER -> "더 좋아요";
            case WORSE -> "더 나빠요";
            case NEUTRAL -> "같아요";
        };
        return new DifferenceView(
                difference.field(),
                difference.baseValue(),
                difference.otherValue(),
                difference.direction().name(),
                label,
                differenceText(difference, base, other));
    }

    private static String differenceText(Difference difference, LaptopOffer base, LaptopOffer other) {
        String text = difference.text();
        if (text == null || difference.field() == null || !difference.field().startsWith("cpu")) {
            return text;
        }
        if (base == null || other == null || base.cpu() == null || other.cpu() == null) {
            return text;
        }
        String baseCpu = base.cpu().trim();
        String otherCpu = other.cpu().trim();
        if (baseCpu.isEmpty() || otherCpu.isEmpty()) {
            return text;
        }
        String baseLabel = LaptopDisplayTextPolicy.cpuLabel(base.cpuManufacturer(), base.cpu());
        String otherLabel = LaptopDisplayTextPolicy.cpuLabel(other.cpuManufacturer(), other.cpu());
        String rawPair = "(" + baseCpu + " → " + otherCpu + ")";
        String displayPair = "(" + baseLabel + " → " + otherLabel + ")";
        return text.replace(rawPair, displayPair);
    }
}
