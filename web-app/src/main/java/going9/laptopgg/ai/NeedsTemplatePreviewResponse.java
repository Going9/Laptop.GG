package going9.laptopgg.ai;

import java.util.List;

public record NeedsTemplatePreviewResponse(
        TimedResult<InterpretedNeeds> current,
        TimedResult<NeedsTemplateResult> template,
        List<DroppedValue> dropped
) {
    public NeedsTemplatePreviewResponse {
        dropped = dropped == null ? List.of() : List.copyOf(dropped);
    }

    public record TimedResult<T>(T result, long durationMs) {
    }

    public record DroppedValue(String field, Object value) {
    }
}
