package going9.laptopgg.advice;

import going9.laptopgg.ai.NeedsTemplateCatalog;
import going9.laptopgg.ai.NeedsTemplateCatalog.Category;
import going9.laptopgg.ai.NeedsTemplateCatalog.Field;
import going9.laptopgg.ai.NeedsTemplateCatalog.FieldType;
import going9.laptopgg.ai.NeedsTemplateMerger;
import going9.laptopgg.ai.NeedsTemplateNumbers;
import going9.laptopgg.ai.NeedsTemplateResult;
import going9.laptopgg.recommendation.Purpose;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Parses new and legacy condition queries and serializes canonical new condition URLs. */
@Service
public class NeedsQueryService {
    private static final int VALUE_MAX_LENGTH = 64;
    private static final Set<String> LEGACY_KEYS = Set.of(
            "purpose", "useCase", "carry", "os", "maxWeight", "maxWeightKg", "minRam", "ramUpgrade",
            "minStorage", "minScreen", "maxScreen", "screenSizes", "must", "license", "priority", "charger");
    private static final Set<String> LEGACY_MUST_FIELDS = Set.of("weight", "ram", "ramUpgrade", "storage", "screen");
    private static final Map<String, Purpose> LEGACY_USE_CASES = Map.ofEntries(
            Map.entry("NOT_SURE", Purpose.DOCUMENT),
            Map.entry("OFFICE_STUDY", Purpose.DOCUMENT),
            Map.entry("PORTABLE_OFFICE", Purpose.DOCUMENT),
            Map.entry("BATTERY_FIRST", Purpose.DOCUMENT),
            Map.entry("CASUAL_GAME", Purpose.LIGHT_GAME),
            Map.entry("ONLINE_GAME", Purpose.LIGHT_GAME),
            Map.entry("AAA_GAME", Purpose.HEAVY_GAME),
            Map.entry("CREATOR", Purpose.PHOTO_DESIGN),
            Map.entry("OFFICE", Purpose.DOCUMENT),
            Map.entry("OFFICE_LOL", Purpose.LIGHT_GAME),
            Map.entry("LIGHT_OFFICE", Purpose.DOCUMENT),
            Map.entry("LIGHT_GAMING", Purpose.LIGHT_GAME),
            Map.entry("MAINSTREAM_GAMING", Purpose.LIGHT_GAME),
            Map.entry("HEAVY_GAMING", Purpose.HEAVY_GAME),
            Map.entry("LONG_BATTERY", Purpose.DOCUMENT));

    private final NeedsTemplateCatalog catalog;

    public NeedsQueryService(NeedsTemplateCatalog catalog) {
        this.catalog = catalog;
    }

    public NeedsParseResult parse(HttpServletRequest request, boolean strict) {
        Map<String, List<String>> params = new LinkedHashMap<>();
        for (Map.Entry<String, String[]> entry : request.getParameterMap().entrySet()) {
            params.put(entry.getKey(), Arrays.asList(entry.getValue() == null ? new String[0] : entry.getValue()));
        }
        return parse(params, strict);
    }

    public NeedsParseResult parse(MultiValueMap<String, String> multi, boolean strict) {
        Map<String, List<String>> params = new LinkedHashMap<>();
        multi.forEach((key, values) -> params.put(key, values == null ? List.of() : values));
        return parse(params, strict);
    }

    public NeedsParseResult parse(Map<String, List<String>> params, boolean strict) {
        Map<String, List<String>> normalized = new LinkedHashMap<>();
        if (params != null) {
            params.forEach((key, values) -> normalized.put(key, values == null ? List.of() : values));
        }
        boolean legacy = !hasNewKey(normalized) && LEGACY_KEYS.stream().anyMatch(key -> hasParam(normalized, key));
        return legacy ? parseLegacy(normalized) : parseNew(normalized, strict);
    }

    public NeedsParseResult parseForm(MultiValueMap<String, String> multi) {
        Map<String, List<String>> params = new LinkedHashMap<>();
        multi.forEach((key, values) -> params.put(key, values == null ? List.of() : values));
        LinkedHashSet<String> errors = new LinkedHashSet<>();
        String baseCategoryRaw = first(params, "baseCategory");
        String baseCategory = null;
        if (baseCategoryRaw != null) {
            String candidate = baseCategoryRaw.toUpperCase(Locale.ROOT);
            if (catalog.category(candidate) != null) {
                baseCategory = candidate;
            }
        }
        List<String> baseAlso = new ArrayList<>();
        for (String raw : values(params, "baseAlso")) {
            String candidate = raw.toUpperCase(Locale.ROOT);
            if (catalog.category(candidate) != null && !baseAlso.contains(candidate)
                    && !candidate.equals(baseCategory)
                    && !NeedsTemplateMerger.samePurpose(catalog, baseCategory, candidate)) {
                baseAlso.add(candidate);
            }
        }
        Integer budget = null;
        String budgetRaw = first(params, "budget");
        if (budgetRaw != null) {
            budget = parseBudgetWon(budgetRaw, errors);
        } else {
            errors.add("예산을 입력해 주세요.");
        }
        String categoryRaw = first(params, "category");
        String category = null;
        if (categoryRaw != null) {
            String candidate = categoryRaw.toUpperCase(Locale.ROOT);
            if (catalog.category(candidate) != null) {
                category = candidate;
            } else {
                errors.add("쓰는 일을 확인해 주세요: " + categoryRaw);
            }
        } else {
            errors.add("쓰는 일을 골라 주세요.");
        }
        List<String> also = new ArrayList<>();
        for (String raw : values(params, "also")) {
            String candidate = raw.toUpperCase(Locale.ROOT);
            if (catalog.category(candidate) == null) {
                errors.add("함께 하는 일을 확인해 주세요: " + raw);
                continue;
            }
            if (!candidate.equals(category) && !also.contains(candidate)
                    && !NeedsTemplateMerger.samePurpose(catalog, category, candidate)) {
                also.add(candidate);
            }
        }
        if (also.size() > 3) {
            errors.add("함께 하는 일은 3개까지 고를 수 있어요.");
            also = new ArrayList<>(also.subList(0, 3));
        }
        RecommendationNeeds baseNeeds = new RecommendationNeeds(baseCategory, baseAlso, budget, List.of());
        NeedsTemplateResult baseTemplate = baseNeeds.baseTemplate(catalog);
        List<NeedsTemplateMerger.Change> hiddenChanges = new ArrayList<>();
        LinkedHashSet<String> hiddenErrors = new LinkedHashSet<>();
        for (String raw : values(params, "existingSet")) {
            parseSet(raw, hiddenChanges, hiddenErrors);
        }
        RecommendationNeeds previousNeeds = new RecommendationNeeds(
                baseCategory, baseAlso, budget, hiddenChanges);
        NeedsTemplateResult previousTemplate = previousNeeds.completedTemplate(catalog);
        LinkedHashMap<String, List<NeedsTemplateMerger.Change>> existingByField = new LinkedHashMap<>();
        for (NeedsTemplateMerger.Change change : hiddenChanges) {
            existingByField.computeIfAbsent(change.field(), ignored -> new ArrayList<>()).add(change);
        }
        List<NeedsTemplateMerger.Change> changes = new ArrayList<>();
        for (Field field : catalog.fields()) {
            NeedsTemplateResult.FieldValue baseValue = baseTemplate.fields().get(field.key());
            Object baseMust = baseValue == null ? null : baseValue.must();
            Object baseWant = baseValue == null ? null : baseValue.want();
            Object displayedMust;
            Object displayedWant;
            if (field.type() == FieldType.ENUM_LIST) {
                List<String> selected = values(params, "must_" + field.key());
                for (String item : selected) {
                    if (!field.values().contains(item)) {
                        errors.add(field.label() + " 값을 확인해 주세요: " + item);
                    }
                }
                displayedMust = selected.isEmpty() ? null : List.copyOf(selected);
                displayedWant = null;
            } else {
                String mustRaw = first(params, "must_" + field.key());
                displayedMust = parseFormValue(field, mustRaw, errors);
                if (field.type() == FieldType.ENUM) {
                    displayedWant = null;
                } else {
                    String wantRaw = first(params, "want_" + field.key());
                    displayedWant = parseFormValue(field, wantRaw, errors);
                }
            }
            List<NeedsTemplateMerger.Change> existing = existingByField.get(field.key());
            if (existing != null) {
                NeedsTemplateResult.FieldValue previous = previousTemplate.fields().get(field.key());
                Object previousMust = previous == null ? null : previous.must();
                Object previousWant = previous == null ? null : previous.want();
                if (Objects.equals(previousMust, displayedMust)
                        && Objects.equals(previousWant, displayedWant)) {
                    changes.addAll(existing);
                    continue;
                }
            }
            if (Objects.equals(baseMust, displayedMust) && Objects.equals(baseWant, displayedWant)) {
                if (existing == null) {
                    continue;
                }
                if (displayedMust == null && displayedWant == null) {
                    changes.add(new NeedsTemplateMerger.Change(field.key(), NeedsTemplateMerger.Change.OFF, null));
                } else if (field.type() == FieldType.ENUM || field.type() == FieldType.ENUM_LIST) {
                    changes.add(new NeedsTemplateMerger.Change(
                            field.key(), NeedsTemplateMerger.Change.MUST, displayedMust));
                } else if (displayedWant != null) {
                    changes.add(new NeedsTemplateMerger.Change(
                            field.key(), NeedsTemplateMerger.Change.WANT, displayedWant));
                } else {
                    changes.add(new NeedsTemplateMerger.Change(
                            field.key(), NeedsTemplateMerger.Change.MUST, displayedMust));
                }
                continue;
            }
            if (displayedMust == null && displayedWant == null) {
                changes.add(new NeedsTemplateMerger.Change(field.key(), NeedsTemplateMerger.Change.OFF, null));
                continue;
            }
            if (field.type() == FieldType.ENUM || field.type() == FieldType.ENUM_LIST) {
                changes.add(new NeedsTemplateMerger.Change(
                        field.key(), NeedsTemplateMerger.Change.MUST, displayedMust));
                continue;
            }
            if (!Objects.equals(baseMust, displayedMust)) {
                changes.add(new NeedsTemplateMerger.Change(field.key(), NeedsTemplateMerger.Change.MUST,
                        displayedMust));
            }
            if (!Objects.equals(baseWant, displayedWant)) {
                changes.add(new NeedsTemplateMerger.Change(field.key(), NeedsTemplateMerger.Change.WANT,
                        displayedWant));
            }
        }
        return new NeedsParseResult(new RecommendationNeeds(category, also, budget, changes),
                List.copyOf(errors), false);
    }

    private Object parseFormValue(Field field, String raw, Set<String> errors) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return catalog.parseValue(field.key(), raw);
        } catch (IllegalArgumentException ex) {
            errors.add(field.label() + " 값을 확인해 주세요: " + raw);
            return null;
        }
    }

    public List<String> changedFields(RecommendationNeeds needs) {
        if (needs == null || needs.changes().isEmpty()) {
            return List.of();
        }
        LinkedHashSet<String> result = new LinkedHashSet<>();
        for (NeedsTemplateMerger.Change change : needs.changes()) {
            if (change != null && catalog.field(change.field()) != null) {
                result.add(change.field());
            }
        }
        return List.copyOf(result);
    }

    public String budgetInputValue(RecommendationNeeds needs) {
        if (needs == null || needs.budgetWon() == null) {
            return "150";
        }
        BigDecimal value = BigDecimal.valueOf(needs.budgetWon())
                .divide(BigDecimal.valueOf(10_000)).stripTrailingZeros();
        return value.toPlainString();
    }

    public boolean hasConditionParams(HttpServletRequest request) {
        for (String key : request.getParameterMap().keySet()) {
            if (ConditionKeys.ALL.contains(key)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasNewKey(Map<String, List<String>> params) {
        return hasParam(params, "category") || hasParam(params, "set");
    }

    private NeedsParseResult parseNew(Map<String, List<String>> params, boolean strict) {
        LinkedHashSet<String> errors = new LinkedHashSet<>();
        String categoryRaw = first(params, "category");
        String category = null;
        if (categoryRaw != null) {
            String candidate = categoryRaw.toUpperCase(Locale.ROOT);
            if (catalog.category(candidate) != null) {
                category = candidate;
            } else {
                errors.add("쓰는 일을 확인해 주세요: " + categoryRaw);
            }
        } else if (strict) {
            errors.add("쓰는 일을 골라 주세요.");
        }
        List<String> also = new ArrayList<>();
        for (String raw : values(params, "also")) {
            String candidate = raw.toUpperCase(Locale.ROOT);
            if (catalog.category(candidate) == null) {
                errors.add("함께 하는 일을 확인해 주세요: " + raw);
                continue;
            }
            if (candidate.equals(category) || also.contains(candidate)
                    || NeedsTemplateMerger.samePurpose(catalog, category, candidate)) {
                continue;
            }
            also.add(candidate);
        }
        if (also.size() > 3) {
            errors.add("함께 하는 일은 3개까지 고를 수 있어요.");
            also = new ArrayList<>(also.subList(0, 3));
        }
        Integer budget = null;
        String budgetRaw = first(params, "budget");
        if (budgetRaw != null) {
            budget = parseBudgetWon(budgetRaw, errors);
        } else if (strict) {
            errors.add("예산을 입력해 주세요.");
        }
        List<NeedsTemplateMerger.Change> changes = new ArrayList<>();
        for (String raw : values(params, "set")) {
            parseSet(raw, changes, errors);
        }
        return new NeedsParseResult(
                new RecommendationNeeds(category, also, budget, changes),
                List.copyOf(errors),
                false);
    }

    private void parseSet(String raw, List<NeedsTemplateMerger.Change> changes, Set<String> errors) {
        if (raw == null || raw.isBlank()) {
            return;
        }
        String[] parts = raw.split(":", 3);
        String fieldKey = parts[0].trim();
        Field field = catalog.field(fieldKey);
        if (field == null) {
            errors.add("조건 이름을 확인해 주세요: " + fieldKey);
            return;
        }
        if (parts.length == 2 && "OFF".equalsIgnoreCase(parts[1].trim())) {
            changes.add(new NeedsTemplateMerger.Change(fieldKey, NeedsTemplateMerger.Change.OFF, null));
            return;
        }
        if (parts.length != 3) {
            errors.add(field.label() + " 조건 값을 확인해 주세요: " + raw);
            return;
        }
        String level = parts[1].trim().toUpperCase(Locale.ROOT);
        if (!NeedsTemplateMerger.Change.MUST.equals(level)
                && !NeedsTemplateMerger.Change.WANT.equals(level)
                && !NeedsTemplateMerger.Change.GUESS.equals(level)) {
            errors.add(field.label() + " 조건 값을 확인해 주세요: " + raw);
            return;
        }
        String rawValue = parts[2].trim();
        if ("OFF".equalsIgnoreCase(rawValue)) {
            changes.add(new NeedsTemplateMerger.Change(fieldKey, level, null));
            return;
        }
        if (rawValue.isEmpty()) {
            errors.add(field.label() + " 조건 값을 확인해 주세요: " + raw);
            return;
        }
        Object value;
        try {
            if (field.type() == FieldType.ENUM_LIST) {
                LinkedHashSet<String> items = new LinkedHashSet<>();
                for (String piece : rawValue.split(",")) {
                    String item = piece.trim();
                    if (item.isEmpty() || !field.values().contains(item)) {
                        throw new IllegalArgumentException("INVALID_VALUE");
                    }
                    items.add(item);
                }
                if (items.isEmpty()) {
                    throw new IllegalArgumentException("INVALID_VALUE");
                }
                value = List.copyOf(items);
            } else {
                value = catalog.parseValue(fieldKey, rawValue);
            }
        } catch (IllegalArgumentException ex) {
            if ("OUT_OF_RANGE".equals(ex.getMessage())) {
                errors.add(field.label() + " 값이 범위를 벗어났어요.");
            } else {
                errors.add(field.label() + " 값을 확인해 주세요: " + rawValue);
            }
            return;
        }
        changes.add(new NeedsTemplateMerger.Change(fieldKey, level, value));
    }

    private NeedsParseResult parseLegacy(Map<String, List<String>> params) {
        LinkedHashSet<String> errors = new LinkedHashSet<>();
        String budgetRaw = first(params, "budget");
        if (budgetRaw == null) {
            budgetRaw = "150";
        }
        Integer budget = parseBudgetWon(budgetRaw, errors);
        if (budget == null && errors.isEmpty()) {
            errors.add("예산을 입력해 주세요.");
        }
        boolean carryProvided = hasParam(params, "carry");
        String carryRaw = first(params, "carry");
        if (carryRaw == null) {
            carryRaw = "SOMETIMES";
        }
        String carry = parseEnum(carryRaw, "휴대 빈도", errors);
        boolean osProvided = params.containsKey("os");
        List<String> osRaw = values(params, "os");
        if (!osProvided) {
            osRaw = List.of("WINDOWS_PREINSTALLED");
        }
        List<String> os = new ArrayList<>();
        if (osRaw.isEmpty()) {
            errors.add("사용할 운영체제를 하나 이상 선택해 주세요.");
        } else {
            for (String raw : osRaw) {
                String normalized = raw.toUpperCase(Locale.ROOT);
                if (!List.of("WINDOWS_PREINSTALLED", "WINDOWS_SELF_INSTALL", "MACOS").contains(normalized)) {
                    errors.add("운영체제 조건을 확인해 주세요: " + raw);
                } else if (!os.contains(normalized)) {
                    os.add(normalized);
                }
            }
        }
        Purpose purpose = parseLegacyPurpose(params, errors);
        String category = purpose == null ? null : categoryForLegacy(purpose, carry, os);
        List<String> also = new ArrayList<>();
        for (String raw : values(params, "also")) {
            Purpose secondary = parseLegacyPurposeValue(raw);
            if (secondary == null) {
                errors.add("부가 용도를 확인해 주세요: " + raw);
                continue;
            }
            String mapped = categoryForLegacy(secondary, carry, List.of("WINDOWS_PREINSTALLED"));
            if (mapped != null && !mapped.equals(category) && !also.contains(mapped)
                    && !NeedsTemplateMerger.samePurpose(catalog, category, mapped)) {
                also.add(mapped);
            }
        }
        if (also.size() > 3) {
            errors.add("함께 하는 일은 3개까지 고를 수 있어요.");
            also = new ArrayList<>(also.subList(0, 3));
        }
        Set<String> must = new LinkedHashSet<>();
        for (String raw : values(params, "must")) {
            if (!LEGACY_MUST_FIELDS.contains(raw)) {
                errors.add("필수 조건 이름을 확인해 주세요: " + raw);
            } else {
                must.add(raw);
            }
        }
        String maxWeight = firstNonBlank(first(params, "maxWeight"), first(params, "maxWeightKg"));
        if (maxWeight == null) {
            maxWeight = first(params, "maxWeightKg");
        }
        if (maxWeight != null && first(params, "maxWeight") == null && first(params, "maxWeightKg") != null) {
            must.add("weight");
        }
        List<NeedsTemplateMerger.Change> changes = new ArrayList<>();
        if (category != null) {
            if (carryProvided && carry != null) {
                changes.add(new NeedsTemplateMerger.Change("carry", NeedsTemplateMerger.Change.MUST, carry));
            }
            if (osProvided && !os.isEmpty()) {
                changes.add(new NeedsTemplateMerger.Change("os", NeedsTemplateMerger.Change.MUST, List.copyOf(os)));
            }
        }
        if (maxWeight != null) {
            addNumericChange("weight", maxWeight, must.contains("weight"), changes, errors, "최대 무게");
        }
        String minRam = first(params, "minRam");
        if (minRam != null) {
            addIntegerChange("ram", minRam, must.contains("ram"), changes, errors, "최소 RAM", 1, 2048);
        }
        String ramUpgrade = first(params, "ramUpgrade");
        if (ramUpgrade != null) {
            Boolean parsed = parseLegacyBoolean(ramUpgrade, "RAM 증설 가능", errors);
            if (parsed != null) {
                changes.add(new NeedsTemplateMerger.Change(
                        "ramUpgrade", must.contains("ramUpgrade")
                                ? NeedsTemplateMerger.Change.MUST : NeedsTemplateMerger.Change.WANT, parsed));
            }
        }
        String minStorage = first(params, "minStorage");
        if (minStorage != null) {
            addIntegerChange("storage", minStorage, must.contains("storage"), changes, errors,
                    "최소 저장 공간", 1, 131072);
        }
        String minScreen = first(params, "minScreen");
        String maxScreen = first(params, "maxScreen");
        List<Integer> legacySizes = legacySizes(values(params, "screenSizes"), errors);
        if (minScreen == null && maxScreen == null && !legacySizes.isEmpty()) {
            minScreen = String.valueOf(legacySizes.stream().min(Integer::compare).orElseThrow());
            maxScreen = String.valueOf(legacySizes.stream().max(Integer::compare).orElseThrow());
            must.add("screen");
        }
        if (minScreen != null) {
            addIntegerChange("screenMin", minScreen, must.contains("screen"), changes, errors,
                    "최소 화면 크기", 1, 30);
        }
        if (maxScreen != null) {
            addIntegerChange("screenMax", maxScreen, must.contains("screen"), changes, errors,
                    "최대 화면 크기", 1, 30);
        }
        String license = first(params, "license");
        if (license != null) {
            Boolean parsed = parseLegacyBoolean(license, "윈도우 라이선스 보유", errors);
            if (Boolean.TRUE.equals(parsed)) {
                changes.add(new NeedsTemplateMerger.Change("license", NeedsTemplateMerger.Change.MUST, true));
            }
        }
        String priorityRaw = first(params, "priority");
        if (priorityRaw != null) {
            String priority = parseEnum(priorityRaw, "우선순위", errors);
            if (priority != null && !"BALANCED".equals(priority)) {
                if ("PERFORMANCE".equals(priority) || "PORTABILITY".equals(priority)) {
                    changes.add(new NeedsTemplateMerger.Change("priority", NeedsTemplateMerger.Change.MUST, priority));
                } else {
                    errors.add("우선순위 값을 확인해 주세요: " + priorityRaw);
                }
            }
        }
        String charger = first(params, "charger");
        if (charger != null) {
            Boolean parsed = parseLegacyBoolean(charger, "충전기 휴대", errors);
            if (Boolean.TRUE.equals(parsed)) {
                changes.add(new NeedsTemplateMerger.Change("charger", NeedsTemplateMerger.Change.MUST, true));
            }
        }
        RecommendationNeeds needs = new RecommendationNeeds(category, also, budget, changes);
        return new NeedsParseResult(needs, List.copyOf(errors), true);
    }

    private void addNumericChange(
            String fieldKey, String raw, boolean must, List<NeedsTemplateMerger.Change> changes,
            Set<String> errors, String label) {
        try {
            double value = Double.parseDouble(raw.trim());
            if (!Double.isFinite(value) || value <= 0 || value > 20) {
                errors.add(label + "은(는) 0보다 크고 20kg 이하여야 해요.");
                return;
            }
            Object parsed = catalog.parseValue(fieldKey, raw);
            changes.add(new NeedsTemplateMerger.Change(fieldKey,
                    must ? NeedsTemplateMerger.Change.MUST : NeedsTemplateMerger.Change.WANT, parsed));
        } catch (NumberFormatException ex) {
            errors.add(label + "은(는) 숫자로 입력해 주세요.");
        } catch (IllegalArgumentException ex) {
            if ("OUT_OF_RANGE".equals(ex.getMessage())) {
                Field field = catalog.field(fieldKey);
                errors.add(label + "은(는) " + compact(field.min()) + "~" + compact(field.max())
                        + field.unit() + "로 입력해 주세요.");
            } else {
                errors.add(label + " 값을 확인해 주세요: " + raw);
            }
        }
    }

    private void addIntegerChange(
            String fieldKey, String raw, boolean must, List<NeedsTemplateMerger.Change> changes,
            Set<String> errors, String label, int oldMin, int oldMax) {
        try {
            int value = Integer.parseInt(raw.trim());
            if (value < oldMin || value > oldMax) {
                errors.add(label + " 값을 확인해 주세요: " + raw);
                return;
            }
            Object parsed = catalog.parseValue(fieldKey, raw);
            changes.add(new NeedsTemplateMerger.Change(fieldKey,
                    must ? NeedsTemplateMerger.Change.MUST : NeedsTemplateMerger.Change.WANT, parsed));
        } catch (NumberFormatException ex) {
            errors.add(label + "은(는) 정수로 입력해 주세요.");
        } catch (IllegalArgumentException ex) {
            Field field = catalog.field(fieldKey);
            errors.add(label + "은(는) " + compact(field.min()) + "~" + compact(field.max())
                    + (field.unit() == null ? "" : field.unit()) + "로 입력해 주세요.");
        }
    }

    private Purpose parseLegacyPurpose(Map<String, List<String>> params, Set<String> errors) {
        String rawPurpose = first(params, "purpose");
        if (rawPurpose != null) {
            Purpose direct = parseLegacyPurposeValue(rawPurpose);
            if (direct != null) {
                return direct;
            }
            errors.add("주 용도를 확인해 주세요: " + rawPurpose);
            return null;
        }
        String rawUseCase = first(params, "useCase");
        if (rawUseCase != null) {
            Purpose parsed = parseLegacyPurposeValue(rawUseCase);
            if (parsed != null) {
                return parsed;
            }
            errors.add("주 용도를 확인해 주세요: " + rawUseCase);
            return null;
        }
        return Purpose.DOCUMENT;
    }

    private static Purpose parseLegacyPurposeValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String value = raw.trim();
        try {
            return Purpose.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return LEGACY_USE_CASES.get(value.toUpperCase(Locale.ROOT));
        }
    }

    private static String categoryForLegacy(Purpose purpose, String carry, List<String> os) {
        if (purpose == Purpose.DOCUMENT && os.size() == 1 && "MACOS".equals(os.get(0))) {
            return "MACBOOK";
        }
        return switch (purpose) {
            case DOCUMENT -> "DAILY".equals(carry) ? "STUDENT" : "OFFICE";
            case CODING -> "DEVELOPER";
            case PHOTO_DESIGN -> "PHOTO";
            case VIDEO_EDIT -> "VIDEO";
            case LIGHT_GAME -> "LIGHT_GAME";
            case HEAVY_GAME -> "HEAVY_GAME";
            case CAD_3D -> "CAD";
        };
    }

    private List<Integer> legacySizes(List<String> rawValues, Set<String> errors) {
        List<Integer> result = new ArrayList<>();
        for (String raw : rawValues) {
            for (String part : raw.split(",")) {
                String value = part.trim();
                if (value.isEmpty()) {
                    continue;
                }
                try {
                    int size = Integer.parseInt(value);
                    if (size < 1 || size > 30) {
                        errors.add("화면 크기 값을 확인해 주세요: " + value);
                    } else {
                        result.add(size);
                    }
                } catch (NumberFormatException ex) {
                    errors.add("화면 크기 값을 확인해 주세요: " + value);
                }
            }
        }
        return result;
    }

    private static boolean parseLegacyBoolean(String raw, String label, Set<String> errors) {
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        if (Set.of("true", "1", "on", "yes", "y").contains(normalized)) {
            return true;
        }
        if (Set.of("false", "0", "off", "no", "n").contains(normalized)) {
            return false;
        }
        errors.add(label + " 값은 true 또는 false로 입력해 주세요.");
        return false;
    }

    private static String parseEnum(String raw, String label, Set<String> errors) {
        String value = raw == null ? null : raw.trim();
        if (value == null || value.isEmpty()) {
            errors.add(label + "을(를) 선택해 주세요.");
            return null;
        }
        String normalized = value.toUpperCase(Locale.ROOT);
        if ("휴대 빈도".equals(label)) {
            if (!List.of("DAILY", "SOMETIMES", "HOME").contains(normalized)) {
                errors.add(label + " 값을 확인해 주세요: " + value);
                return null;
            }
            return normalized;
        }
        if ("우선순위".equals(label)) {
            if (!List.of("BALANCED", "PERFORMANCE", "PORTABILITY").contains(normalized)) {
                errors.add(label + " 값을 확인해 주세요: " + value);
                return null;
            }
            return normalized;
        }
        errors.add(label + " 값을 확인해 주세요: " + value);
        return null;
    }

    private static Integer parseBudgetWon(String raw, Set<String> errors) {
        String value = stripToNull(raw);
        if (value == null) {
            return null;
        }
        String normalized = value.replace(",", "").replace(" ", "");
        boolean manwon = false;
        boolean explicitWon = false;
        if (normalized.endsWith("만원")) {
            normalized = normalized.substring(0, normalized.length() - 2);
            manwon = true;
        } else if (normalized.endsWith("만")) {
            normalized = normalized.substring(0, normalized.length() - 1);
            manwon = true;
        } else if (normalized.endsWith("원")) {
            normalized = normalized.substring(0, normalized.length() - 1);
            explicitWon = true;
        }
        try {
            BigDecimal number = new BigDecimal(normalized);
            if (!manwon && !explicitWon && number.compareTo(BigDecimal.valueOf(10_000)) < 0) {
                manwon = true;
            }
            BigDecimal won = manwon ? number.multiply(BigDecimal.valueOf(10_000)) : number;
            if (won.stripTrailingZeros().scale() > 0) {
                errors.add("예산은 1원 단위로 입력해 주세요.");
                return null;
            }
            if (won.compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) > 0) {
                errors.add("예산이 너무 커요.");
                return null;
            }
            if (won.signum() <= 0) {
                errors.add("예산은 0원보다 커야 해요.");
                return null;
            }
            return won.intValueExact();
        } catch (NumberFormatException | ArithmeticException ex) {
            errors.add("예산은 숫자로 입력해 주세요.");
            return null;
        }
    }

    public Map<String, List<String>> toQueryParams(RecommendationNeeds needs) {
        LinkedHashMap<String, List<String>> params = new LinkedHashMap<>();
        if (needs == null) {
            return params;
        }
        if (needs.category() != null) {
            params.put("category", List.of(needs.category()));
        }
        if (!needs.also().isEmpty()) {
            params.put("also", List.copyOf(needs.also()));
        }
        if (needs.budgetWon() != null) {
            params.put("budget", List.of(String.valueOf(needs.budgetWon())));
        }
        List<String> sets = setParams(needs);
        if (!sets.isEmpty()) {
            params.put("set", sets);
        }
        return params;
    }

    private List<String> setParams(RecommendationNeeds needs) {
        LinkedHashMap<String, List<NeedsTemplateMerger.Change>> grouped = new LinkedHashMap<>();
        for (NeedsTemplateMerger.Change change : needs.changes()) {
            if (change != null && change.field() != null && catalog.field(change.field()) != null) {
                grouped.computeIfAbsent(change.field(), ignored -> new ArrayList<>()).add(change);
            }
        }
        NeedsTemplateResult completed = needs.completedTemplate(catalog);
        List<String> sets = new ArrayList<>();
        for (Map.Entry<String, List<NeedsTemplateMerger.Change>> entry : grouped.entrySet()) {
            String key = entry.getKey();
            Field field = catalog.field(key);
            if (field == null) {
                continue;
            }
            List<NeedsTemplateMerger.Change> fieldChanges = entry.getValue();
            boolean off = fieldChanges.stream().anyMatch(change -> NeedsTemplateMerger.Change.OFF.equals(change.level()));
            NeedsTemplateResult.FieldValue after = completed.fields().get(key);
            if (off || after == null || (after.must() == null && after.want() == null)) {
                sets.add(key + ":OFF");
                continue;
            }
            if (field.type() == FieldType.ENUM || field.type() == FieldType.ENUM_LIST) {
                NeedsTemplateMerger.Change picked = null;
                boolean anyMust = false;
                for (NeedsTemplateMerger.Change change : fieldChanges) {
                    if (change.value() != null) {
                        picked = change;
                        if (NeedsTemplateMerger.Change.MUST.equals(change.level())) {
                            anyMust = true;
                        }
                    }
                }
                if (picked == null) {
                    sets.add(key + ":OFF");
                } else {
                    String level = anyMust ? NeedsTemplateMerger.Change.MUST : picked.level();
                    sets.add(key + ":" + level + ":" + NeedsTemplateNumbers.format(picked.value()));
                }
                continue;
            }
            NeedsTemplateMerger.Change must = null;
            NeedsTemplateMerger.Change want = null;
            NeedsTemplateMerger.Change guess = null;
            boolean mustTouched = false;
            boolean wantTouched = false;
            boolean guessTouched = false;
            for (NeedsTemplateMerger.Change change : fieldChanges) {
                if (NeedsTemplateMerger.Change.MUST.equals(change.level())) {
                    must = change;
                    mustTouched = true;
                } else if (NeedsTemplateMerger.Change.WANT.equals(change.level())) {
                    want = change;
                    wantTouched = true;
                } else if (NeedsTemplateMerger.Change.GUESS.equals(change.level())) {
                    guess = change;
                    guessTouched = true;
                }
            }
            if (mustTouched) {
                sets.add(key + ":MUST:" + (must.value() == null ? "OFF"
                        : NeedsTemplateNumbers.format(must.value())));
            }
            if (wantTouched && (want.value() != null || !mustTouched || must.value() == null)) {
                sets.add(key + ":WANT:" + (want.value() == null ? "OFF"
                        : NeedsTemplateNumbers.format(want.value())));
            }
            if (guessTouched && guess.value() != null) {
                sets.add(key + ":GUESS:" + NeedsTemplateNumbers.format(guess.value()));
            }
        }
        return sets;
    }

    private static boolean hasParam(Map<String, List<String>> params, String key) {
        for (String value : params.getOrDefault(key, List.of())) {
            if (value != null && !value.isBlank()) {
                return true;
            }
        }
        return false;
    }

    private static String first(Map<String, List<String>> params, String key) {
        String result = null;
        for (String value : params.getOrDefault(key, List.of())) {
            if (value != null) {
                result = InputTextSanitizer.clean(value, VALUE_MAX_LENGTH);
                break;
            }
        }
        return stripToNull(result);
    }

    private static String firstNonBlank(String first, String second) {
        return first != null ? first : stripToNull(second);
    }

    private static List<String> values(Map<String, List<String>> params, String key) {
        List<String> result = new ArrayList<>();
        for (String value : params.getOrDefault(key, List.of())) {
            String cleaned = InputTextSanitizer.clean(value, VALUE_MAX_LENGTH);
            if (cleaned != null && !cleaned.isBlank()) {
                result.add(cleaned.trim());
            }
        }
        return result;
    }

    private static String stripToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String compact(double value) {
        if (value == Math.rint(value)) {
            return Long.toString((long) value);
        }
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    private static final class InputTextSanitizer {
        static String clean(String value, int maxLength) {
            if (value == null) {
                return null;
            }
            StringBuilder builder = new StringBuilder();
            value.codePoints().forEach(codePoint -> {
                if (!Character.isISOControl(codePoint) && Character.getType(codePoint) != Character.FORMAT) {
                    builder.appendCodePoint(codePoint);
                }
            });
            String result = builder.toString();
            return result.length() <= maxLength ? result : result.substring(0, maxLength);
        }
    }
}
