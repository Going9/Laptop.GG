package going9.laptopgg.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CatalogRegressionTest {
    private final RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());

    @Test
    void rtx5070IsBestForHeavyGameAtThreeMillionWithCheaperAlternative() {
        BuyerNeeds needs = TestSupport.needs(3_000_000, Purpose.HEAVY_GAME, Carry.SOMETIMES);
        Recommendation recommendation = engine.recommend(needs, TestSupport.catalog(), TestSupport.NOW);

        assertThat(recommendation.best()).isPresent();
        Pick best = recommendation.best().get();
        assertThat(best.offer().id()).isEqualTo(8636L);
        assertThat(best.offer().priceWon()).isEqualTo(2_449_000);
        assertThat(best.primaryFit()).isEqualTo(Fit.SUFFICIENT);
        assertThat(recommendation.alternative()).isPresent();
        Pick alternative = recommendation.alternative().get();
        assertThat(alternative.offer().id()).isEqualTo(8616L);
        assertThat(alternative.offer().priceWon()).isEqualTo(2_099_000);
        assertThat(recommendation.alternativeBenefit()).contains(BenefitKind.CHEAPER);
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
            assertThat(recommendation.best()).as("recommendation for " + id).isEmpty();
            assertThat(recommendation.excluded()).containsEntry(Exclusion.PURPOSE_INSUFFICIENT, 1);
        }
    }

    @Test
    void nitroV16IsBestForVideoEditAtTwoMillionWithWindowsSelfInstall() {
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
        assertThat(recommendation.best()).isPresent();
        Pick pick = recommendation.best().get();
        assertThat(pick.offer().id()).isEqualTo(8624L);
        assertThat(pick.offer().name()).isEqualTo("에이서 니트로 V 16S ANV16S-71-7046 (16GB/512GB)");
        assertThat(pick.offer().priceWon()).isEqualTo(1_799_000);
        assertThat(pick.primaryFit()).isEqualTo(Fit.POSSIBLE);
    }
}
