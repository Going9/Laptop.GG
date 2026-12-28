package going9.laptopgg.ai;

import org.jspecify.annotations.Nullable;

import java.util.List;

public record NeedsTemplatePreviewResponse(
        @Nullable InterpretedNeeds current,
        long currentMs,
        NeedsTemplateResult template,
        long templateMs,
        @Nullable NeedsTemplateDraft raw,
        List<Dropped> dropped,
        List<Downgraded> downgraded
) {
    public NeedsTemplatePreviewResponse {
        dropped = dropped == null ? List.of() : List.copyOf(dropped);
        downgraded = downgraded == null ? List.of() : List.copyOf(downgraded);
    }

    public record Dropped(
            String field,
            @Nullable Object value,
            @Nullable String quote,
            String reason
    ) {
    }

    public record Downgraded(
            String field,
            @Nullable Object value,
            @Nullable String quote,
            String reason
    ) {
    }
}
