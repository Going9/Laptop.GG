package going9.laptopgg.ai;

import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record NeedsTemplateResult(
        Map<String, FieldValue> fields,
        @Nullable String category,
        List<String> also,
        @Nullable Integer budget,
        List<String> unmatched,
        @Nullable String asWeight
) {
    public NeedsTemplateResult {
        fields = fields == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(fields));
        also = also == null ? List.of() : List.copyOf(also);
        unmatched = unmatched == null ? List.of() : List.copyOf(unmatched);
    }

    public record FieldValue(
            @Nullable Object must,
            @Nullable Object want,
            @Nullable String source
    ) {
    }
}
