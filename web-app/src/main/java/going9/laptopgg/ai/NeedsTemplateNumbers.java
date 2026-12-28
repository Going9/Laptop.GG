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
            "(?<![0-9.])([0-9][0-9,]*(?:\\.[0-9]+)?)\\s*(테라바이트|테라|만원|만|인치|형|니트|그램|[A-Za-z%]+)?",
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
