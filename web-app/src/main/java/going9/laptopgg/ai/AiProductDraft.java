package going9.laptopgg.ai;

import org.jspecify.annotations.Nullable;

public record AiProductDraft(
        @Nullable String modelCode,
        @Nullable String manufacturer,
        @Nullable String cpu,
        @Nullable String gpu,
        @Nullable Integer ramGb,
        @Nullable Integer storageGb,
        @Nullable Integer screenInch,
        @Nullable Double weightKg,
        @Nullable String os,
        @Nullable Integer priceWon,
        @Nullable Boolean ramUpgradeable
) {
}
