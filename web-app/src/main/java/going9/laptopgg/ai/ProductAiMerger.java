package going9.laptopgg.ai;

final class ProductAiMerger {
    private ProductAiMerger() {
    }

    static InterpretedProduct merge(String source, InterpretedProduct rules, AiProductDraft draft) {
        String modelCode = firstNonNull(
                ProductRules.groundedModelCode(draft.modelCode(), source),
                rules.modelCode());
        String manufacturer = firstNonNull(
                ProductRules.groundedTextField(draft.manufacturer(), source, 64),
                rules.manufacturer());
        String cpu = firstNonNull(
                ProductRules.groundedCpu(draft.cpu(), source),
                rules.cpu());
        String gpu = firstNonNull(
                ProductRules.groundedGpu(draft.gpu(), source),
                rules.gpu());
        String os = draft.os() != null && ProductRules.groundedOs(draft.os(), source)
                ? draft.os().trim()
                : rules.os();
        Integer ramGb = rules.ramGb() != null ? rules.ramGb()
                : validRam(draft.ramGb(), source) ? draft.ramGb() : null;
        Integer storageGb = rules.storageGb() != null ? rules.storageGb()
                : validStorage(draft.storageGb(), source) ? draft.storageGb() : null;
        Integer screenInch = rules.screenInch() != null ? rules.screenInch()
                : validScreen(draft.screenInch(), source) ? draft.screenInch() : null;
        Double weightKg = rules.weightKg() != null ? rules.weightKg()
                : validWeight(draft.weightKg(), source) ? draft.weightKg() : null;
        Integer priceWon = rules.priceWon() != null ? rules.priceWon()
                : validPrice(draft.priceWon(), source) ? draft.priceWon() : null;
        Boolean ramUpgradeable = draft.ramUpgradeable() != null
                && rules.ramUpgradeable() != null
                && draft.ramUpgradeable().equals(rules.ramUpgradeable())
                ? draft.ramUpgradeable() : rules.ramUpgradeable();

        return new InterpretedProduct(
                modelCode,
                manufacturer,
                cpu,
                gpu,
                ramGb,
                storageGb,
                screenInch,
                weightKg,
                os,
                priceWon,
                ramUpgradeable,
                Source.AI);
    }

    private static String firstNonNull(String candidate, String fallback) {
        return candidate != null ? candidate : fallback;
    }

    private static boolean validRam(Integer value, String source) {
        return value != null && value >= 4 && value <= 256 && TextFacts.hasRamUnit(source, value);
    }

    private static boolean validStorage(Integer value, String source) {
        return value != null && value >= 128 && value <= 8192
                && TextFacts.hasStorageUnitValue(source, value);
    }

    private static boolean validScreen(Integer value, String source) {
        return value != null && value >= 10 && value <= 18 && TextFacts.hasScreenUnit(source, value);
    }

    private static boolean validWeight(Double value, String source) {
        return value != null && Double.isFinite(value) && value >= 0.5 && value <= 5.0
                && TextFacts.hasWeightUnit(source, value);
    }

    private static boolean validPrice(Integer value, String source) {
        return value != null && value >= 10_000 && value <= 100_000_000
                && TextFacts.hasWonUnit(source, value);
    }
}
