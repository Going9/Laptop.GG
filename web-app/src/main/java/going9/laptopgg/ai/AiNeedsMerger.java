package going9.laptopgg.ai;

import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Priority;
import going9.laptopgg.recommendation.Purpose;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class AiNeedsMerger {
    private static final Set<String> MUST_VALUES = Set.of("weight", "ram", "ramUpgrade", "storage", "screen");

    private AiNeedsMerger() {
    }

    static InterpretedNeeds merge(String source, InterpretedNeeds rules, AiNeedsDraft draft) {
        Integer budget = rules.budgetWon() != null ? rules.budgetWon()
                : validBudget(draft.budgetWon()) && TextFacts.hasWonUnit(source, draft.budgetWon())
                ? draft.budgetWon() : null;

        Purpose aiPrimary = parseEnum(Purpose.class, draft.primaryPurpose());
        Purpose primary = aiPrimary != null ? aiPrimary : rules.primaryPurpose();

        List<Purpose> aiSecondary = parseList(draft.secondaryPurposes(), Purpose.class);
        List<Purpose> secondary = aiSecondary.isEmpty() ? rules.secondaryPurposes() : aiSecondary;
        secondary = secondary.stream()
                .filter(purpose -> purpose != primary)
                .distinct()
                .toList();

        Carry aiCarry = parseEnum(Carry.class, draft.carry());
        Carry carry = aiCarry != null ? aiCarry : rules.carry();

        List<OsChoice> aiOs = parseList(draft.allowedOs(), OsChoice.class);
        if (!NeedsRules.allowsSelfInstall(source)) {
            aiOs = aiOs.stream()
                    .filter(choice -> choice != OsChoice.WINDOWS_SELF_INSTALL)
                    .toList();
        }
        List<OsChoice> allowedOs = aiOs.isEmpty() ? rules.allowedOs() : aiOs;
        allowedOs = allowedOs.stream().distinct().sorted(Comparator.comparingInt(Enum::ordinal)).toList();

        Boolean hasWindowsLicense = draft.hasWindowsLicense() != null
                ? draft.hasWindowsLicense() : rules.hasWindowsLicense();

        Priority aiPriority = parseEnum(Priority.class, draft.priority());
        Priority priority = aiPriority != null ? aiPriority : rules.priority();

        Double maxWeight = rules.maxWeightKg();
        Integer minRam = rules.minRamGb();
        Boolean ramUpgradeable = draft.ramUpgradeable() != null
                ? draft.ramUpgradeable() : rules.ramUpgradeable();
        Integer minStorage = rules.minStorageGb();
        Integer minScreen = rules.minScreenInch();
        Integer maxScreen = rules.maxScreenInch();

        LinkedHashSet<String> aiMust = new LinkedHashSet<>();
        if (draft.must() != null) {
            for (String value : draft.must()) {
                if (value == null) {
                    continue;
                }
                String normalized = value.trim();
                for (String allowed : MUST_VALUES) {
                    if (allowed.equalsIgnoreCase(normalized)) {
                        aiMust.add(allowed);
                    }
                }
            }
        }
        LinkedHashSet<String> mustCandidate = new LinkedHashSet<>(rules.must());
        mustCandidate.addAll(aiMust);
        LinkedHashSet<String> must = new LinkedHashSet<>();
        for (String key : mustCandidate) {
            if (valuePresent(key, maxWeight, minRam, ramUpgradeable, minStorage, minScreen, maxScreen)) {
                must.add(key);
            }
        }

        List<String> programs = rules.programs();

        List<Question> questions = NeedsRules.questions(budget, primary, carry, allowedOs);
        return new InterpretedNeeds(
                budget,
                primary,
                secondary,
                carry,
                allowedOs,
                hasWindowsLicense,
                priority,
                maxWeight,
                minRam,
                ramUpgradeable,
                minStorage,
                minScreen,
                maxScreen,
                must,
                programs,
                questions,
                Source.AI);
    }

    private static boolean valuePresent(
            String key,
            Double maxWeight,
            Integer minRam,
            Boolean ramUpgradeable,
            Integer minStorage,
            Integer minScreen,
            Integer maxScreen
    ) {
        return switch (key) {
            case "weight" -> maxWeight != null;
            case "ram" -> minRam != null;
            case "ramUpgrade" -> ramUpgradeable != null;
            case "storage" -> minStorage != null;
            case "screen" -> minScreen != null || maxScreen != null;
            default -> false;
        };
    }

    private static boolean validBudget(Integer value) {
        return value != null && value >= 300_000 && value <= 20_000_000;
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type, String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim()
                .toUpperCase(Locale.ROOT)
                .replace('-', '_')
                .replace(' ', '_');
        try {
            return Enum.valueOf(type, normalized);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static <E extends Enum<E>> List<E> parseList(List<String> values, Class<E> type) {
        if (values == null) {
            return List.of();
        }
        LinkedHashSet<E> parsed = new LinkedHashSet<>();
        for (String value : values) {
            E item = parseEnum(type, value);
            if (item != null) {
                parsed.add(item);
            }
        }
        return new ArrayList<>(parsed);
    }
}
