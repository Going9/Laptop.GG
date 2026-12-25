package going9.laptopgg.ai;

public record InterpretedProduct(
        String modelCode,
        String manufacturer,
        String cpu,
        String gpu,
        Integer ramGb,
        Integer storageGb,
        Integer screenInch,
        Double weightKg,
        String os,
        Integer priceWon,
        Boolean ramUpgradeable,
        Source source
) {
}
