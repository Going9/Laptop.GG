package going9.laptopgg.recommendation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public enum Manufacturer {
    SAMSUNG("삼성전자", 1, "삼성", "Samsung"),
    LG("LG전자", 1),
    HP("HP", 2),
    DELL("델", 2),
    APPLE("애플", 2),
    MICROSOFT("마이크로소프트", 2),
    RAZER("레이저", 3),
    MSI("MSI", 3),
    ASUS("에이수스", 3),
    LENOVO("레노버", 3),
    ACER("에이서", 3),
    GIGABYTE("기가바이트", 3);

    private final String displayName;
    private final int asGrade;
    private final List<String> aliases;

    Manufacturer(String displayName, int asGrade, String... aliases) {
        this.displayName = displayName;
        this.asGrade = asGrade;
        List<String> values = new ArrayList<>();
        values.add(name());
        values.add(displayName);
        for (String alias : aliases) {
            values.add(alias);
        }
        this.aliases = List.copyOf(values);
    }

    public String displayName() {
        return displayName;
    }

    public int asGrade() {
        return asGrade;
    }

    /** Finds a manufacturer from the first whitespace-delimited word of a product name. */
    public static Optional<Manufacturer> fromProductName(String productName) {
        if (productName == null) {
            return Optional.empty();
        }
        String trimmed = productName.stripLeading();
        if (trimmed.isEmpty()) {
            return Optional.empty();
        }
        int end = 0;
        while (end < trimmed.length() && !Character.isWhitespace(trimmed.charAt(end))) {
            end++;
        }
        return fromText(trimmed.substring(0, end));
    }

    /** Parses an API-supplied manufacturer value using the same case-insensitive spellings. */
    public static Optional<Manufacturer> fromText(String value) {
        if (value == null) {
            return Optional.empty();
        }
        String trimmed = value.strip();
        if (trimmed.isEmpty()) {
            return Optional.empty();
        }
        String normalized = trimmed.toLowerCase(Locale.ROOT);
        for (Manufacturer manufacturer : values()) {
            for (String alias : manufacturer.aliases) {
                if (alias.toLowerCase(Locale.ROOT).equals(normalized)) {
                    return Optional.of(manufacturer);
                }
            }
        }
        return Optional.empty();
    }
}
