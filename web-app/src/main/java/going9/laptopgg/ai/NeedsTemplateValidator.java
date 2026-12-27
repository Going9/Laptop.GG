package going9.laptopgg.ai;

import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Priority;
import going9.laptopgg.recommendation.Purpose;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static going9.laptopgg.ai.NeedsTemplatePreviewResponse.DroppedValue;

final class NeedsTemplateValidator {
    private static final Set<String> FLEXIBLE_VALUES = Set.of("weight", "ram", "ramUpgrade", "storage", "screen");
    private static final Pattern NUMBER = Pattern.compile(
            "(?<![\\d,.])(\\d[\\d,]*(?:\\.\\d+)?)\\s*"
                    + "(만\\s*원|만|천\\s*원|원|tb|테라바이트|테라|gb|기가바이트|기가|kg|킬로그램|킬로|키로|그램|g(?![a-z])|inch|인치|형|\"|″)?",
            Pattern.CASE_INSENSITIVE);
    private static final String KOREAN_DIGITS = "[영공일이삼사오육륙칠팔구십백천]";
    private static final Pattern KOREAN_BUDGET_MAN = Pattern.compile(
            "(?<![0-9가-힣])(" + KOREAN_DIGITS + "+)\\s*만\\s*원?", Pattern.CASE_INSENSITIVE);
    private static final Pattern KOREAN_BUDGET_WON = Pattern.compile(
            "(?<![0-9가-힣])(" + KOREAN_DIGITS + "+)\\s*원", Pattern.CASE_INSENSITIVE);
    private static final Pattern KOREAN_UNIT = Pattern.compile(
            "(?<![0-9가-힣])(" + KOREAN_DIGITS + "+)\\s*"
                    + "(tb|테라바이트|테라|gb|기가바이트|기가|kg|킬로그램|킬로|키로|그램|g|inch|인치|형)",
            Pattern.CASE_INSENSITIVE);

    private NeedsTemplateValidator() {
    }

    static Validation validate(String text, NeedsTemplateDraft draft) {
        List<DroppedValue> dropped = new ArrayList<>();
        List<Fact> facts = facts(text);

        Integer budget = draft.budget();
        if (budget != null && (!inRange(budget, 300_000, 20_000_000) || !hasBudgetEvidence(facts, budget))) {
            dropped.add(new DroppedValue("budget", budget));
            budget = null;
        }

        Purpose purpose = enumValue(Purpose.class, draft.purpose(), "purpose", dropped);
        List<Purpose> also = enumList(Purpose.class, draft.also(), "also", 3, dropped);
        Carry carry = enumValue(Carry.class, draft.carry(), "carry", dropped);
        List<OsChoice> os = enumList(OsChoice.class, draft.os(), "os", Integer.MAX_VALUE, dropped);
        Priority priority = enumValue(Priority.class, draft.priority(), "priority", dropped);

        Double maxWeight = draft.maxWeight();
        if (maxWeight != null && (!Double.isFinite(maxWeight) || maxWeight < 0.5 || maxWeight > 5
                || !hasWeightEvidence(facts, maxWeight))) {
            dropped.add(new DroppedValue("maxWeight", maxWeight));
            maxWeight = null;
        }

        Integer minRam = draft.minRam();
        if (minRam != null && (!inRange(minRam, 4, 256) || !hasExactEvidence(facts, minRam))) {
            dropped.add(new DroppedValue("minRam", minRam));
            minRam = null;
        }

        Integer minStorage = draft.minStorage();
        if (minStorage != null && (!inRange(minStorage, 128, 8192) || !hasExactEvidence(facts, minStorage))) {
            dropped.add(new DroppedValue("minStorage", minStorage));
            minStorage = null;
        }

        Integer minScreen = draft.minScreen();
        if (minScreen != null && (!inRange(minScreen, 10, 18) || !hasExactEvidence(facts, minScreen))) {
            dropped.add(new DroppedValue("minScreen", minScreen));
            minScreen = null;
        }

        Integer maxScreen = draft.maxScreen();
        if (maxScreen != null && (!inRange(maxScreen, 10, 18) || !hasExactEvidence(facts, maxScreen))) {
            dropped.add(new DroppedValue("maxScreen", maxScreen));
            maxScreen = null;
        }

        List<String> flexible = flexibleValues(draft.flexible(), dropped);
        List<String> unsupported = unsupportedValues(text, draft.unsupported(), dropped);

        List<String> must = new ArrayList<>();
        LinkedHashSet<String> flexibleSet = new LinkedHashSet<>(flexible);
        if (maxWeight != null && !flexibleSet.contains("weight")) must.add("weight");
        if (minRam != null && !flexibleSet.contains("ram")) must.add("ram");
        if (draft.ramUpgrade() != null && !flexibleSet.contains("ramUpgrade")) must.add("ramUpgrade");
        if (minStorage != null && !flexibleSet.contains("storage")) must.add("storage");
        if ((minScreen != null || maxScreen != null) && !flexibleSet.contains("screen")) must.add("screen");

        NeedsTemplateResult result = new NeedsTemplateResult(
                budget, purpose, also, carry, os, draft.license(), draft.charger(), priority,
                maxWeight, minRam, draft.ramUpgrade(), minStorage, minScreen, maxScreen,
                flexible, must, unsupported);
        return new Validation(result, dropped);
    }

    private static <E extends Enum<E>> E enumValue(
            Class<E> type, String raw, String field, List<DroppedValue> dropped) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Enum.valueOf(type, raw.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            dropped.add(new DroppedValue(field, raw));
            return null;
        }
    }

    private static <E extends Enum<E>> List<E> enumList(
            Class<E> type, List<String> raw, String field, int max, List<DroppedValue> dropped) {
        List<E> result = new ArrayList<>();
        if (raw == null) {
            return result;
        }
        for (String value : raw) {
            if (value == null || value.isBlank()) {
                continue;
            }
            E parsed = enumValue(type, value, field, dropped);
            if (parsed == null) {
                continue;
            }
            if (result.contains(parsed)) {
                continue;
            }
            if (result.size() >= max) {
                dropped.add(new DroppedValue(field, value));
                continue;
            }
            result.add(parsed);
        }
        return result;
    }

    private static List<String> flexibleValues(List<String> raw, List<DroppedValue> dropped) {
        List<String> result = new ArrayList<>();
        if (raw == null) {
            return result;
        }
        for (String value : raw) {
            if (value == null || value.isBlank()) {
                continue;
            }
            String normalized = value.strip();
            if (!FLEXIBLE_VALUES.contains(normalized)) {
                dropped.add(new DroppedValue("flexible", value));
                continue;
            }
            if (!result.contains(normalized)) {
                result.add(normalized);
            }
        }
        return result;
    }

    private static List<String> unsupportedValues(
            String text, List<String> raw, List<DroppedValue> dropped) {
        List<String> result = new ArrayList<>();
        if (raw == null) {
            return result;
        }
        for (String value : raw) {
            if (value == null || value.isBlank()) {
                continue;
            }
            if (result.size() >= 5) {
                dropped.add(new DroppedValue("unsupported", value));
                continue;
            }
            if (text.contains(value)) {
                result.add(value);
            } else {
                dropped.add(new DroppedValue("unsupported", value));
            }
        }
        return result;
    }

    private static boolean inRange(long value, long min, long max) {
        return value >= min && value <= max;
    }

    private static boolean hasBudgetEvidence(List<Fact> facts, long value) {
        for (Fact fact : facts) {
            if (fact.budget && value >= fact.value && value - fact.value <= 1_000_000.0) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasWeightEvidence(List<Fact> facts, double value) {
        for (Fact fact : facts) {
            if (Math.abs(value - fact.value) <= 0.6 + 1e-9) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasExactEvidence(List<Fact> facts, double value) {
        for (Fact fact : facts) {
            if (Math.abs(value - fact.value) <= 1e-9) {
                return true;
            }
        }
        return false;
    }

    private static List<Fact> facts(String text) {
        List<Fact> result = new ArrayList<>();
        Matcher matcher = NUMBER.matcher(text);
        while (matcher.find()) {
            double number;
            try {
                number = Double.parseDouble(matcher.group(1).replace(",", ""));
            } catch (NumberFormatException ex) {
                continue;
            }
            addFact(result, number, matcher.group(2));
        }
        Matcher koreanBudgetMan = KOREAN_BUDGET_MAN.matcher(text);
        while (koreanBudgetMan.find()) {
            result.add(new Fact(parseKorean(koreanBudgetMan.group(1)) * 10_000.0, true));
        }
        Matcher koreanBudgetWon = KOREAN_BUDGET_WON.matcher(text);
        while (koreanBudgetWon.find()) {
            result.add(new Fact(parseKorean(koreanBudgetWon.group(1)), true));
        }
        Matcher koreanUnit = KOREAN_UNIT.matcher(text);
        while (koreanUnit.find()) {
            addFact(result, parseKorean(koreanUnit.group(1)), koreanUnit.group(2));
        }
        return result;
    }

    private static void addFact(List<Fact> result, double number, String rawUnit) {
        if (rawUnit == null || rawUnit.isBlank()) {
            result.add(new Fact(number, false));
            return;
        }
        String unit = rawUnit.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
        switch (unit) {
            case "만원", "만" -> result.add(new Fact(number * 10_000.0, true));
            case "천원" -> result.add(new Fact(number * 1_000.0, true));
            case "원" -> result.add(new Fact(number, true));
            case "tb", "테라바이트", "테라" -> result.add(new Fact(number * 1024.0, false));
            case "gb", "기가바이트", "기가" -> result.add(new Fact(number, false));
            case "kg", "킬로그램", "킬로", "키로" -> result.add(new Fact(number, false));
            case "g", "그램" -> result.add(new Fact(number / 1000.0, false));
            case "inch", "인치", "형", "\"", "″" -> result.add(new Fact(number, false));
            default -> result.add(new Fact(number, false));
        }
    }

    private static long parseKorean(String raw) {
        long total = 0;
        long section = 0;
        long current = 0;
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            int digit = switch (ch) {
                case '영', '공' -> 0;
                case '일' -> 1;
                case '이' -> 2;
                case '삼' -> 3;
                case '사' -> 4;
                case '오' -> 5;
                case '육', '륙' -> 6;
                case '칠' -> 7;
                case '팔' -> 8;
                case '구' -> 9;
                default -> -1;
            };
            if (digit >= 0) {
                current = digit;
            } else if (ch == '십' || ch == '백' || ch == '천') {
                int multiplier = ch == '십' ? 10 : ch == '백' ? 100 : 1000;
                section += (current == 0 ? 1 : current) * multiplier;
                current = 0;
            } else if (ch == '만') {
                section += current;
                total += section * 10_000L;
                section = 0;
                current = 0;
            }
        }
        return total + section + current;
    }

    record Validation(NeedsTemplateResult result, List<DroppedValue> dropped) {
    }

    private record Fact(double value, boolean budget) {
    }
}
