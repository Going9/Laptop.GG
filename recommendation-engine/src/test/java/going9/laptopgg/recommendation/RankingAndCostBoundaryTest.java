package going9.laptopgg.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class RankingAndCostBoundaryTest {
    private final RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());

    @Test
    void windowsCostIsAddedOrReportedUnknown() {
        RecommendationEngine withLicenseCost = new RecommendationEngine(
                new EnginePolicy(Duration.ofHours(48), 100_000));
        BuyerNeeds exact = TestSupport.needs(1_050_000, Purpose.DOCUMENT);
        LaptopOffer freedos = TestSupport.offer(1).price(950_000).os("freedos").build();
        Pick pick = withLicenseCost.recommend(exact, List.of(freedos), TestSupport.NOW)
                .best().orElseThrow();
        assertThat(pick.totalCostWon()).isEqualTo(1_050_000L);
        assertThat(pick.windowsCostUnknown()).isFalse();

        Recommendation over = withLicenseCost.recommend(TestSupport.needs(1_049_999, Purpose.DOCUMENT),
                List.of(freedos), TestSupport.NOW);
        assertThat(over.best()).isEmpty();
        assertThat(over.excluded()).containsEntry(Exclusion.OVER_BUDGET, 1);

        BuyerNeeds licensed = new BuyerNeeds(1_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.of(OsChoice.WINDOWS_SELF_INSTALL), true, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        Pick licensedPick = withLicenseCost.recommend(licensed, List.of(freedos), TestSupport.NOW)
                .best().orElseThrow();
        assertThat(licensedPick.totalCostWon()).isEqualTo(950_000L);
        assertThat(licensedPick.windowsCostUnknown()).isFalse();

        BuyerNeeds unlicensed = new BuyerNeeds(1_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.of(OsChoice.WINDOWS_SELF_INSTALL), false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        Pick unknownPick = engine.recommend(unlicensed, List.of(freedos), TestSupport.NOW)
                .best().orElseThrow();
        assertThat(unknownPick.totalCostWon()).isEqualTo(950_000L);
        assertThat(unknownPick.windowsCostUnknown()).isTrue();
        assertThat(unknownPick.unknowns()).extracting(Note::code).contains("WINDOWS_COST_UNKNOWN");
        assertThat(unknownPick.unknowns()).anyMatch(n -> n.text().contains("별도"));

        BuyerNeeds windowsNeeded = new BuyerNeeds(1_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.of(OsChoice.WINDOWS_PREINSTALLED), false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        LaptopOffer windows = TestSupport.offer(1).price(1_000_000).os("Windows 11 Home").build();
        Pick windowsPick = withLicenseCost.recommend(windowsNeeded, List.of(windows), TestSupport.NOW)
                .best().orElseThrow();
        assertThat(windowsPick.totalCostWon()).isEqualTo(1_000_000L);
        assertThat(windowsPick.windowsCostUnknown()).isFalse();
    }

    @Test
    void cheaperTradeoffFindsHeavierConcessionAtFiftyThousandBoundary() {
        BuyerNeeds daily = TestSupport.needs(2_000_000, Purpose.DOCUMENT, Carry.DAILY);
        LaptopOffer best = TestSupport.offer(1).price(1_200_000).cpu("120U").weight(1.5).build();
        LaptopOffer justUnder = TestSupport.offer(2).price(1_160_000).cpu("120U")
                .weight(1.8).screen(15).build();
        assertThat(engine.recommend(daily, List.of(best, justUnder), TestSupport.NOW).cheaperTradeoff())
                .isEmpty();
        LaptopOffer exact = TestSupport.offer(2).price(1_150_000).cpu("120U")
                .weight(1.8).screen(15).build();
        Relaxation heavier = engine.recommend(daily, List.of(best, exact), TestSupport.NOW)
                .cheaperTradeoff().orElseThrow();
        assertThat(heavier.kind()).isEqualTo(Relaxation.Kind.HEAVIER);
        assertThat(heavier.exampleLaptopId()).isEqualTo(2L);
        assertThat(heavier.exampleTotalCostWon()).isEqualTo(1_150_000L);
    }
}
