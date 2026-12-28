package going9.laptopgg.advice;

import going9.laptopgg.ai.NeedsTemplateCatalog;
import going9.laptopgg.ai.NeedsTemplateMerger;
import going9.laptopgg.recommendation.AsWeight;
import going9.laptopgg.recommendation.BuyerNeeds;
import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.Condition;
import going9.laptopgg.recommendation.Manufacturer;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Priority;
import going9.laptopgg.recommendation.Purpose;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TemplateNeedsAdapterTest {
    private final NeedsTemplateCatalog catalog = new NeedsTemplateCatalog();
    private final TemplateNeedsAdapter adapter = new TemplateNeedsAdapter(catalog);

    @Test
    void mapsCategoryAndAlsoPurposesRequiredAndCategoryPreferredAsWeight() {
        RecommendationNeeds needs = new RecommendationNeeds(
                "STUDENT", List.of("VIDEO"), 1_500_000, List.of());
        BuyerNeeds buyer = adapter.toBuyerNeeds(needs);

        assertThat(buyer.budgetWon()).isEqualTo(1_500_000);
        assertThat(buyer.primaryPurpose()).isEqualTo(Purpose.DOCUMENT);
        assertThat(buyer.secondaryPurposes()).containsExactly(Purpose.VIDEO_EDIT);
        assertThat(buyer.carry()).isEqualTo(Carry.DAILY);
        assertThat(buyer.allowedOs()).contains(OsChoice.WINDOWS_PREINSTALLED);
        assertThat(buyer.priority()).isEqualTo(Priority.BALANCED);
        assertThat(buyer.asWeight()).isEqualTo(AsWeight.HIGH);
        assertThat(buyer.required().get(Condition.CPU_TIER)).isEqualTo(3L);
        assertThat(buyer.required().get(Condition.RAM)).isEqualTo(16L);
        assertThat(buyer.required().get(Condition.GPU_TIER)).isNull();
        assertThat(buyer.preferred().isEmpty()).isTrue();
        assertThat(buyer.categoryPreferred().get(Condition.GPU_TIER)).isEqualTo(3L);
        assertThat(buyer.categoryPreferred().get(Condition.WEIGHT)).isEqualTo(1.6);
        assertThat(buyer.categoryPreferred().get(Condition.STORAGE)).isEqualTo(1024L);
        assertThat(buyer.categoryPreferred().get(Condition.USB_C)).isEqualTo(true);
        assertThat(buyer.categoryPreferred().get(Condition.AS_TIER)).isEqualTo(2L);
    }

    @Test
    void separatesUserWantFromCategoryWantAndKeepsCategoryMust() {
        RecommendationNeeds needs = new RecommendationNeeds(
                "DEVELOPER", List.of(), 1_700_000,
                List.of(new NeedsTemplateMerger.Change("ram", "WANT", 24L)));
        BuyerNeeds buyer = adapter.toBuyerNeeds(needs);

        assertThat(buyer.primaryPurpose()).isEqualTo(Purpose.CODING);
        assertThat(buyer.required().get(Condition.CPU_TIER)).isEqualTo(2L);
        assertThat(buyer.required().get(Condition.RAM)).isEqualTo(16L);
        assertThat(buyer.preferred().get(Condition.RAM)).isEqualTo(24L);
        assertThat(buyer.categoryPreferred().get(Condition.RAM)).isNull();
        assertThat(buyer.categoryPreferred().get(Condition.CPU_TIER)).isEqualTo(3L);
        assertThat(buyer.categoryPreferred().get(Condition.STORAGE)).isEqualTo(1024L);
        assertThat(buyer.asWeight()).isEqualTo(AsWeight.NORMAL);
    }

    @Test
    void brandWantInPreferredInsteadOfRequired() {
        RecommendationNeeds needs = new RecommendationNeeds(
                "DEVELOPER", List.of(), 1_700_000,
                List.of(
                        new NeedsTemplateMerger.Change("brandInclude", "WANT", List.of("SAMSUNG", "LG")),
                        new NeedsTemplateMerger.Change("brandExclude", "WANT", List.of("APPLE"))));
        BuyerNeeds buyer = adapter.toBuyerNeeds(needs);

        assertThat(buyer.required().get(Condition.BRAND_INCLUDE)).isNull();
        assertThat(buyer.required().get(Condition.BRAND_EXCLUDE)).isNull();
        assertThat(buyer.preferred().get(Condition.BRAND_INCLUDE))
                .isEqualTo(List.of(Manufacturer.SAMSUNG, Manufacturer.LG));
        assertThat(buyer.preferred().get(Condition.BRAND_EXCLUDE))
                .isEqualTo(List.of(Manufacturer.APPLE));
    }

    @Test
    void userMustReplacesCategoryMustAndClearsCategoryWantInCompletion() {
        NeedsTemplateDraftHolder holder = new NeedsTemplateDraftHolder();
        RecommendationNeeds needs = holder.weightMust("COMMUTER", 1.3, 1_500_000);
        BuyerNeeds buyer = adapter.toBuyerNeeds(needs);
        assertThat(buyer.required().get(Condition.WEIGHT)).isEqualTo(1.3);
        assertThat(buyer.preferred().get(Condition.WEIGHT)).isNull();
        assertThat(buyer.categoryPreferred().get(Condition.WEIGHT)).isNull();
    }

    @Test
    void guessStaysCategoryPreferredWithCategoryWeight() {
        RecommendationNeeds needs = new RecommendationNeeds(
                "STUDENT", List.of(), 1_500_000,
                List.of(new NeedsTemplateMerger.Change("battery", "GUESS", 75L)));
        BuyerNeeds buyer = adapter.toBuyerNeeds(needs);

        assertThat(buyer.required().get(Condition.BATTERY)).isNull();
        assertThat(buyer.preferred().get(Condition.BATTERY)).isNull();
        assertThat(buyer.categoryPreferred().get(Condition.BATTERY)).isEqualTo(75L);
    }

    private static final class NeedsTemplateDraftHolder {
        RecommendationNeeds weightMust(String category, double weight, int budget) {
            return new RecommendationNeeds(category, List.of(), budget,
                    List.of(new NeedsTemplateMerger.Change("weight", "MUST", weight)));
        }
    }
}
