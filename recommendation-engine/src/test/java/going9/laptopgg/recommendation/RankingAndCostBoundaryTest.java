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
    void economicalOrderingPrefersFitThenPreferencesThenCostThenFreshnessThenId() {
        BuyerNeeds video = TestSupport.needs(3_000_000, Purpose.VIDEO_EDIT, Carry.HOME);
        LaptopOffer possible = TestSupport.offer(1).price(800_000).cpu("125U").ram(16)
                .gpu("RTX3050").storage(512).build();
        LaptopOffer sufficient = TestSupport.offer(2).price(2_000_000).cpu("255H").ram(32)
                .gpu("RTX5060").storage(1024).weight(1.8).build();
        assertThat(engine.recommend(video, List.of(possible, sufficient), TestSupport.NOW)
                .economical().orElseThrow().offer().id()).isEqualTo(2L);

        BuyerNeeds daily = TestSupport.needs(2_000_000, Purpose.DOCUMENT, Carry.DAILY);
        LaptopOffer mismatched = TestSupport.offer(1).price(800_000).cpu("120U")
                .weight(1.8).screen(15).build();
        LaptopOffer matched = TestSupport.offer(2).price(1_200_000).cpu("120U")
                .weight(1.5).screen(14).build();
        assertThat(engine.recommend(daily, List.of(mismatched, matched), TestSupport.NOW)
                .economical().orElseThrow().offer().id()).isEqualTo(2L);

        BuyerNeeds document = TestSupport.needs(2_000_000, Purpose.DOCUMENT, Carry.HOME);
        LaptopOffer cheap = TestSupport.offer(1).price(900_000).cpu("120U").build();
        LaptopOffer expensive = TestSupport.offer(2).price(1_000_000).cpu("120U").build();
        assertThat(engine.recommend(document, List.of(cheap, expensive), TestSupport.NOW)
                .economical().orElseThrow().offer().id()).isEqualTo(1L);

        LaptopOffer older = TestSupport.offer(1).price(900_000).cpu("120U")
                .priceCheckedAt(TestSupport.NOW.minus(Duration.ofHours(2))).build();
        LaptopOffer newer = TestSupport.offer(2).price(900_000).cpu("120U")
                .priceCheckedAt(TestSupport.NOW.minus(Duration.ofHours(1))).build();
        assertThat(engine.recommend(document, List.of(older, newer), TestSupport.NOW)
                .economical().orElseThrow().offer().id()).isEqualTo(2L);

        LaptopOffer lowId = TestSupport.offer(1).price(900_000).cpu("120U")
                .priceCheckedAt(TestSupport.NOW.minus(Duration.ofHours(1))).build();
        LaptopOffer highId = TestSupport.offer(2).price(900_000).cpu("120U")
                .priceCheckedAt(TestSupport.NOW.minus(Duration.ofHours(1))).build();
        assertThat(engine.recommend(document, List.of(highId, lowId), TestSupport.NOW)
                .economical().orElseThrow().offer().id()).isEqualTo(1L);
    }

    @Test
    void windowsCostIsAddedOrReportedUnknown() {
        RecommendationEngine withLicenseCost = new RecommendationEngine(
                new EnginePolicy(Duration.ofHours(48), 100_000, 100_000));
        BuyerNeeds exact = TestSupport.needs(1_050_000, Purpose.DOCUMENT);
        LaptopOffer freedos = TestSupport.offer(1).price(950_000).os("freedos").build();
        Pick pick = withLicenseCost.recommend(exact, List.of(freedos), TestSupport.NOW)
                .economical().orElseThrow();
        assertThat(pick.totalCostWon()).isEqualTo(1_050_000L);
        assertThat(pick.windowsCostUnknown()).isFalse();

        Recommendation over = withLicenseCost.recommend(TestSupport.needs(1_049_999, Purpose.DOCUMENT),
                List.of(freedos), TestSupport.NOW);
        assertThat(over.economical()).isEmpty();
        assertThat(over.excluded()).containsEntry(Exclusion.OVER_BUDGET, 1);

        BuyerNeeds licensed = new BuyerNeeds(1_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.of(OsChoice.WINDOWS_SELF_INSTALL), true, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        Pick licensedPick = withLicenseCost.recommend(licensed, List.of(freedos), TestSupport.NOW)
                .economical().orElseThrow();
        assertThat(licensedPick.totalCostWon()).isEqualTo(950_000L);
        assertThat(licensedPick.windowsCostUnknown()).isFalse();

        BuyerNeeds unlicensed = new BuyerNeeds(1_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.of(OsChoice.WINDOWS_SELF_INSTALL), false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        Pick unknownPick = engine.recommend(unlicensed, List.of(freedos), TestSupport.NOW)
                .economical().orElseThrow();
        assertThat(unknownPick.totalCostWon()).isEqualTo(950_000L);
        assertThat(unknownPick.windowsCostUnknown()).isTrue();
        assertThat(unknownPick.unknowns()).extracting(Note::code).contains("WINDOWS_COST_UNKNOWN");
        assertThat(unknownPick.unknowns()).anyMatch(n -> n.text().contains("별도"));

        BuyerNeeds windowsNeeded = new BuyerNeeds(1_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.of(OsChoice.WINDOWS_PREINSTALLED), false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        LaptopOffer windows = TestSupport.offer(1).price(1_000_000).os("Windows 11 Home").build();
        Pick windowsPick = withLicenseCost.recommend(windowsNeeded, List.of(windows), TestSupport.NOW)
                .economical().orElseThrow();
        assertThat(windowsPick.totalCostWon()).isEqualTo(1_000_000L);
        assertThat(windowsPick.windowsCostUnknown()).isFalse();
    }

    @Test
    void alternativeRequiresBenefitThresholdAndExplainsCost() {
        BuyerNeeds daily = TestSupport.needs(2_000_000, Purpose.DOCUMENT, Carry.DAILY);
        LaptopOffer base = TestSupport.offer(1).price(1_000_000).cpu("120U").weight(1.60).build();
        LaptopOffer tooExpensive = TestSupport.offer(2).price(1_210_000).cpu("120U").weight(1.40).build();
        Recommendation rejected = engine.recommend(daily, List.of(base, tooExpensive), TestSupport.NOW);
        assertThat(rejected.alternative()).isEmpty();

        LaptopOffer exactCost = TestSupport.offer(2).price(1_200_000).cpu("120U").weight(1.40).build();
        Recommendation accepted = engine.recommend(daily, List.of(base, exactCost), TestSupport.NOW);
        assertThat(accepted.alternative()).isPresent();
        Pick alternative = accepted.alternative().get();
        assertThat(alternative.differences())
                .anyMatch(d -> d.text().contains("20만원"))
                .anyMatch(d -> d.text().contains("200g"));
    }

    @Test
    void alternativeNeedsScoreAtLeastTwoUnlessPortabilityDoublesWeight() {
        LaptopOffer base = TestSupport.offer(1).price(1_000_000).cpu("120U").weight(1.60).build();
        LaptopOffer lighter = TestSupport.offer(2).price(1_050_000).cpu("120U").weight(1.45).build();

        Recommendation balanced = engine.recommend(
                TestSupport.needs(2_000_000, Purpose.DOCUMENT, Carry.DAILY),
                List.of(base, lighter), TestSupport.NOW);
        assertThat(balanced.alternative()).isEmpty();

        BuyerNeeds portable = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.DAILY,
                EnumSet.allOf(OsChoice.class), false, Priority.PORTABILITY, false,
                Constraints.none(), Constraints.none());
        Recommendation portability = engine.recommend(portable, List.of(base, lighter), TestSupport.NOW);
        assertThat(portability.alternative()).isPresent();
    }

    @Test
    void alternativeRespectsPolicyPointValueAndPreferenceAndFitRegressions() {
        LaptopOffer base = TestSupport.offer(1).price(1_000_000).cpu("120U").weight(1.60).build();
        LaptopOffer lighter = TestSupport.offer(2).price(1_200_000).cpu("120U").weight(1.40).build();
        RecommendationEngine halfPoint = new RecommendationEngine(
                new EnginePolicy(Duration.ofHours(48), null, 50_000));
        assertThat(halfPoint.recommend(TestSupport.needs(2_000_000, Purpose.DOCUMENT, Carry.DAILY),
                List.of(base, lighter), TestSupport.NOW).alternative()).isEmpty();

        BuyerNeeds withStoragePreference = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(),
                Carry.DAILY, EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false,
                Constraints.none(), new Constraints(null, null, null, 512, null, null));
        LaptopOffer smaller = TestSupport.offer(2).price(1_100_000).cpu("120U").weight(1.40)
                .storage(256).build();
        Recommendation regression = engine.recommend(withStoragePreference, List.of(base, smaller),
                TestSupport.NOW);
        assertThat(regression.alternative()).isEmpty();

        BuyerNeeds documentLightGame = new BuyerNeeds(2_000_000, Purpose.DOCUMENT,
                Set.of(Purpose.LIGHT_GAME), Carry.DAILY, EnumSet.allOf(OsChoice.class), false,
                Priority.BALANCED, false, Constraints.none(), Constraints.none());
        LaptopOffer goodSecondary = TestSupport.offer(1).price(1_000_000).cpu("125U")
                .gpu("Radeon 680M").weight(1.60).build();
        LaptopOffer worseSecondary = TestSupport.offer(2).price(1_050_000).cpu("125U")
                .gpu("Intel Graphics").weight(1.20).build();
        Recommendation worseFit = engine.recommend(documentLightGame,
                List.of(goodSecondary, worseSecondary), TestSupport.NOW);
        assertThat(worseFit.alternative()).isEmpty();
    }

    @Test
    void alternativeBenefitsCoverWindowsCpuAndPriorityMultiplier() {
        BuyerNeeds home = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), true, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        LaptopOffer freedos = TestSupport.offer(1).price(1_000_000).cpu("120U")
                .weight(1.4).os("freedos").build();
        LaptopOffer windows = TestSupport.offer(2).price(1_200_000).cpu("120U")
                .weight(1.4).os("Windows 11 Home").build();
        assertThat(engine.recommend(home, List.of(freedos, windows), TestSupport.NOW).alternative())
                .isPresent();

        BuyerNeeds coding = TestSupport.needs(2_000_000, Purpose.CODING, Carry.HOME);
        LaptopOffer cpu3 = TestSupport.offer(1).price(1_000_000).cpu("125U").ram(16)
                .storage(512).build();
        LaptopOffer cpu4 = TestSupport.offer(2).price(1_250_000).cpu("255H").ram(16)
                .storage(512).build();
        assertThat(engine.recommend(coding, List.of(cpu3, cpu4), TestSupport.NOW).alternative())
                .isEmpty();
        BuyerNeeds performance = new BuyerNeeds(2_000_000, Purpose.CODING, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.PERFORMANCE, false,
                Constraints.none(), Constraints.none());
        assertThat(engine.recommend(performance, List.of(cpu3, cpu4), TestSupport.NOW).alternative())
                .isPresent();
    }

    @Test
    void cheaperTradeoffFindsHeavierPreferredAndSecondaryConcessionsAtFiftyThousandBoundary() {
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

        BuyerNeeds preferred = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false, Constraints.none(),
                new Constraints(1.6, null, null, null, null, null));
        LaptopOffer preferredBest = TestSupport.offer(1).price(1_200_000).cpu("120U")
                .weight(1.6).screen(15).build();
        LaptopOffer preferredCheap = TestSupport.offer(2).price(1_000_000).cpu("120U")
                .weight(1.7).screen(15).build();
        Relaxation condition = engine.recommend(preferred,
                List.of(preferredBest, preferredCheap), TestSupport.NOW).cheaperTradeoff().orElseThrow();
        assertThat(condition.kind()).isEqualTo(Relaxation.Kind.PREFERRED_CONDITION);

        BuyerNeeds secondary = new BuyerNeeds(2_000_000, Purpose.DOCUMENT,
                Set.of(Purpose.HEAVY_GAME), Carry.HOME, EnumSet.allOf(OsChoice.class), false,
                Priority.BALANCED, false, Constraints.none(), Constraints.none());
        LaptopOffer gaming = TestSupport.offer(1).price(1_200_000).cpu("255H").ram(16)
                .gpu("RTX5060").tgp(90).storage(512).weight(1.4).build();
        LaptopOffer office = TestSupport.offer(2).price(1_000_000).cpu("255H").ram(16)
                .gpu("Intel Graphics").storage(512).weight(1.4).build();
        Relaxation secondaryRelax = engine.recommend(secondary,
                List.of(gaming, office), TestSupport.NOW).cheaperTradeoff().orElseThrow();
        assertThat(secondaryRelax.kind()).isEqualTo(Relaxation.Kind.SECONDARY_PURPOSE);
        assertThat(secondaryRelax.value()).isEqualTo("HEAVY_GAME");
    }
}
