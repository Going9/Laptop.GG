package going9.laptopgg.recommendation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One recommendation condition, its comparison rule, value reader and display units. */
public enum Condition {
    WEIGHT("weight", Direction.MAX, ValueKind.NUMBER, "kg", "무게",
            "PREFERRED_WEIGHT", "무게가 {actual}kg이라 선호 기준 {desired}kg을 넘어요.",
            (offer, profile) -> offer.weightKg()),
    RAM("ram", Direction.MIN, ValueKind.NUMBER, "GB", "RAM",
            "PREFERRED_RAM", "RAM이 {actual}GB라 선호 기준 {desired}GB보다 적어요.",
            (offer, profile) -> offer.ramGb()),
    RAM_UPGRADE("ramUpgrade", Direction.EQUALS, ValueKind.BOOLEAN, "", "RAM 증설",
            "PREFERRED_RAM_UPGRADE", "RAM 증설 가능 여부가 선호 조건과 달라요.",
            (offer, profile) -> offer.ramUpgradeable()),
    STORAGE("storage", Direction.MIN, ValueKind.NUMBER, "GB", "저장 공간",
            "PREFERRED_STORAGE", "저장 공간이 {actual}GB라 선호 기준 {desired}GB보다 적어요.",
            (offer, profile) -> offer.storageGb()),
    SCREEN_MIN("screenMin", Direction.MIN, ValueKind.NUMBER, "형", "최소 화면",
            "PREFERRED_SCREEN_MIN", "화면이 {actual}형이라 선호 최소 {desired}형보다 작아요.",
            (offer, profile) -> offer.screenInch()),
    SCREEN_MAX("screenMax", Direction.MAX, ValueKind.NUMBER, "형", "최대 화면",
            "PREFERRED_SCREEN_MAX", "화면이 {actual}형이라 선호 최대 {desired}형보다 커요.",
            (offer, profile) -> offer.screenInch()),
    CPU_TIER("cpuTier", Direction.MIN, ValueKind.GRADE, "단계", "CPU",
            "PREFERRED_CPU", "CPU가 {actual}단계라 원하는 {desired}단계보다 낮아요.",
            (offer, profile) -> profile.assessment().cpuTier()),
    GPU_TIER("gpuTier", Direction.MIN, ValueKind.GRADE, "단계", "그래픽",
            "PREFERRED_GPU", "그래픽 성능이 {actual}단계라 원하는 {desired}단계보다 낮아요.",
            (offer, profile) -> profile.assessment().gpuTier()),
    RESOLUTION("resolution", Direction.MIN, ValueKind.NUMBER, "가로 화소", "해상도",
            "PREFERRED_RESOLUTION", "가로 해상도가 {actual}라 원하는 {desired}보다 낮아요.",
            (offer, profile) -> horizontalPixels(offer.resolution())),
    BRIGHTNESS("brightness", Direction.MIN, ValueKind.NUMBER, "니트", "밝기",
            "PREFERRED_BRIGHTNESS", "밝기가 {actual}니트라 원하는 {desired}니트보다 어두워요.",
            (offer, profile) -> offer.brightnessNit()),
    REFRESH_RATE("refreshRate", Direction.MIN, ValueKind.NUMBER, "Hz", "주사율",
            "PREFERRED_REFRESH_RATE", "주사율이 {actual}Hz라 원하는 {desired}Hz보다 낮아요.",
            (offer, profile) -> offer.refreshRateHz()),
    COLOR("color", Direction.MIN, ValueKind.NUMBER, "sRGB %", "색 표현",
            "PREFERRED_COLOR", "색 표현이 sRGB {actual}%라 원하는 {desired}%보다 좁아요.",
            (offer, profile) -> profile.gamut().srgbEquivalentPercent()),
    BATTERY("battery", Direction.MIN, ValueKind.NUMBER, "Wh", "배터리",
            "PREFERRED_BATTERY", "배터리가 {actual}Wh라 원하는 {desired}Wh보다 적어요.",
            (offer, profile) -> offer.batteryWh()),
    USB_C("usbC", Direction.EQUALS, ValueKind.BOOLEAN, "", "USB-C 충전",
            "PREFERRED_USB_C", "USB-C 충전 여부가 원하는 조건과 달라요.",
            (offer, profile) -> offer.usbCPd()),
    BRAND_INCLUDE("brandInclude", Direction.INCLUDE, ValueKind.BRAND, "", "원하는 제조사",
            "PREFERRED_BRAND_INCLUDE", "제조사가 {actual}라 원하는 제조사({desired})와 달라요.",
            (offer, profile) -> offer.manufacturer()),
    BRAND_EXCLUDE("brandExclude", Direction.EXCLUDE, ValueKind.BRAND, "", "싫은 제조사",
            "PREFERRED_BRAND_EXCLUDE", "빼 달라고 한 {actual} 제조사예요.",
            (offer, profile) -> offer.manufacturer()),
    AS_TIER("asTier", Direction.MAX, ValueKind.GRADE, "단계", "AS",
            "PREFERRED_AS", "AS가 편한 제조사가 아니에요.",
            (offer, profile) -> offer.manufacturer() == null ? null : offer.manufacturer().asGrade());

    public enum Direction {
        MIN,
        MAX,
        EQUALS,
        INCLUDE,
        EXCLUDE
    }

    public enum ValueKind {
        NUMBER,
        GRADE,
        BOOLEAN,
        BRAND
    }

    private static final Pattern RESOLUTION_PATTERN = Pattern.compile("(\\d{3,4})\\s*[xX×]\\s*(\\d{3,4})");
    private static final double EPS = 1e-9;

    private final String key;
    private final Direction direction;
    private final ValueKind kind;
    private final String unit;
    private final String label;
    private final String preferenceCode;
    private final String warningTemplate;
    private final BiFunction<LaptopOffer, Assessor.Profile, Object> reader;

    Condition(
            String key,
            Direction direction,
            ValueKind kind,
            String unit,
            String label,
            String preferenceCode,
            String warningTemplate,
            BiFunction<LaptopOffer, Assessor.Profile, Object> reader
    ) {
        this.key = key;
        this.direction = direction;
        this.kind = kind;
        this.unit = unit;
        this.label = label;
        this.preferenceCode = preferenceCode;
        this.warningTemplate = warningTemplate;
        this.reader = reader;
    }

    public String key() {
        return key;
    }

    public Direction direction() {
        return direction;
    }

    public ValueKind kind() {
        return kind;
    }

    public String unit() {
        return unit;
    }

    public String label() {
        return label;
    }

    /** Reads the actual product value for this condition without needing an existing profile. */
    public Object valueOf(LaptopOffer offer) {
        Objects.requireNonNull(offer, "offer");
        return reader.apply(offer, Assessor.profile(offer));
    }

    Object read(LaptopOffer offer, Assessor.Profile profile) {
        return reader.apply(offer, profile);
    }

    boolean satisfied(Object desired, Object actual) {
        if (desired == null || actual == null) {
            return false;
        }
        if (direction == Direction.EQUALS) {
            if (desired instanceof Number && actual instanceof Number) {
                return Math.abs(((Number) desired).doubleValue() - ((Number) actual).doubleValue()) <= EPS;
            }
            return desired.equals(actual);
        }
        if (direction == Direction.INCLUDE) {
            return containsBrand(desired, actual);
        }
        if (direction == Direction.EXCLUDE) {
            return !containsBrand(desired, actual);
        }
        if (!(desired instanceof Number) || !(actual instanceof Number)) {
            return desired.equals(actual);
        }
        double wanted = ((Number) desired).doubleValue();
        double value = ((Number) actual).doubleValue();
        return switch (direction) {
            case MIN -> value >= wanted - EPS;
            case MAX -> value <= wanted + EPS;
            default -> false;
        };
    }

    Note preferenceWarning(Object desired, Object actual) {
        String text = warningTemplate
                .replace("{actual}", display(actual))
                .replace("{desired}", display(desired));
        return new Note(preferenceCode, text);
    }

    /** Formats a condition value compactly for relaxation values and internal labels. */
    public String format(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Number number) {
            return Numbers.compact(number.doubleValue());
        }
        if (value instanceof Collection<?> collection) {
            List<String> parts = new ArrayList<>();
            for (Object item : collection) {
                parts.add(format(item));
            }
            parts.sort(null);
            return String.join(",", parts);
        }
        if (value instanceof Enum<?> enumValue) {
            return enumValue.name();
        }
        return value.toString();
    }

    String display(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Collection<?> collection) {
            List<String> parts = new ArrayList<>();
            for (Object item : collection) {
                parts.add(display(item));
            }
            parts.sort(null);
            return String.join(", ", parts);
        }
        if (value instanceof Manufacturer manufacturer) {
            return manufacturer.displayName();
        }
        if (value instanceof Enum<?> enumValue) {
            return enumValue.name();
        }
        return format(value);
    }

    public static Optional<Condition> fromKey(String key) {
        if (key == null) {
            return Optional.empty();
        }
        for (Condition condition : values()) {
            if (condition.key.equals(key)) {
                return Optional.of(condition);
            }
        }
        return Optional.empty();
    }

    private static Collection<?> collection(Object value) {
        if (value instanceof Collection<?> collection) {
            return collection;
        }
        return Set.of(value);
    }

    private static boolean containsBrand(Object desired, Object actual) {
        Object normalizedActual = normalizeBrand(actual);
        if (normalizedActual == null) {
            return false;
        }
        for (Object item : collection(desired)) {
            if (Objects.equals(normalizeBrand(item), normalizedActual)) {
                return true;
            }
        }
        return false;
    }

    private static Object normalizeBrand(Object value) {
        if (value instanceof Manufacturer manufacturer) {
            return manufacturer;
        }
        if (value instanceof String text) {
            return Manufacturer.fromText(text).orElse(null);
        }
        return value;
    }

    private static Integer horizontalPixels(String resolution) {
        if (resolution == null || resolution.isBlank()) {
            return null;
        }
        Matcher matcher = RESOLUTION_PATTERN.matcher(resolution.trim());
        return matcher.find() ? Integer.valueOf(matcher.group(1)) : null;
    }
}
