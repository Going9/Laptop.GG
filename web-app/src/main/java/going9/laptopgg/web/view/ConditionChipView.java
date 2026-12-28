package going9.laptopgg.web.view;

import org.jspecify.annotations.Nullable;

public record ConditionChipView(
        String field,
        String baseLabel,
        @Nullable String levelLabel,
        String editUrl,
        @Nullable String removeUrl,
        boolean category,
        boolean base
) {
    public String label() {
        return levelLabel == null ? baseLabel : baseLabel + " " + levelLabel;
    }
}
