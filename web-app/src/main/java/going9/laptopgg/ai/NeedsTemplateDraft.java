package going9.laptopgg.ai;

import org.jspecify.annotations.Nullable;

import java.util.List;

public record NeedsTemplateDraft(
        @Nullable String category,
        @Nullable List<@Nullable String> also,
        @Nullable BudgetDraft budget,
        @Nullable List<@Nullable ChangeDraft> changes,
        @Nullable List<@Nullable String> unmatched
) {
    public record BudgetDraft(
            @Nullable Integer value,
            @Nullable String quote
    ) {
    }

    public record ChangeDraft(
            @Nullable String field,
            @Nullable String value,
            @Nullable String level,
            @Nullable String quote
    ) {
    }
}
