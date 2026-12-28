package going9.laptopgg.ai;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class NeedsTemplateNumbers {
    private static final Pattern NUMBER_WITH_UNIT = Pattern.compile(
            "(?<![0-9.])([0-9][0-9,]*(?:\\.[0-9]+)?)\\s*(테라바이트|테라|기가바이트|기가|킬로그램|키로그램|키로|킬로|만원|만|인치|형|니트|그램|[A-Za-z%]+)?",
            Pattern.CASE_INSENSITIVE);

    private NeedsTemplateNumbers() {
    }

    public static List<Double> parse(String text) {
        return parse(text, false);
    }

    public static List<Double> parse(String text, boolean kilograms) {
        List<Double> result = new ArrayList<>();
        if (text == null) {
            return result;
        }
        Matcher matcher = NUMBER_WITH_UNIT.matcher(Normalizer.normalize(text, Normalizer.Form.NFKC));
        while (matcher.find()) {
            double value;
            try {
                value = Double.parseDouble(matcher.group(1).replace(",", ""));
            } catch (NumberFormatException ex) {
                continue;
            }
            String unit = matcher.group(2) == null ? "" : matcher.group(2).toLowerCase(Locale.ROOT);
            if ("tb".equals(unit) || "테라".equals(unit) || "테라바이트".equals(unit)) {
                value *= 1024.0;
            } else if ("만원".equals(unit) || "만".equals(unit)) {
                value *= 10_000.0;
            } else if (kilograms && ("g".equals(unit) || "그램".equals(unit))) {
                value /= 1000.0;
            }
            if (Double.isFinite(value)) {
                result.add(value);
            }
        }
        return result;
    }

    public static boolean containsNumberWithUnit(
            String text, double value, String fieldUnit, boolean kilograms) {
        if (text == null || fieldUnit == null) {
            return false;
        }
        String normalizedUnit = fieldUnit.trim().toLowerCase(Locale.ROOT);
        Matcher matcher = NUMBER_WITH_UNIT.matcher(Normalizer.normalize(text, Normalizer.Form.NFKC));
        while (matcher.find()) {
            String rawUnit = matcher.group(2);
            if (rawUnit == null || rawUnit.isBlank()) {
                continue;
            }
            double parsed;
            try {
                parsed = Double.parseDouble(matcher.group(1).replace(",", ""));
            } catch (NumberFormatException ex) {
                continue;
            }
            String unit = rawUnit.toLowerCase(Locale.ROOT);
            boolean terra = "tb".equals(unit) || "테라".equals(unit) || "테라바이트".equals(unit);
            if (terra) {
                parsed *= 1024.0;
            } else if ("만원".equals(unit) || "만".equals(unit)) {
                parsed *= 10_000.0;
            } else if (kilograms && ("g".equals(unit) || "그램".equals(unit))) {
                parsed /= 1000.0;
            }
            if (unitMatches(normalizedUnit, unit, kilograms, terra)
                    && Math.abs(parsed - value) <= 1e-9) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasNumberWithUnit(String text, String fieldUnit, boolean kilograms) {
        if (text == null || fieldUnit == null) {
            return false;
        }
        String normalizedUnit = fieldUnit.trim().toLowerCase(Locale.ROOT);
        Matcher matcher = NUMBER_WITH_UNIT.matcher(Normalizer.normalize(text, Normalizer.Form.NFKC));
        while (matcher.find()) {
            String rawUnit = matcher.group(2);
            if (rawUnit == null || rawUnit.isBlank()) {
                continue;
            }
            String unit = rawUnit.toLowerCase(Locale.ROOT);
            boolean terra = "tb".equals(unit) || "테라".equals(unit) || "테라바이트".equals(unit);
            if (unitMatches(normalizedUnit, unit, kilograms, terra)) {
                return true;
            }
        }
        return false;
    }

    private static boolean unitMatches(String fieldUnit, String unit, boolean kilograms, boolean terra) {
        return switch (fieldUnit) {
            case "gb" -> "gb".equals(unit) || terra || "기가".equals(unit) || "기가바이트".equals(unit);
            case "형" -> "형".equals(unit) || "인치".equals(unit);
            case "kg" -> kilograms && ("kg".equals(unit) || "g".equals(unit) || "그램".equals(unit)
                    || "키로".equals(unit) || "킬로".equals(unit)
                    || "킬로그램".equals(unit) || "키로그램".equals(unit));
            case "니트" -> "니트".equals(unit) || "nit".equals(unit);
            case "srgb %" -> "%".equals(unit) || "srgb".equals(unit) || "srgb%".equals(unit);
            default -> fieldUnit.equals(unit);
        };
    }

    public static String format(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof List<?> list) {
            StringBuilder builder = new StringBuilder();
            for (Object item : list) {
                if (builder.length() > 0) {
                    builder.append(',');
                }
                builder.append(format(item));
            }
            return builder.toString();
        }
        if (value instanceof Number number) {
            double parsed = number.doubleValue();
            if (Double.isFinite(parsed) && parsed == Math.rint(parsed) && Math.abs(parsed) < 1e15) {
                return Long.toString((long) parsed);
            }
            return BigDecimal.valueOf(parsed).stripTrailingZeros().toPlainString();
        }
        return String.valueOf(value);
    }
}
