package going9.laptopgg.ai;

import org.jspecify.annotations.Nullable;

import java.util.List;

public record NeedsTemplateDraft(
        @Nullable Integer budget,
        @Nullable String purpose,
        @Nullable List<@Nullable String> also,
        @Nullable String carry,
        @Nullable List<@Nullable String> os,
        @Nullable Boolean license,
        @Nullable Boolean charger,
        @Nullable String priority,
        @Nullable Double maxWeight,
        @Nullable Integer minRam,
        @Nullable Boolean ramUpgrade,
        @Nullable Integer minStorage,
        @Nullable Integer minScreen,
        @Nullable Integer maxScreen,
        @Nullable List<@Nullable String> flexible,
        @Nullable List<@Nullable String> unsupported
) {
}
