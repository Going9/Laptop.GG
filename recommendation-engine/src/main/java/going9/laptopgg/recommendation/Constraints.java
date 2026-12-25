package going9.laptopgg.recommendation;

public record Constraints(
        Double maxWeightKg,
        Integer minRamGb,
        Boolean ramUpgradeable,
        Integer minStorageGb,
        Integer minScreenInch,
        Integer maxScreenInch
) {
    public static Constraints none() {
        return new Constraints(null, null, null, null, null, null);
    }
}
