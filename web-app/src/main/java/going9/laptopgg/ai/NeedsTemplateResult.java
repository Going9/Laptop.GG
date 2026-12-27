package going9.laptopgg.ai;

import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Priority;
import going9.laptopgg.recommendation.Purpose;
import org.jspecify.annotations.Nullable;

import java.util.List;

public record NeedsTemplateResult(
        @Nullable Integer budget,
        @Nullable Purpose purpose,
        List<Purpose> also,
        @Nullable Carry carry,
        List<OsChoice> os,
        @Nullable Boolean license,
        @Nullable Boolean charger,
        @Nullable Priority priority,
        @Nullable Double maxWeight,
        @Nullable Integer minRam,
        @Nullable Boolean ramUpgrade,
        @Nullable Integer minStorage,
        @Nullable Integer minScreen,
        @Nullable Integer maxScreen,
        List<String> flexible,
        List<String> must,
        List<String> unsupported
) {
    public NeedsTemplateResult {
        also = also == null ? List.of() : List.copyOf(also);
        os = os == null ? List.of() : List.copyOf(os);
        flexible = flexible == null ? List.of() : List.copyOf(flexible);
        must = must == null ? List.of() : List.copyOf(must);
        unsupported = unsupported == null ? List.of() : List.copyOf(unsupported);
    }
}
