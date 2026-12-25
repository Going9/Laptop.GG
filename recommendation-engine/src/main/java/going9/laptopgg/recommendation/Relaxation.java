package going9.laptopgg.recommendation;

public record Relaxation(Kind kind, String value, long exampleLaptopId, long exampleTotalCostWon) {
    public enum Kind {
        RAISE_BUDGET,
        ALLOW_SELF_INSTALL_AND_RAISE_BUDGET,
        ALLOW_SELF_INSTALL,
        ALLOW_MACOS,
        RAISE_WEIGHT,
        DROP_RAM_UPGRADE,
        LOWER_RAM,
        LOWER_STORAGE,
        WIDEN_SCREEN,
        HEAVIER,
        SECONDARY_PURPOSE,
        PREFERRED_CONDITION
    }
}
