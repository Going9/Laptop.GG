package going9.laptopgg.recommendation;

public record Relaxation(
        Kind kind,
        String value,
        long exampleLaptopId,
        long exampleTotalCostWon,
        Condition condition
) {
    public Relaxation(Kind kind, String value, long exampleLaptopId, long exampleTotalCostWon) {
        this(kind, value, exampleLaptopId, exampleTotalCostWon, null);
    }

    public enum Kind {
        RAISE_BUDGET,
        ALLOW_SELF_INSTALL_AND_RAISE_BUDGET,
        ALLOW_SELF_INSTALL,
        ALLOW_MACOS,
        CONDITION,
        HEAVIER,
        SECONDARY_PURPOSE,
        PREFERRED_CONDITION
    }
}
