package going9.laptopgg.ai;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ProductRules {
    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    private static final List<Pattern> CPU_PATTERNS = List.of(
            Pattern.compile("(?<![A-Za-z0-9])(?:Core\\s*)?Ultra\\s*(?:[3579]|[Xx])\\s*\\d{3,4}[A-Z]{0,2}(?![A-Za-z0-9])", FLAGS),
            Pattern.compile("(?<![A-Za-z0-9])Core\\s*[3579]\\s*\\d{3,4}[A-Z]{0,2}(?![A-Za-z0-9])", FLAGS),
            Pattern.compile("(?<![A-Za-z0-9])i[3579][-\\s]?\\d{4,5}[A-Z]{0,2}(?![A-Za-z0-9])", FLAGS),
            Pattern.compile("(?<![A-Za-z0-9])Ryzen\\s*(?:AI\\s*)?(?:Max\\s*)?(?:[3579]\\s*)?(?:HX\\s*)?\\d{3,4}[A-Z]{0,2}(?![A-Za-z0-9])", FLAGS),
            Pattern.compile("(?<![A-Za-z0-9])라이젠\\s*(?:AI\\s*)?(?:Max\\s*)?(?:[3579]\\s*)?(?:HX\\s*)?\\d{3,4}[A-Z]{0,2}(?![A-Za-z0-9])", FLAGS),
            Pattern.compile("(?<![A-Za-z0-9])(?:Snapdragon\\s*X|스냅드래곤\\s*X)(?:\\s*(?:Elite|Plus))?(?![A-Za-z0-9])", FLAGS),
            Pattern.compile("(?<![A-Za-z0-9])M[1-5](?:\\s*(?:Pro|Max|Ultra))?(?![A-Za-z0-9])", FLAGS),
            Pattern.compile("(?<![A-Za-z0-9])A18\\s*Pro(?![A-Za-z0-9])", FLAGS),
            Pattern.compile("(?<![A-Za-z0-9])N\\d{3}(?![A-Za-z0-9])", FLAGS),
            Pattern.compile("코어\\s*울트라\\s*[3579]\\s*\\d{3,4}[A-Z]{0,2}", FLAGS));

    private static final List<Pattern> GPU_PATTERNS = List.of(
            Pattern.compile("(?<![A-Za-z0-9])(?:RTX|GTX|MX)\\s*\\d{3,4}(?:\\s*(?:Ti|SUPER))?(?![A-Za-z0-9])", FLAGS),
            Pattern.compile("(?<![A-Za-z0-9])(?:Radeon|라데온)\\s*(?:RX\\s*)?\\d{3,4}[A-Z]{0,2}(?![A-Za-z0-9])", FLAGS),
            Pattern.compile("(?<![A-Za-z0-9])Radeon\\s*Graphics(?![A-Za-z0-9])", FLAGS),
            Pattern.compile("(?<![A-Za-z0-9])Arc\\s*(?:Graphics\\s*)?(?:[AB]?\\d{3,4}[A-Z]?|Graphics)(?![A-Za-z0-9])", FLAGS),
            Pattern.compile("(?<![A-Za-z0-9])Iris\\s*Xe(?:\\s*Graphics)?(?![A-Za-z0-9])", FLAGS),
            Pattern.compile("(?<![A-Za-z0-9])(?:Intel|UHD)\\s*Graphics(?![A-Za-z0-9])", FLAGS),
            Pattern.compile("(?<![A-Za-z0-9])Adreno\\s*\\d{3,4}(?![A-Za-z0-9])", FLAGS),
            Pattern.compile("(?<![A-Za-z0-9])(?:RTX|GTX|MX)\\s*-?\\s*\\d{3,4}(?:\\s*(?:Ti|SUPER))?(?![A-Za-z0-9])", FLAGS));

    private static final Pattern HYPHEN_MODEL = Pattern.compile(
            "(?<![A-Za-z0-9])(?=[A-Za-z0-9-]*[A-Za-z])(?=[A-Za-z0-9-]*\\d)"
                    + "[A-Za-z0-9]{2,}(?:-[A-Za-z0-9]{2,})+(?![A-Za-z0-9])");
    private static final Pattern SAMSUNG_MODEL = Pattern.compile(
            "(?<![A-Za-z0-9])(?:NT|NP|SM)\\d{2,4}[A-Z0-9]{2,}(?![A-Za-z0-9])", FLAGS);
    private static final Pattern LG_MODEL = Pattern.compile(
            "(?<![A-Za-z0-9])\\d{2}[A-Z]\\d{2}[A-Z][A-Z0-9]*(?:-[A-Z0-9]+)?(?![A-Za-z0-9])", FLAGS);
    private static final Pattern APPLE_MODEL = Pattern.compile(
            "(?<![A-Za-z0-9])A\\d{4}(?![A-Za-z0-9])");
    private static final Pattern GENERIC_MODEL = Pattern.compile(
            "(?<![A-Za-z0-9])(?=[A-Za-z0-9]*[A-Za-z])(?=[A-Za-z0-9]*\\d)[A-Za-z0-9]{6,}(?![A-Za-z0-9])");
    private static final Pattern UNIT_MODEL = Pattern.compile("(?i).*(?:GB|TB|MB|KB|HZ|WIFI|WINDOWS|FREEDOS).*");
    private static final Pattern EXCLUDED_MODEL_PREFIX = Pattern.compile(
            "(?i)^(?:RTX|GTX|MX|RX|I[3579]|RYZEN|CORE|ULTRA|WINDOWS|WIN|FREE-?DOS|TYPE-C|WIFI|WI-FI).*");

    private static final List<String> MANUFACTURER_PATTERNS = List.of(
            "삼성전자", "삼성", "(?i)(?<![A-Za-z])Samsung(?![A-Za-z])",
            "LG전자", "엘지", "(?i)(?<![A-Za-z])LG(?![A-Za-z])",
            "애플", "(?i)(?<![A-Za-z])Apple(?![A-Za-z])",
            "에이수스", "(?i)(?<![A-Za-z])ASUS(?![A-Za-z])",
            "엠에스아이", "(?i)(?<![A-Za-z])MSI(?![A-Za-z])",
            "레노버", "(?i)(?<![A-Za-z])Lenovo(?![A-Za-z])",
            "(?i)(?<![A-Za-z])HP(?![A-Za-z])", "에이치피",
            "델", "(?i)(?<![A-Za-z])Dell(?![A-Za-z])",
            "에이서", "(?i)(?<![A-Za-z])Acer(?![A-Za-z])",
            "기가바이트", "(?i)(?<![A-Za-z])GIGABYTE(?![A-Za-z])",
            "한성컴퓨터", "한성", "주연테크", "주연",
            "마이크로소프트", "(?i)(?<![A-Za-z])Microsoft(?![A-Za-z])");

    private ProductRules() {
    }

    static InterpretedProduct interpret(String text) {
        String modelCode = findModelCode(text);
        String manufacturer = findManufacturer(text);
        String cpu = findCpuToken(text);
        String gpu = findGpuToken(text);
        List<TextFacts.NumberHit> ram = TextFacts.findRam(text);
        List<TextFacts.NumberHit> storage = TextFacts.findStorage(text);
        TextFacts.ScreenResult screen = TextFacts.findScreen(text);
        List<TextFacts.WeightHit> weight = TextFacts.findWeight(text);
        TextFacts.BudgetHit price = TextFacts.findBudget(text);
        TextFacts.UpgradeHit upgrade = TextFacts.findRamUpgradeable(text);
        String os = TextFacts.findOs(text);

        Integer ramGb = ram.isEmpty() ? null : ram.get(0).value();
        Integer storageGb = storage.isEmpty() ? null : storage.get(0).value();
        Integer screenInch = screen.min() != null ? screen.min() : screen.max();
        Double weightKg = weight.isEmpty() ? null : weight.get(0).value();
        Integer priceWon = price == null ? null : price.value();
        Boolean ramUpgradeable = upgrade == null ? null : upgrade.value();

        return new InterpretedProduct(
                modelCode,
                manufacturer,
                cpu,
                gpu,
                ramGb,
                storageGb,
                screenInch,
                weightKg,
                os,
                priceWon,
                ramUpgradeable,
                Source.RULES);
    }

    static String findCpuToken(String text) {
        return firstToken(text, CPU_PATTERNS);
    }

    static String findGpuToken(String text) {
        return firstToken(text, GPU_PATTERNS);
    }

    private static String firstToken(String text, List<Pattern> patterns) {
        List<TokenMatch> matches = new ArrayList<>();
        for (Pattern pattern : patterns) {
            Matcher matcher = pattern.matcher(text);
            while (matcher.find()) {
                String matched = matcher.group().trim();
                if (!matched.isEmpty()) {
                    matches.add(new TokenMatch(matcher.start(), matched.length(), matched));
                }
            }
        }
        return matches.stream()
                .min(Comparator.comparingInt(TokenMatch::start)
                        .thenComparingInt(match -> -match.length()))
                .map(TokenMatch::text)
                .orElse(null);
    }

    static String findModelCode(String text) {
        List<ModelCandidate> candidates = new ArrayList<>();
        collectModels(text, HYPHEN_MODEL, 4, candidates);
        collectModels(text, SAMSUNG_MODEL, 3, candidates);
        collectModels(text, LG_MODEL, 3, candidates);
        collectModels(text, APPLE_MODEL, 2, candidates);
        collectModels(text, GENERIC_MODEL, 1, candidates);
        return candidates.stream()
                .max(Comparator.comparingInt(ModelCandidate::score)
                        .thenComparingInt(candidate -> -candidate.start())
                        .thenComparingInt(candidate -> candidate.text().length()))
                .map(ModelCandidate::text)
                .orElse(null);
    }

    private static void collectModels(String text, Pattern pattern, int score, List<ModelCandidate> candidates) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            String token = matcher.group();
            if (isExcludedModelToken(token)) {
                continue;
            }
            candidates.add(new ModelCandidate(matcher.start(), token, score));
        }
    }

    private static boolean isExcludedModelToken(String token) {
        if (token == null || token.length() < 3) {
            return true;
        }
        if (UNIT_MODEL.matcher(token).matches() || EXCLUDED_MODEL_PREFIX.matcher(token).matches()) {
            return true;
        }
        return findCpuToken(token) != null || findGpuToken(token) != null;
    }

    static String findManufacturer(String text) {
        record BrandMatch(int start, String matched) {
        }
        List<BrandMatch> matches = new ArrayList<>();
        for (String pattern : MANUFACTURER_PATTERNS) {
            Pattern compiled = Pattern.compile(pattern);
            Matcher matcher = compiled.matcher(text);
            if (matcher.find()) {
                String matched = matcher.group().trim();
                if (!matched.isEmpty()) {
                    matches.add(new BrandMatch(matcher.start(), matched));
                }
            }
        }
        return matches.stream()
                .min(Comparator.comparingInt(BrandMatch::start)
                        .thenComparingInt(match -> -match.matched().length()))
                .map(BrandMatch::matched)
                .orElse(null);
    }

    static String groundedCpu(String candidate, String source) {
        return groundedChip(candidate, source, true);
    }

    static String groundedGpu(String candidate, String source) {
        return groundedChip(candidate, source, false);
    }

    private static String groundedChip(String candidate, String source, boolean cpu) {
        if (candidate == null || candidate.isBlank()) {
            return null;
        }
        String trimmed = candidate.trim();
        String normalizedCandidate = AiText.normalizeForMatch(trimmed);
        String normalizedSource = AiText.normalizeForMatch(source);
        String token = cpu ? findCpuToken(trimmed) : findGpuToken(trimmed);
        if (token != null && normalizedSource.contains(AiText.normalizeForMatch(token))
                && token.chars().anyMatch(Character::isDigit)) {
            return token;
        }
        if (normalizedCandidate.length() >= 2 && normalizedSource.contains(normalizedCandidate)
                && trimmed.chars().anyMatch(Character::isDigit)) {
            return trimmed;
        }
        return null;
    }

    static String groundedModelCode(String candidate, String source) {
        if (candidate == null || candidate.isBlank()) {
            return null;
        }
        String trimmed = candidate.trim();
        if (trimmed.length() < 3 || trimmed.length() > 64) {
            return null;
        }
        boolean digit = trimmed.chars().anyMatch(Character::isDigit);
        boolean letter = trimmed.chars().anyMatch(Character::isLetter);
        if (!digit || !letter) {
            return null;
        }
        if (!AiText.normalizeForMatch(source).contains(AiText.normalizeForMatch(trimmed))) {
            return null;
        }
        return trimmed;
    }

    static String groundedTextField(String candidate, String source, int maxLength) {
        if (candidate == null || candidate.isBlank()) {
            return null;
        }
        String trimmed = candidate.trim();
        if (trimmed.length() > maxLength) {
            return null;
        }
        if (!AiText.normalizeForMatch(source).contains(AiText.normalizeForMatch(trimmed))) {
            return null;
        }
        return trimmed;
    }

    static boolean groundedOs(String candidate, String source) {
        if (candidate == null || candidate.isBlank()) {
            return false;
        }
        String trimmed = candidate.trim();
        if (trimmed.length() > 64) {
            return false;
        }
        if (AiText.normalizeForMatch(source).contains(AiText.normalizeForMatch(trimmed))) {
            return true;
        }
        String lowerCandidate = trimmed.toLowerCase(Locale.ROOT);
        String lowerSource = source.toLowerCase(Locale.ROOT);
        boolean familyGrounded = false;
        if (lowerCandidate.contains("windows") || lowerCandidate.contains("윈도")) {
            familyGrounded = lowerSource.contains("windows") || lowerSource.contains("윈도");
        } else if (lowerCandidate.contains("mac")) {
            familyGrounded = lowerSource.contains("mac") || lowerSource.contains("맥");
        } else if (lowerCandidate.contains("linux") || lowerCandidate.contains("리눅스")
                || lowerCandidate.contains("ubuntu") || lowerCandidate.contains("우분투")) {
            familyGrounded = lowerSource.contains("linux") || lowerSource.contains("리눅스")
                    || lowerSource.contains("ubuntu") || lowerSource.contains("우분투");
        } else if (lowerCandidate.contains("dos") || lowerCandidate.contains("프리도스")) {
            familyGrounded = lowerSource.contains("dos") || lowerSource.contains("프리도스");
        }
        if (!familyGrounded) {
            return false;
        }
        if (lowerCandidate.contains("11") && !lowerSource.contains("11")) {
            return false;
        }
        if (lowerCandidate.contains("10") && !lowerSource.contains("10")) {
            return false;
        }
        if (lowerCandidate.contains("home")
                && !(lowerSource.contains("home") || lowerSource.contains("홈"))) {
            return false;
        }
        if (lowerCandidate.contains("pro")
                && !(lowerSource.contains("pro") || lowerSource.contains("프로"))) {
            return false;
        }
        Set<String> requiredTokens = Set.of("elite", "tahoe", "sequoia", "sonoma", "ventura");
        for (String token : requiredTokens) {
            if (lowerCandidate.contains(token) && !lowerSource.contains(token)) {
                return false;
            }
        }
        return true;
    }

    private record TokenMatch(int start, int length, String text) {
    }

    private record ModelCandidate(int start, String text, int score) {
    }
}
