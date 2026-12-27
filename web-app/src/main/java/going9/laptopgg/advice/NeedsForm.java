package going9.laptopgg.advice;

import going9.laptopgg.catalog.InputText;
import going9.laptopgg.recommendation.BuyerNeeds;
import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.Constraints;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Priority;
import going9.laptopgg.recommendation.Purpose;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** GET query form for recommendation conditions. */
public class NeedsForm {
    public static final List<String> MUST_VALUES = List.of("weight", "ram", "ramUpgrade", "storage", "screen");
    private static final int VALUE_MAX_LENGTH = 64;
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

    private String budget = "150";
    private boolean budgetProvided;
    private String purpose;
    private boolean purposeProvided;
    private List<String> also = new ArrayList<>();
    private String carry = "SOMETIMES";
    private boolean carryProvided;
    private List<String> os = new ArrayList<>(List.of("WINDOWS_PREINSTALLED"));
    private String license = "false";
    private String priority = "BALANCED";
    private String charger = "false";
    private String maxWeight;
    private String minRam;
    private String ramUpgrade;
    private String minStorage;
    private String minScreen;
    private String maxScreen;
    private List<String> must = new ArrayList<>();
    private String useCase;
    private String maxWeightKg;
    private List<String> screenSizes = new ArrayList<>();

    public NeedsForm() {
    }

    public String getBudget() { return budget; }
    public void setBudget(String budget) { this.budget = InputText.sanitize(budget, VALUE_MAX_LENGTH); this.budgetProvided = true; }
    public boolean isBudgetProvided() { return budgetProvided; }
    public boolean isPurposeProvided() { return purposeProvided; }
    public boolean isCarryProvided() { return carryProvided; }
    public String getPurpose() {
        Purpose effective = effectivePurpose();
        if (effective != null) return effective.name();
        return purposeProvided || stripToNull(purpose) != null || stripToNull(useCase) != null ? "" : "DOCUMENT";
    }
    public void setPurpose(String purpose) {
        this.purpose = InputText.sanitize(purpose, VALUE_MAX_LENGTH);
        this.purposeProvided = true;
    }
    public List<String> getAlso() { return also; }
    public void setAlso(List<String> also) { this.also = sanitizeList(also, VALUE_MAX_LENGTH); }
    public String getCarry() { return carry; }
    public void setCarry(String carry) { this.carry = InputText.sanitize(carry, VALUE_MAX_LENGTH); this.carryProvided = true; }
    public List<String> getOs() { return os; }
    public void setOs(List<String> os) { this.os = sanitizeList(os, VALUE_MAX_LENGTH); }
    public String getLicense() { return license; }
    public void setLicense(String license) { this.license = InputText.sanitize(license, VALUE_MAX_LENGTH); }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = InputText.sanitize(priority, VALUE_MAX_LENGTH); }
    public String getCharger() { return charger; }
    public void setCharger(String charger) { this.charger = InputText.sanitize(charger, VALUE_MAX_LENGTH); }
    public String getMaxWeight() { return maxWeight; }
    public void setMaxWeight(String maxWeight) { this.maxWeight = InputText.sanitize(maxWeight, VALUE_MAX_LENGTH); }
    public String getMinRam() { return minRam; }
    public void setMinRam(String minRam) { this.minRam = InputText.sanitize(minRam, VALUE_MAX_LENGTH); }
    public String getRamUpgrade() { return ramUpgrade; }
    public void setRamUpgrade(String ramUpgrade) { this.ramUpgrade = InputText.sanitize(ramUpgrade, VALUE_MAX_LENGTH); }
    public String getMinStorage() { return minStorage; }
    public void setMinStorage(String minStorage) { this.minStorage = InputText.sanitize(minStorage, VALUE_MAX_LENGTH); }
    public String getMinScreen() { return minScreen; }
    public void setMinScreen(String minScreen) { this.minScreen = InputText.sanitize(minScreen, VALUE_MAX_LENGTH); }
    public String getMaxScreen() { return maxScreen; }
    public void setMaxScreen(String maxScreen) { this.maxScreen = InputText.sanitize(maxScreen, VALUE_MAX_LENGTH); }
    public List<String> getMust() { return must; }
    public void setMust(List<String> must) { this.must = sanitizeList(must, VALUE_MAX_LENGTH); }
    public String getUseCase() { return useCase; }
    public void setUseCase(String useCase) { this.useCase = InputText.sanitize(useCase, VALUE_MAX_LENGTH); }
    public String getMaxWeightKg() { return maxWeightKg; }
    public void setMaxWeightKg(String maxWeightKg) { this.maxWeightKg = InputText.sanitize(maxWeightKg, VALUE_MAX_LENGTH); }
    public List<String> getScreenSizes() { return screenSizes; }
    public void setScreenSizes(List<String> screenSizes) {
        this.screenSizes = sanitizeList(screenSizes, VALUE_MAX_LENGTH);
    }

    private static List<String> sanitizeList(List<String> values, int maxLength) {
        if (values == null) {
            return new ArrayList<>();
        }
        List<String> result = new ArrayList<>(values.size());
        for (String value : values) {
            result.add(InputText.sanitize(value, maxLength));
        }
        return result;
    }

    public NeedsForm copy() {
        NeedsForm copy = new NeedsForm();
        copy.budget = budget;
        copy.budgetProvided = budgetProvided;
        copy.purpose = purpose;
        copy.purposeProvided = purposeProvided;
        copy.also = new ArrayList<>(also);
        copy.carry = carry;
        copy.carryProvided = carryProvided;
        copy.os = new ArrayList<>(os);
        copy.license = license;
        copy.priority = priority;
        copy.charger = charger;
        copy.maxWeight = maxWeight;
        copy.minRam = minRam;
        copy.ramUpgrade = ramUpgrade;
        copy.minStorage = minStorage;
        copy.minScreen = minScreen;
        copy.maxScreen = maxScreen;
        copy.must = new ArrayList<>(must);
        copy.useCase = useCase;
        copy.maxWeightKg = maxWeightKg;
        copy.screenSizes = new ArrayList<>(screenSizes);
        return copy;
    }

    public List<String> validate() {
        return List.copyOf(new LinkedHashSet<>(parseAll().errors()));
    }

    public BuyerNeeds toBuyerNeeds() {
        Parsed parsed = parseAll();
        if (!parsed.errors().isEmpty()) {
            throw new NeedsValidationException(List.copyOf(new LinkedHashSet<>(parsed.errors())));
        }
        Set<String> mustFields = parsed.mustFields();
        Constraints required = new Constraints(
                mustFields.contains("weight") ? parsed.weight() : null,
                mustFields.contains("ram") ? parsed.ram() : null,
                mustFields.contains("ramUpgrade") ? parsed.upgradeable() : null,
                mustFields.contains("storage") ? parsed.storage() : null,
                mustFields.contains("screen") ? parsed.screen().min() : null,
                mustFields.contains("screen") ? parsed.screen().max() : null);
        Constraints preferred = new Constraints(
                mustFields.contains("weight") ? null : parsed.weight(),
                mustFields.contains("ram") ? null : parsed.ram(),
                mustFields.contains("ramUpgrade") ? null : parsed.upgradeable(),
                mustFields.contains("storage") ? null : parsed.storage(),
                mustFields.contains("screen") ? null : parsed.screen().min(),
                mustFields.contains("screen") ? null : parsed.screen().max());
        return new BuyerNeeds(
                Math.toIntExact(parsed.budget()),
                parsed.primaryPurpose(),
                parsed.secondaryPurposes(),
                parsed.carry(),
                parsed.os(),
                parsed.license(),
                parsed.priority(),
                parsed.charger(),
                required,
                preferred);
    }

    public Map<String, List<String>> toQueryParams() {
        LinkedHashMap<String, List<String>> params = new LinkedHashMap<>();
        put(params, "budget", stripToNull(budget));
        put(params, "purpose", effectivePurposeName());
        addAll(params, "also", cleanedNonBlank(also));
        put(params, "carry", stripToNull(carry));
        addAll(params, "os", cleanedNonBlank(os));
        if (isTruthy(license)) put(params, "license", "true");
        put(params, "priority", stripToNull(priority));
        if (isTruthy(charger)) put(params, "charger", "true");
        put(params, "maxWeight", stripToNull(maxWeight) != null ? stripToNull(maxWeight) : stripToNull(maxWeightKg));
        put(params, "minRam", stripToNull(minRam));
        put(params, "ramUpgrade", stripToNull(ramUpgrade));
        put(params, "minStorage", stripToNull(minStorage));
        ScreenRange range = lenientScreenRange();
        put(params, "minScreen", range.min() == null ? null : range.min().toString());
        put(params, "maxScreen", range.max() == null ? null : range.max().toString());
        addAll(params, "must", new ArrayList<>(effectiveMustFields()));
        return params;
    }

    public String effectivePurposeName() {
        Purpose value = effectivePurpose();
        return value == null ? stripToNull(purpose) : value.name();
    }

    public Integer effectiveMinScreen() { return lenientScreenRange().min(); }
    public Integer effectiveMaxScreen() { return lenientScreenRange().max(); }

    public Double effectiveMaxWeightValue() {
        String value = stripToNull(stripToNull(maxWeight) != null ? maxWeight : maxWeightKg);
        if (value == null) return null;
        try { return Double.valueOf(value); } catch (NumberFormatException ex) { return null; }
    }

    public Integer effectiveBudgetWon() {
        Long won = parseBudgetWon(budget, new ArrayList<>());
        if (won == null || won > Integer.MAX_VALUE) return null;
        return won.intValue();
    }

    public String getBudgetInputValue() {
        if (stripToNull(budget) == null) return "";
        Integer won = effectiveBudgetWon();
        if (won == null) return budget.trim();
        if (won == 0) return "0";
        return BigDecimal.valueOf(won).divide(BigDecimal.valueOf(10_000))
                .stripTrailingZeros().toPlainString();
    }

    public Carry effectiveCarry() {
        return enumOrNull(stripToNull(carry), Carry.class);
    }

    public Set<OsChoice> effectiveOsChoices() {
        Set<OsChoice> result = new LinkedHashSet<>();
        for (String value : cleanedNonBlank(os)) {
            OsChoice choice = enumOrNull(value, OsChoice.class);
            if (choice != null) result.add(choice);
        }
        return result;
    }

    public Purpose effectivePurpose() {
        String rawPurpose = stripToNull(purpose);
        if (rawPurpose != null) {
            Purpose direct = enumOrNull(rawPurpose, Purpose.class);
            return direct != null ? direct : LEGACY_USE_CASES.get(rawPurpose.toUpperCase(Locale.ROOT));
        }
        String rawUseCase = stripToNull(useCase);
        if (rawUseCase != null) {
            Purpose legacy = LEGACY_USE_CASES.get(rawUseCase.toUpperCase(Locale.ROOT));
            return legacy != null ? legacy : enumOrNull(rawUseCase, Purpose.class);
        }
        return purposeProvided ? null : Purpose.DOCUMENT;
    }

    private Parsed parseAll() {
        List<String> errors = new ArrayList<>();
        Long budgetValue = parseBudgetWon(budget, errors);
        if (budgetValue == null && stripToNull(budget) == null) errors.add("예산을 입력해 주세요.");
        if (budgetValue != null && budgetValue <= 0) errors.add("예산은 0원보다 커야 해요.");
        Purpose primary = parseEffectivePurpose(errors);
        Set<Purpose> secondary = parseSecondaryPurposes(errors);
        if (cleanedNonBlank(also).size() > 3) errors.add("함께 하는 일은 3개까지 고를 수 있어요.");
        Carry carryValue = parseEnum(carry, Carry.class, "휴대 빈도", errors);
        Set<OsChoice> allowedOs = parseOsChoices(errors);
        boolean hasLicense = parseBoolean(license, "윈도우 라이선스 보유", errors);
        Priority priorityValue = parseEnum(priority, Priority.class, "우선순위", errors);
        boolean carryCharger = parseBoolean(charger, "충전기 휴대", errors);
        Double weight = parseOptionalDouble(stripToNull(maxWeight) != null ? maxWeight : maxWeightKg, "최대 무게", errors);
        if (weight != null && (!Double.isFinite(weight) || weight <= 0 || weight > 20)) {
            errors.add("최대 무게는 0보다 크고 20kg 이하여야 해요.");
        }
        Integer ram = parseOptionalInt(minRam, "최소 RAM", errors);
        if (ram != null && (ram < 1 || ram > 2048)) errors.add("최소 RAM은 1~2048GB로 입력해 주세요.");
        Boolean upgradeable = stripToNull(ramUpgrade) == null ? null
                : parseBoolean(ramUpgrade, "RAM 증설 가능", errors);
        Integer storage = parseOptionalInt(minStorage, "최소 저장 공간", errors);
        if (storage != null && (storage < 1 || storage > 131072)) {
            errors.add("최소 저장 공간은 1~131072GB로 입력해 주세요.");
        }
        ScreenRange range = screenRange(errors);
        if (range.min() != null && (range.min() < 1 || range.min() > 30)) {
            errors.add("최소 화면 크기는 1~30형으로 입력해 주세요.");
        }
        if (range.max() != null && (range.max() < 1 || range.max() > 30)) {
            errors.add("최대 화면 크기는 1~30형으로 입력해 주세요.");
        }
        if (range.min() != null && range.max() != null && range.min() > range.max()) {
            errors.add("최소 화면 크기는 최대 화면 크기보다 클 수 없어요.");
        }
        for (String value : must) {
            if (value != null && !value.isBlank() && !MUST_VALUES.contains(value.trim())) {
                errors.add("필수 조건 이름을 확인해 주세요: " + value);
            }
        }
        if (primary == null && errors.stream().noneMatch(error -> error.contains("용도"))) {
            errors.add("주 용도를 선택해 주세요.");
        }
        return new Parsed(errors, budgetValue, primary, secondary, carryValue, allowedOs, hasLicense,
                priorityValue, carryCharger, weight, ram, upgradeable, storage, range, effectiveMustFields());
    }

    private Set<String> effectiveMustFields() {
        Set<String> result = new LinkedHashSet<>();
        for (String value : cleanedNonBlank(must)) {
            if (hasMustValue(value)) result.add(value);
        }
        if (stripToNull(maxWeight) == null && stripToNull(maxWeightKg) != null) result.add("weight");
        if (stripToNull(minScreen) == null && stripToNull(maxScreen) == null && !legacySizes().isEmpty()) {
            result.add("screen");
        }
        return result;
    }

    private boolean hasMustValue(String field) {
        return switch (field) {
            case "weight" -> stripToNull(maxWeight) != null || stripToNull(maxWeightKg) != null;
            case "ram" -> stripToNull(minRam) != null;
            case "ramUpgrade" -> stripToNull(ramUpgrade) != null;
            case "storage" -> stripToNull(minStorage) != null;
            case "screen" -> stripToNull(minScreen) != null || stripToNull(maxScreen) != null
                    || !legacySizes().isEmpty();
            default -> false;
        };
    }

    private Purpose parseEffectivePurpose(List<String> errors) {
        String rawPurpose = stripToNull(purpose);
        if (rawPurpose != null) {
            Purpose direct = enumOrNull(rawPurpose, Purpose.class);
            if (direct != null) return direct;
            Purpose legacy = LEGACY_USE_CASES.get(rawPurpose.toUpperCase(Locale.ROOT));
            if (legacy != null) return legacy;
            errors.add("주 용도를 확인해 주세요: " + rawPurpose);
            return null;
        }
        String rawUseCase = stripToNull(useCase);
        if (rawUseCase != null) {
            Purpose legacy = LEGACY_USE_CASES.get(rawUseCase.toUpperCase(Locale.ROOT));
            if (legacy != null) return legacy;
            Purpose direct = enumOrNull(rawUseCase, Purpose.class);
            if (direct != null) return direct;
            errors.add("주 용도를 확인해 주세요: " + rawUseCase);
            return null;
        }
        return purposeProvided ? null : Purpose.DOCUMENT;
    }

    private Set<Purpose> parseSecondaryPurposes(List<String> errors) {
        Set<Purpose> result = new LinkedHashSet<>();
        for (String value : cleanedNonBlank(also)) {
            Purpose parsed = enumOrNull(value, Purpose.class);
            if (parsed == null) errors.add("부가 용도를 확인해 주세요: " + value);
            else result.add(parsed);
        }
        return result;
    }

    private Set<OsChoice> parseOsChoices(List<String> errors) {
        Set<OsChoice> result = new LinkedHashSet<>();
        List<String> values = cleanedNonBlank(os);
        if (values.isEmpty()) {
            errors.add("사용할 운영체제를 하나 이상 선택해 주세요.");
            return result;
        }
        for (String value : values) {
            OsChoice choice = enumOrNull(value, OsChoice.class);
            if (choice == null) errors.add("운영체제 조건을 확인해 주세요: " + value);
            else result.add(choice);
        }
        return result;
    }

    private ScreenRange lenientScreenRange() {
        Integer min = intOrNull(stripToNull(minScreen));
        Integer max = intOrNull(stripToNull(maxScreen));
        if (min == null && max == null) {
            List<Integer> legacy = legacySizes();
            if (!legacy.isEmpty()) {
                return new ScreenRange(legacy.stream().min(Integer::compare).orElse(null),
                        legacy.stream().max(Integer::compare).orElse(null));
            }
        }
        return new ScreenRange(min, max);
    }

    private ScreenRange screenRange(List<String> errors) {
        Integer min = parseOptionalInt(minScreen, "최소 화면 크기", errors);
        Integer max = parseOptionalInt(maxScreen, "최대 화면 크기", errors);
        if (min == null && max == null) return lenientScreenRange();
        return new ScreenRange(min, max);
    }

    private List<Integer> legacySizes() {
        List<Integer> result = new ArrayList<>();
        for (String raw : screenSizes) {
            if (raw == null) continue;
            for (String part : raw.split(",")) {
                Integer value = intOrNull(stripToNull(part));
                if (value != null) result.add(value);
            }
        }
        return result;
    }

    private static Long parseBudgetWon(String raw, List<String> errors) {
        String value = stripToNull(raw);
        if (value == null) return null;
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
            return won.longValueExact();
        } catch (NumberFormatException | ArithmeticException ex) {
            errors.add("예산은 숫자로 입력해 주세요.");
            return null;
        }
    }

    private static Integer parseOptionalInt(String raw, String label, List<String> errors) {
        String value = stripToNull(raw);
        if (value == null) return null;
        try {
            return Integer.valueOf(value);
        } catch (NumberFormatException ex) {
            errors.add(label + "은(는) 정수로 입력해 주세요.");
            return null;
        }
    }

    private static Double parseOptionalDouble(String raw, String label, List<String> errors) {
        String value = stripToNull(raw);
        if (value == null) return null;
        try {
            double parsed = Double.parseDouble(value);
            if (!Double.isFinite(parsed)) {
                errors.add(label + "은(는) 숫자로 입력해 주세요.");
                return null;
            }
            return parsed;
        } catch (NumberFormatException ex) {
            errors.add(label + "은(는) 숫자로 입력해 주세요.");
            return null;
        }
    }

    private static boolean parseBoolean(String raw, String label, List<String> errors) {
        String value = stripToNull(raw);
        if (value == null) return false;
        String normalized = value.toLowerCase(Locale.ROOT);
        if (Set.of("true", "1", "on", "yes", "y").contains(normalized)) return true;
        if (Set.of("false", "0", "off", "no", "n").contains(normalized)) return false;
        errors.add(label + " 값은 true 또는 false로 입력해 주세요.");
        return false;
    }

    private static <E extends Enum<E>> E parseEnum(String raw, Class<E> type, String label, List<String> errors) {
        String value = stripToNull(raw);
        if (value == null) {
            errors.add(label + "을(를) 선택해 주세요.");
            return null;
        }
        E parsed = enumOrNull(value, type);
        if (parsed == null) errors.add(label + " 값을 확인해 주세요: " + value);
        return parsed;
    }

    private static <E extends Enum<E>> E enumOrNull(String value, Class<E> type) {
        if (value == null) return null;
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static Integer intOrNull(String value) {
        if (value == null) return null;
        try { return Integer.valueOf(value); } catch (NumberFormatException ex) { return null; }
    }

    private static List<String> cleanedNonBlank(List<String> values) {
        List<String> result = new ArrayList<>();
        if (values == null) return result;
        for (String value : values) {
            String cleaned = stripToNull(value);
            if (cleaned != null) result.add(cleaned);
        }
        return result;
    }

    private static String stripToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static boolean isTruthy(String value) {
        String normalized = stripToNull(value);
        return normalized != null && Set.of("true", "1", "on", "yes", "y")
                .contains(normalized.toLowerCase(Locale.ROOT));
    }

    private static void put(Map<String, List<String>> params, String key, String value) {
        if (value != null && !value.isBlank()) params.put(key, List.of(value));
    }

    private static void addAll(Map<String, List<String>> params, String key, List<String> values) {
        if (!values.isEmpty()) params.put(key, List.copyOf(values));
    }

    private record ScreenRange(Integer min, Integer max) {
    }

    private record Parsed(
            List<String> errors,
            Long budget,
            Purpose primaryPurpose,
            Set<Purpose> secondaryPurposes,
            Carry carry,
            Set<OsChoice> os,
            boolean license,
            Priority priority,
            boolean charger,
            Double weight,
            Integer ram,
            Boolean upgradeable,
            Integer storage,
            ScreenRange screen,
            Set<String> mustFields
    ) {
    }
}
