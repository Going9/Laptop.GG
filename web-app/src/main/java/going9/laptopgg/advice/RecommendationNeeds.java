package going9.laptopgg.advice;

import going9.laptopgg.ai.NeedsTemplateCatalog;
import going9.laptopgg.ai.NeedsTemplateMerger;
import going9.laptopgg.ai.NeedsTemplateResult;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** One condition model: category + additional categories + budget + field overrides. */
public record RecommendationNeeds(
        @Nullable String category,
        List<String> also,
        @Nullable Integer budgetWon,
        List<NeedsTemplateMerger.Change> changes
) {
    public RecommendationNeeds {
        also = also == null ? List.of() : List.copyOf(also);
        changes = changes == null ? List.of() : List.copyOf(changes);
    }

    public static RecommendationNeeds empty() {
        return new RecommendationNeeds(null, List.of(), null, List.of());
    }

    public NeedsTemplateResult completedTemplate(NeedsTemplateCatalog catalog) {
        return NeedsTemplateMerger.merge(catalog, category, also, changes);
    }

    public NeedsTemplateResult baseTemplate(NeedsTemplateCatalog catalog) {
        return NeedsTemplateMerger.merge(catalog, category, also, List.of());
    }

    public RecommendationNeeds withBudget(@Nullable Integer budget) {
        return new RecommendationNeeds(category, also, budget, changes);
    }

    public RecommendationNeeds withCategory(@Nullable String newCategory) {
        return new RecommendationNeeds(newCategory, also, budgetWon, changes);
    }

    public RecommendationNeeds withAlso(List<String> newAlso) {
        return new RecommendationNeeds(category, newAlso, budgetWon, changes);
    }

    public RecommendationNeeds withChanges(List<NeedsTemplateMerger.Change> newChanges) {
        return new RecommendationNeeds(category, also, budgetWon, newChanges);
    }

    public RecommendationNeeds addChange(NeedsTemplateMerger.Change change) {
        List<NeedsTemplateMerger.Change> next = new ArrayList<>(changes);
        next.add(change);
        return withChanges(next);
    }

    public RecommendationNeeds withChangesForField(String field, List<NeedsTemplateMerger.Change> replacement) {
        List<NeedsTemplateMerger.Change> next = new ArrayList<>();
        for (NeedsTemplateMerger.Change change : changes) {
            if (!field.equals(change.field())) {
                next.add(change);
            }
        }
        next.addAll(replacement);
        return withChanges(next);
    }

    public List<NeedsTemplateMerger.Change> changesForField(String field) {
        List<NeedsTemplateMerger.Change> result = new ArrayList<>();
        for (NeedsTemplateMerger.Change change : changes) {
            if (field.equals(change.field())) {
                result.add(change);
            }
        }
        return List.copyOf(result);
    }

    public boolean hasFieldChanges(String field) {
        for (NeedsTemplateMerger.Change change : changes) {
            if (field.equals(change.field())) {
                return true;
            }
        }
        return false;
    }
}
