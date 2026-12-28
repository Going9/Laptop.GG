package going9.laptopgg.recommendation;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

record Gamut(Double srgbPercent, Double p3Percent, Double ntscPercent) {
    private static final Pattern SRGB = Pattern.compile(
            "SRGB\\s*(?:≥|>=|:|=)?\\s*(\\d+(?:[.,]\\d+)?)\\s*%");
    private static final Pattern P3 = Pattern.compile(
            "(?:DCI[\\s-]?P3|(?<![A-Z0-9])P3)\\s*(?:≥|>=|:|=)?\\s*(\\d+(?:[.,]\\d+)?)\\s*%");
    private static final Pattern NTSC = Pattern.compile(
            "(?<![A-Z0-9])NTSC\\s*(?:≥|>=|:|=)?\\s*(\\d+(?:[.,]\\d+)?)\\s*%");
    private static final Pattern NOT_COVERAGE = Pattern.compile(
            "커버리지\\s*아님|NOT\\s+(?:A\\s+)?COVERAGE");
    private static final double EPS = 1e-9;

    static Gamut none() {
        return new Gamut(null, null, null);
    }

    static Gamut parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return none();
        }
        Double srgb = null;
        Double p3 = null;
        Double ntsc = null;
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
            Double n = read(NTSC, segment);
            if (n != null && (ntsc == null || n > ntsc)) {
                ntsc = n;
            }
        }
        return new Gamut(srgb, p3, ntsc);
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
        return (srgbPercent != null && srgbPercent >= 95.0 - EPS)
                || (p3Percent != null && p3Percent >= 90.0 - EPS);
    }

    /** sRGB percentage equivalent, preserving the existing P3 and NTSC comparison criteria. */
    Double srgbEquivalentPercent() {
        Double best = null;
        if (srgbPercent != null) {
            best = Math.min(100.0, srgbPercent);
        }
        if (p3Percent != null) {
            double equivalent = Math.min(100.0, p3Percent * 95.0 / 90.0);
            best = best == null ? equivalent : Math.max(best, equivalent);
        }
        if (ntscPercent != null) {
            double equivalent = Math.min(100.0, ntscPercent * 100.0 / 72.0);
            best = best == null ? equivalent : Math.max(best, equivalent);
        }
        return best;
    }
}
