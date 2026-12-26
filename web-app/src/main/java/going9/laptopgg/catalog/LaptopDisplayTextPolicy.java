package going9.laptopgg.catalog;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LaptopDisplayTextPolicy {
    private static final Pattern RESOLUTION_REGEX = Pattern.compile("(\\d{3,4})\\s*[xX]\\s*(\\d{3,4})");
    private static final Pattern PARENTHESIZED = Pattern.compile("\\([^()]*\\)");
    private static final Pattern CPU_MANUFACTURER_MARKER = Pattern.compile(
            "(?i)(?:intel|인텔|core|amd|ryzen|apple|애플|snapdragon|퀄컴"
                    + "|(?<![a-z0-9])i[3-9](?![0-9])|(?<![a-z0-9])m[1-9](?![0-9]))");

    private LaptopDisplayTextPolicy() {
    }

    public static String manufacturerName(String name) {
        if (name == null) {
            return "브랜드 확인 불가";
        }
        String trimmed = name.trim();
        if (trimmed.isEmpty()) {
            return "브랜드 확인 불가";
        }
        String first = trimmed.split("\\s+")[0];
        return first.isBlank() ? "브랜드 확인 불가" : first;
    }

    public static String resolutionLabel(String resolution) {
        String raw = resolution == null ? "" : resolution.trim();
        if (raw.isBlank()) {
            return null;
        }
        String normalized = raw.toUpperCase(Locale.ROOT);
        if (normalized.contains("UHD") || normalized.contains("4K")) {
            return "UHD";
        }
        if (normalized.contains("QHD") || normalized.contains("WQHD") || normalized.contains("WQXGA")) {
            return "QHD";
        }
        if (normalized.contains("FHD") || normalized.contains("WUXGA")) {
            return "FHD";
        }
        if (normalized.contains("HD")) {
            return "HD";
        }
        Matcher match = RESOLUTION_REGEX.matcher(normalized);
        if (!match.find()) {
            return raw;
        }
        Integer width = parseInteger(match.group(1));
        if (width == null) {
            return raw;
        }
        if (width >= 3840) {
            return "UHD";
        }
        if (width >= 2560) {
            return "QHD";
        }
        if (width >= 1920) {
            return "FHD";
        }
        if (width >= 1280) {
            return "HD";
        }
        return raw;
    }

    public static String cpuLabel(String cpuManufacturer, String cpu) {
        if (cpu == null) {
            return null;
        }
        String trimmed = cpu.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (CPU_MANUFACTURER_MARKER.matcher(trimmed).find()) {
            return trimmed;
        }
        String maker = cpuManufacturer == null ? "" : cpuManufacturer.trim();
        return maker.isEmpty() ? trimmed : maker + " " + trimmed;
    }

    public static String humanizeOs(String rawOs) {
        String trimmed = rawOs == null ? null : rawOs.trim();
        if (trimmed == null || trimmed.isBlank()) {
            return null;
        }
        String normalized = trimmed.toLowerCase(Locale.ROOT);
        if (normalized.equals("freedos") || normalized.equals("free dos")
                || normalized.equals("dos") || normalized.equals("프리도스")) {
            return "프리도스";
        }
        if (normalized.contains("windows") || normalized.contains("윈도우")) {
            String value = trimmed
                    .replaceAll("(?i)windows", "윈도우")
                    .replaceAll("(?i)(?<![a-z])home(?![a-z])", "홈")
                    .replaceAll("(?i)(?<![a-z])pro(?![a-z])", "프로")
                    .replaceAll("(?<=[가-힣])(?=\\d)", " ")
                    .replaceAll("(?<=\\d)(?=[가-힣])", " ");
            return value.replaceAll("\\s+", " ").trim();
        }
        if (normalized.contains("macos") || normalized.contains("mac os")) {
            return trimmed.replaceAll("(?i)mac\\s?os", "macOS");
        }
        if (normalized.contains("linux")) {
            return trimmed.replaceAll("(?i)linux", "리눅스");
        }
        return trimmed;
    }

    public static boolean needsSeparateWindowsCost(String rawOs) {
        return "프리도스".equals(humanizeOs(rawOs));
    }

    public static String productNameHtml(String name) {
        if (name == null) {
            return "";
        }
        StringBuilder html = new StringBuilder();
        Matcher matcher = PARENTHESIZED.matcher(name);
        int start = 0;
        while (matcher.find()) {
            appendEscaped(html, name.substring(start, matcher.start()));
            html.append("<span class=\"name-group\">");
            appendEscaped(html, matcher.group());
            html.append("</span>");
            start = matcher.end();
        }
        appendEscaped(html, name.substring(start));
        return html.toString();
    }

    private static void appendEscaped(StringBuilder html, String value) {
        for (int index = 0; index < value.length(); index++) {
            char ch = value.charAt(index);
            switch (ch) {
                case '&' -> html.append("&amp;");
                case '<' -> html.append("&lt;");
                case '>' -> html.append("&gt;");
                case '"' -> html.append("&quot;");
                case '\'' -> html.append("&#39;");
                default -> html.append(ch);
            }
        }
    }

    private static Integer parseInteger(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
