package going9.laptopgg.recommendation;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

record Gamut(Double srgbPercent, Double p3Percent) {
    private static final Pattern SRGB = Pattern.compile(
            "SRGB\\s*(?:≥|>=|:|=)?\\s*(\\d+(?:[.,]\\d+)?)\\s*%");
    private static final Pattern P3 = Pattern.compile(
            "(?:DCI[\\s-]?P3|(?<![A-Z0-9])P3)\\s*(?:≥|>=|:|=)?\\s*(\\d+(?:[.,]\\d+)?)\\s*%");
    private static final Pattern NOT_COVERAGE = Pattern.compile(
            "커버리지\\s*아님|NOT\\s+(?:A\\s+)?COVERAGE");

    static Gamut none() {
        return new Gamut(null, null);
    }

    static Gamut parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return none();
        }
        Double srgb = null;
        Double p3 = null;
        for (String part : raw.split(",(?!\\d)")) {
            String segment = part.trim().toUpperCase(Locale.ROOT);
            if (segment.isEmpty() || NOT_COVERAGE.matcher(segment).find()) {
                continue;
            }
            Double s = read(SRGB, segment);
            if (s != null && (srgb == null || s > srgb)) {
                srgb = s;
            }
            Double p = read(P3, segment);
            if (p != null && (p3 == null || p > p3)) {
                p3 = p;
            }
        }
        return new Gamut(srgb, p3);
    }

    private static Double read(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        if (!matcher.find()) {
            return null;
        }
        return Double.parseDouble(matcher.group(1).replace(',', '.'));
    }

    boolean hasCoverage() {
        return srgbPercent != null || p3Percent != null;
    }

    boolean meetsPhotoSufficiency() {
        return (srgbPercent != null && srgbPercent >= 95.0 - 1e-9)
                || (p3Percent != null && p3Percent >= 90.0 - 1e-9);
    }
}
