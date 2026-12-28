package going9.laptopgg.ai;

import org.jspecify.annotations.Nullable;

import java.util.List;

public record InterpretedNeeds(
        boolean succeeded,
        @Nullable String category,
        List<String> also,
        @Nullable Integer budgetWon,
        List<NeedsTemplateMerger.Change> changes,
        List<String> unmatched
) {
    public InterpretedNeeds {
        also = also == null ? List.of() : List.copyOf(also);
        changes = changes == null ? List.of() : List.copyOf(changes);
        unmatched = unmatched == null ? List.of() : List.copyOf(unmatched);
    }

    public static InterpretedNeeds failed() {
        return new InterpretedNeeds(false, null, List.of(), null, List.of(), List.of());
    }

    public boolean complete() {
        return category != null && budgetWon != null;
    }
}
