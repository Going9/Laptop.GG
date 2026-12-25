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
}
