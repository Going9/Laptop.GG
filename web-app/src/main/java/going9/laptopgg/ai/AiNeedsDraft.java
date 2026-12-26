package going9.laptopgg.ai;

import org.jspecify.annotations.Nullable;

import java.util.List;

public record AiNeedsDraft(
        @Nullable Integer budgetWon,
        @Nullable String primaryPurpose,
        @Nullable List<@Nullable String> secondaryPurposes,
        @Nullable String carry,
        @Nullable List<@Nullable String> allowedOs,
        @Nullable Boolean hasWindowsLicense,
        @Nullable String priority,
        @Nullable Boolean ramUpgradeable,
        @Nullable List<@Nullable String> must
) {
}
