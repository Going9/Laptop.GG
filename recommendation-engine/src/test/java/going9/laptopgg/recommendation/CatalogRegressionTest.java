package going9.laptopgg.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CatalogRegressionTest {
    private final RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());

    @Test
    void rtx5070IsTheAlternativeForHeavyGameAtThreeMillion() {
        BuyerNeeds needs = TestSupport.needs(3_000_000, Purpose.HEAVY_GAME, Carry.SOMETIMES);
        Recommendation recommendation = engine.recommend(needs, TestSupport.catalog(), TestSupport.NOW);

        assertThat(recommendation.economical()).isPresent();
        assertThat(recommendation.economical().get().offer().id()).isEqualTo(8624L);
        assertThat(recommendation.economical().get().offer().priceWon()).isEqualTo(1_799_000);
        assertThat(recommendation.alternative()).isPresent();
        Pick alternative = recommendation.alternative().get();
        assertThat(alternative.offer().id()).isEqualTo(8636L);
        assertThat(alternative.offer().priceWon()).isEqualTo(2_449_000);
        assertThat(alternative.primaryFit()).isEqualTo(Fit.SUFFICIENT);
    }

    @Test
    void lowTierIntegratedGpuLaptopsAreInsufficientAndNeverRecommendedForVideoEdit() {
        for (long id : new long[]{526L, 8612L, 327L, 422L}) {
            LaptopOffer offer = TestSupport.catalogOffer(id);
            assertThat(engine.assess(offer).fits().get(Purpose.VIDEO_EDIT))
                    .as("VIDEO_EDIT fit of " + id)
                    .isEqualTo(Fit.INSUFFICIENT);
            Recommendation recommendation = engine.recommend(
                    TestSupport.needs(offer.priceWon(), Purpose.VIDEO_EDIT),
                    java.util.List.of(offer), TestSupport.NOW);
            assertThat(recommendation.economical()).as("recommendation for " + id).isEmpty();
            assertThat(recommendation.excluded()).containsEntry(Exclusion.PURPOSE_INSUFFICIENT, 1);
        }
    }

    @Test
    void asusV16IsRecommendedForVideoEditAtTwoMillionWithWindowsSelfInstall() {
        BuyerNeeds needs = new BuyerNeeds(
                2_000_000,
                Purpose.VIDEO_EDIT,
                java.util.Set.of(),
                Carry.SOMETIMES,
                java.util.EnumSet.of(OsChoice.WINDOWS_PREINSTALLED, OsChoice.WINDOWS_SELF_INSTALL),
                false,
                Priority.BALANCED,
                false,
                Constraints.none(),
                Constraints.none());
        Recommendation recommendation = engine.recommend(needs, TestSupport.catalog(), TestSupport.NOW);
        assertThat(recommendation.economical()).isPresent();
        Pick pick = recommendation.economical().get();
        assertThat(pick.offer().id()).isEqualTo(8367L);
        assertThat(pick.offer().name()).isEqualTo("ASUS Gaming V16 V3607VH-TK126");
        assertThat(pick.offer().priceWon()).isEqualTo(1_599_000);
        assertThat(pick.primaryFit()).isEqualTo(Fit.POSSIBLE);
    }
}
