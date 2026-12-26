package going9.laptopgg.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class DailyAlternativeWeightTest {
    private final RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());

    private static BuyerNeeds documentNeeds(Carry carry) {
        return TestSupport.needs(2_000_000, Purpose.DOCUMENT, carry);
    }

    private static LaptopOffer offer(long id, int price, double weight, int ram, int storage) {
        return TestSupport.offer(id).price(price).ram(ram).storage(storage).weight(weight)
                .cpu("120U").build();
    }

    @Test
    void dailyDropsHeavierAlternativeAtOrAboveTwoKilograms() {
        BuyerNeeds needs = documentNeeds(Carry.DAILY);
        LaptopOffer a = offer(1, 1_000_000, 1.8, 16, 512);
        LaptopOffer heavyB = offer(2, 1_100_000, 2.1, 32, 1024);

        Recommendation recommendation = engine.recommend(needs, List.of(a, heavyB), TestSupport.NOW);

        assertThat(recommendation.economical()).isPresent();
        assertThat(recommendation.economical().get().offer().id()).isEqualTo(1L);
        assertThat(recommendation.alternative()).isEmpty();
    }

    @Test
    void dailyFallsBackToNextEligibleAlternativeWhenHeavyCandidateIsDropped() {
        BuyerNeeds needs = documentNeeds(Carry.DAILY);
        LaptopOffer a = offer(1, 1_000_000, 1.8, 16, 512);
        LaptopOffer heavyB = offer(2, 1_100_000, 2.1, 32, 1024);
        LaptopOffer next = offer(3, 1_200_000, 1.9, 32, 1024);

        Recommendation recommendation = engine.recommend(
                needs, List.of(a, heavyB, next), TestSupport.NOW);

        assertThat(recommendation.economical()).isPresent();
        assertThat(recommendation.economical().get().offer().id()).isEqualTo(1L);
        assertThat(recommendation.alternative()).isPresent();
        assertThat(recommendation.alternative().get().offer().id()).isEqualTo(3L);
    }

    @Test
    void dailyExcludesExactlyTwoKilogramsWhenHeavierThanAButAllowsJustBelow() {
        BuyerNeeds needs = documentNeeds(Carry.DAILY);
        LaptopOffer a = offer(1, 1_000_000, 1.8, 16, 512);
        LaptopOffer exact = offer(2, 1_100_000, 2.0, 32, 1024);
        LaptopOffer justBelow = offer(3, 1_100_000, 1.999, 32, 1024);

        assertThat(engine.recommend(needs, List.of(a, exact), TestSupport.NOW).alternative())
                .isEmpty();
        Recommendation allowed = engine.recommend(needs, List.of(a, justBelow), TestSupport.NOW);
        assertThat(allowed.alternative()).isPresent();
        assertThat(allowed.alternative().get().offer().id()).isEqualTo(3L);
    }

    @Test
    void dailyAllowsTwoKilogramAlternativeWhenLighterOrEqualToA() {
        BuyerNeeds needs = documentNeeds(Carry.DAILY);
        LaptopOffer lighterA = offer(1, 1_000_000, 2.1, 16, 512);
        LaptopOffer lighterB = offer(2, 1_100_000, 2.0, 32, 1024);
        Recommendation lighter = engine.recommend(
                needs, List.of(lighterA, lighterB), TestSupport.NOW);
        assertThat(lighter.alternative()).isPresent();
        assertThat(lighter.alternative().get().offer().id()).isEqualTo(2L);

        LaptopOffer equalA = offer(3, 1_000_000, 2.0, 16, 512);
        LaptopOffer equalB = offer(4, 1_100_000, 2.0, 32, 1024);
        Recommendation equal = engine.recommend(needs, List.of(equalA, equalB), TestSupport.NOW);
        assertThat(equal.alternative()).isPresent();
        assertThat(equal.alternative().get().offer().id()).isEqualTo(4L);
    }

    @ParameterizedTest
    @EnumSource(value = Carry.class, names = {"SOMETIMES", "HOME"})
    void nonDailyCarriesKeepHeavierTwoKilogramAlternative(Carry carry) {
        BuyerNeeds needs = documentNeeds(carry);
        LaptopOffer a = offer(1, 1_000_000, 1.5, 16, 512);
        LaptopOffer heavyB = offer(2, 1_100_000, 2.1, 32, 1024);

        Recommendation recommendation = engine.recommend(needs, List.of(a, heavyB), TestSupport.NOW);

        assertThat(recommendation.alternative()).isPresent();
        assertThat(recommendation.alternative().get().offer().id()).isEqualTo(2L);
    }

    @Test
    void dailyCadAndDocumentAtTwoMillionDropsHeavierLenovoLoqAlternative() {
        BuyerNeeds needs = new BuyerNeeds(2_000_000, Purpose.CAD_3D, Set.of(Purpose.DOCUMENT),
                Carry.DAILY, EnumSet.of(OsChoice.WINDOWS_SELF_INSTALL), false, Priority.BALANCED,
                false, Constraints.none(), Constraints.none());

        Recommendation recommendation = engine.recommend(needs, TestSupport.catalog(), TestSupport.NOW);

        assertThat(recommendation.economical()).isPresent();
        Pick a = recommendation.economical().get();
        assertThat(a.offer().id()).isEqualTo(8367L);
        assertThat(a.offer().weightKg()).isEqualTo(1.95);
        assertThat(recommendation.alternative()).isEmpty();
    }
}
