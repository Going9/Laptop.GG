package going9.laptopgg.recommendation;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Chips {
    private static final String RESOURCE = "/going9/laptopgg/recommendation/chips.csv";
    private static final Pattern APPLE_CPU = Pattern.compile("(?<![A-Z0-9])M([1-9])(?:\\s*(PRO|MAX|ULTRA))?(?![A-Z])");
    private static final Pattern A18_PRO = Pattern.compile("(?<![A-Z0-9])A18\\s*PRO(?![A-Z0-9])");
    private static final Pattern INTEL_MARKER = Pattern.compile(
            "INTEL|(?<![A-Z0-9])(?:I[3579][-\\s]|CORE\\s+(?:ULTRA|I[3579]|[3579](?![0-9]))"
                    + "|ULTRA\\s+X?[3579](?![0-9])|CELERON|PENTIUM"
                    + "|N(?:95|97|100|150|200|250|305)(?![0-9]))");
    private static final Pattern AMD_MARKER = Pattern.compile(
            "(?<![A-Z0-9])(?:AMD|RYZEN|ATHLON|AI\\s+(?:[579](?![0-9])|MAX))(?![A-Z0-9])");
    private static final Pattern APPLE_MARKER = Pattern.compile(
            "APPLE|(?<![A-Z0-9])M[1-9](?:\\s*(?:PRO|MAX|ULTRA))?(?![A-Z])"
                    + "|(?<![A-Z0-9])A18\\s*PRO(?![A-Z0-9])");
    private static final Pattern QUALCOMM_MARKER = Pattern.compile(
            "QUALCOMM|SNAPDRAGON|(?<![A-Z0-9])X1(?:E|P)?(?![A-Z0-9])"
                    + "|(?<![A-Z0-9])X2E(?![A-Z])|(?<![A-Z0-9])X2\\s*ELITE"
                    + "|(?<![A-Z0-9])X\\s*(?:ELITE|PLUS)(?![A-Z])");
    private static final Pattern SNAPDRAGON_CPU = Pattern.compile(
            "SNAPDRAGON|(?<![A-Z0-9])X1(?:E|P)?(?![A-Z0-9])|(?<![A-Z0-9])X2E(?![A-Z])"
                    + "|(?<![A-Z0-9])X\\s*(?:ELITE|PLUS)(?![A-Z])");
    private static final Pattern EXTERNAL_GPU = Pattern.compile(
            "(?<![A-Z0-9])(?:RTX|GTX|GEFORCE|RADEON\\s+RX|ARC\\s+B(?!(?:370|390)(?![0-9]))\\d)");
    private static final Pattern DIGITS_ONLY = Pattern.compile("[0-9]+");
    private static final List<Row> ROWS = loadRows();

    private Chips() {
    }

    static Integer cpuTier(String manufacturer, String cpu) {
        if (cpu == null || cpu.isBlank()) {
            return null;
        }
        String normalized = normalizeCpu(cpu);
        String maker = resolveMaker(manufacturer, cpu);
        if (maker != null) {
            for (Row row : ROWS) {
                if (!row.kind.equals("CPU")) {
                    continue;
                }
                if (row.manufacturer.equals("ANY") || row.manufacturer.equals(maker)) {
                    if (row.pattern.matcher(normalized).find()) {
                        return row.tier;
                    }
                }
            }
            return null;
        }
        if (DIGITS_ONLY.matcher(normalized).matches()) {
            return null;
        }
        Integer found = null;
        for (Row row : ROWS) {
            if (!row.kind.equals("CPU")) {
                continue;
            }
            if (row.pattern.matcher(normalized).find()) {
                if (found != null && found != row.tier) {
                    return null;
                }
                found = row.tier;
            }
        }
        return found;
    }

    public static Integer gpuTier(String manufacturer, String cpu, String gpu) {
        if (gpu == null || gpu.isBlank()) {
            return null;
        }
        String maker = resolveMaker(manufacturer, cpu);
        String normalizedGpu = normalize(gpu);
        boolean apple = "APPLE".equals(maker)
                || normalizedGpu.contains("APPLE") || gpu.contains("애플");
        if (apple) {
            if (A18_PRO.matcher(normalizeCpu(cpu)).find()) {
                return 1;
            }
            AppleCpu appleCpu = parseAppleCpu(cpu);
            if (appleCpu == null) {
                return null;
            }
            return appleCpu.suffix == null ? 1 : 2;
        }
        for (Row row : ROWS) {
            if (!row.kind.equals("GPU")) {
                continue;
            }
            if (row.manufacturer.equals("ANY") || row.manufacturer.equals(maker)) {
                if (row.pattern.matcher(normalizedGpu).find()) {
                    return row.tier;
                }
            }
        }
        return null;
    }

    static boolean isAppleManufacturer(String manufacturer) {
        return "APPLE".equals(normalizeManufacturer(manufacturer));
    }

    static boolean isApple(String manufacturer, String cpu) {
        return "APPLE".equals(resolveMaker(manufacturer, cpu));
    }

    static boolean isQualcommManufacturer(String manufacturer) {
        return "QUALCOMM".equals(normalizeManufacturer(manufacturer));
    }

    static boolean isSnapdragon(String manufacturer, String cpu, String gpu) {
        if ("QUALCOMM".equals(resolveMaker(manufacturer, cpu))) {
            return true;
        }
        if (cpu != null && SNAPDRAGON_CPU.matcher(normalizeCpu(cpu)).find()) {
            return true;
        }
        return gpu != null && normalize(gpu).contains("ADRENO");
    }

    static boolean isExternalGpu(String gpu) {
        if (gpu == null || gpu.isBlank()) {
            return false;
        }
        return EXTERNAL_GPU.matcher(normalize(gpu)).find();
    }

    static AppleCpu parseAppleCpu(String cpu) {
        if (cpu == null || cpu.isBlank()) {
            return null;
        }
        String normalized = normalizeCpu(cpu);
        Matcher matcher = APPLE_CPU.matcher(normalized);
        if (!matcher.find()) {
            return null;
        }
        int generation = Integer.parseInt(matcher.group(1));
        String suffix = matcher.group(2);
        return new AppleCpu(generation, suffix == null ? null : suffix.trim());
    }

    static String normalizeManufacturer(String manufacturer) {
        if (manufacturer == null) {
            return null;
        }
        String value = manufacturer.trim().toUpperCase(Locale.ROOT);
        if (value.isEmpty()) {
            return null;
        }
        if (value.contains("인텔") || value.contains("INTEL")) {
            return "INTEL";
        }
        if (value.contains("AMD") || value.contains("에이엠디")) {
            return "AMD";
        }
        if (value.contains("퀄컴") || value.contains("QUALCOMM") || value.contains("SNAPDRAGON")) {
            return "QUALCOMM";
        }
        if (value.contains("애플") || value.contains("APPLE")) {
            return "APPLE";
        }
        return null;
    }

    static String normalizeCpu(String cpu) {
        String value = normalize(cpu);
        return value
                .replace("프로", " PRO")
                .replace("맥스", " MAX")
                .replace("울트라", " ULTRA")
                .replaceAll("\\s+", " ")
                .trim();
    }

    static String normalize(String value) {
        if (value == null) {
            return "";
        }
        return value.trim().toUpperCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private static String resolveMaker(String manufacturer, String cpu) {
        String normalized = normalizeCpu(cpu);
        if (APPLE_MARKER.matcher(normalized).find()) {
            return "APPLE";
        }
        if (INTEL_MARKER.matcher(normalized).find()) {
            return "INTEL";
        }
        if (AMD_MARKER.matcher(normalized).find()) {
            return "AMD";
        }
        if (QUALCOMM_MARKER.matcher(normalized).find()) {
            return "QUALCOMM";
        }
        return normalizeManufacturer(manufacturer);
    }

    private static List<Row> loadRows() {
        InputStream stream = Chips.class.getResourceAsStream(RESOURCE);
        if (stream == null) {
            throw new IllegalStateException("Missing chip table: " + RESOURCE);
        }
        List<Row> rows = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            boolean header = true;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                if (header) {
                    header = false;
                    continue;
                }
                String[] parts = line.split(",", 5);
                if (parts.length != 5) {
                    throw new IllegalStateException("Invalid chip row: " + line);
                }
                rows.add(new Row(
                        parts[0].trim().toUpperCase(Locale.ROOT),
                        parts[1].trim().toUpperCase(Locale.ROOT),
                        Pattern.compile(parts[2].trim(), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE),
                        Integer.parseInt(parts[3].trim()),
                        parts[4].trim()));
            }
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load chip table", e);
        }
        return List.copyOf(rows);
    }

    record AppleCpu(int generation, String suffix) {
    }

    private record Row(String kind, String manufacturer, Pattern pattern, int tier, String label) {
    }
}
