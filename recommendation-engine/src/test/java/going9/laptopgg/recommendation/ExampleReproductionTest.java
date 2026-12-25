package going9.laptopgg.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class ExampleReproductionTest {
    private final RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());

    @Test
    void reproducesDocumentExampleWithFiftyThousandAndWeightDifference() {
        BuyerNeeds needs = TestSupport.needs(2_000_000, Purpose.DOCUMENT, Carry.DAILY);
        LaptopOffer a = TestSupport.offer(1).name("A").price(950_000).cpu("120U")
                .ram(16).storage(512).weight(1.55).build();
        LaptopOffer b = TestSupport.offer(2).name("B").price(1_070_000).cpu("120U")
                .ram(16).storage(512).weight(1.20).build();
        Recommendation recommendation = engine.recommend(needs, List.of(a, b), TestSupport.NOW);

        assertThat(recommendation.economical()).isPresent();
        assertThat(recommendation.economical().get().offer().id()).isEqualTo(1L);
        assertThat(recommendation.economical().get().differences()).isEmpty();
        assertThat(recommendation.alternative()).isPresent();
        Pick alternative = recommendation.alternative().get();
        assertThat(alternative.offer().id()).isEqualTo(2L);
        assertThat(alternative.differences())
                .anyMatch(d -> d.text().contains("350g"))
                .anyMatch(d -> d.text().contains("12만원"));
        assertThat(alternative.differences())
                .anyMatch(d -> d.text().contains("350g")
                        && d.direction() == Difference.Direction.BETTER)
                .anyMatch(d -> d.text().contains("12만원")
                        && d.direction() == Difference.Direction.WORSE);
    }

    @Test
    void compareReportsDirectionsAndNeutralForMissingValues() {
        LaptopOffer base = TestSupport.offer(1).price(950_000).weight(1.55).ram(16)
                .storage(512).cpu("120U").gpu("Intel Graphics").screen(14).battery(60.0)
                .os("Windows 11 Home").build();
        LaptopOffer other = TestSupport.offer(2).price(1_070_000).weight(1.20).ram(32)
                .storage(1024).cpu("255H").gpu("RTX5060").tgp(90).screen(16).battery(80.0)
                .os("freedos").build();
        List<Difference> differences = engine.compare(base, other);
        assertThat(differences).anyMatch(d -> d.field().equals("price")
                && d.direction() == Difference.Direction.WORSE);
        assertThat(differences).anyMatch(d -> d.field().equals("weight")
                && d.direction() == Difference.Direction.BETTER && d.text().contains("350g"));
        assertThat(differences).anyMatch(d -> d.field().equals("ram")
                && d.direction() == Difference.Direction.BETTER);
        assertThat(differences).anyMatch(d -> d.field().equals("storage")
                && d.direction() == Difference.Direction.BETTER);
        assertThat(differences).anyMatch(d -> d.field().equals("cpuTier")
                && d.direction() == Difference.Direction.BETTER);
        assertThat(differences).anyMatch(d -> d.field().equals("gpuTier")
                && d.direction() == Difference.Direction.BETTER);
        assertThat(differences).anyMatch(d -> d.field().equals("screenSize")
                && d.direction() == Difference.Direction.NEUTRAL);
        assertThat(differences).anyMatch(d -> d.field().equals("battery")
                && d.direction() == Difference.Direction.BETTER);
        assertThat(differences).anyMatch(d -> d.field().equals("os")
                && d.direction() == Difference.Direction.WORSE);

        LaptopOffer missing = TestSupport.offer(3).cpu("120U").weight(null).ram(null).gpu(null)
                .battery(null).screen(null).price(null).os(null).build();
        List<Difference> neutral = engine.compare(base, missing);
        assertThat(neutral).isNotEmpty();
        for (Difference difference : neutral) {
            assertThat(difference.direction()).isEqualTo(Difference.Direction.NEUTRAL);
            assertThat(difference.text()).contains("확인되지 않아 비교할 수 없어요");
        }
        assertThat(engine.compare(base, base)).isEmpty();
    }
}
