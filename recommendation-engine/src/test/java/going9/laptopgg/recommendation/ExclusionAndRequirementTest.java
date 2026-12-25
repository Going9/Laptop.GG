package going9.laptopgg.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ExclusionAndRequirementTest {
    private final RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());

    private Recommendation recommend(BuyerNeeds needs, LaptopOffer offer) {
        return engine.recommend(needs, List.of(offer), TestSupport.NOW);
    }

    private Exclusion onlyExclusion(BuyerNeeds needs, LaptopOffer offer) {
        Recommendation recommendation = recommend(needs, offer);
        assertThat(recommendation.economical()).isEmpty();
        assertThat(recommendation.excluded()).hasSize(1);
        return recommendation.excluded().keySet().iterator().next();
    }

    @Test
    void eligibilityAndExclusionOrderFollowDesign() {
        BuyerNeeds needs = TestSupport.needs(2_000_000, Purpose.DOCUMENT);
        assertThat(onlyExclusion(needs, TestSupport.offer(1).active(false).build()))
                .isEqualTo(Exclusion.NOT_LINKED);
        assertThat(onlyExclusion(needs, TestSupport.offer(1).affiliateUrl("https://evil.com/a").build()))
                .isEqualTo(Exclusion.NOT_LINKED);
        assertThat(onlyExclusion(needs, TestSupport.offer(1)
                .sourceProductUrl("https://www.coupang.com/vp/products/1?itemId=1").build()))
                .isEqualTo(Exclusion.OPTION_UNVERIFIED);
        for (OfferStatus status : List.of(OfferStatus.SOLD_OUT, OfferStatus.MISMATCH, OfferStatus.HELD)) {
            assertThat(onlyExclusion(needs, TestSupport.offer(1).status(status).build()))
                    .isEqualTo(Exclusion.NOT_AVAILABLE);
        }
        assertThat(onlyExclusion(needs, TestSupport.offer(1).price(null).build()))
                .isEqualTo(Exclusion.STALE_PRICE);
        assertThat(onlyExclusion(needs, TestSupport.offer(1).price(0).build()))
                .isEqualTo(Exclusion.STALE_PRICE);
        assertThat(onlyExclusion(needs, TestSupport.offer(1).weight(0.5).screen(14).build()))
                .isEqualTo(Exclusion.SPEC_HELD);

        BuyerNeeds required = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false,
                new Constraints(1.2, null, null, null, null, null), Constraints.none());
        assertThat(onlyExclusion(required, TestSupport.offer(1).weight(1.3).build()))
                .isEqualTo(Exclusion.REQUIRED_VIOLATED);
        assertThat(onlyExclusion(required, TestSupport.offer(1).weight(null).build()))
                .isEqualTo(Exclusion.REQUIRED_UNKNOWN);
        assertThat(onlyExclusion(needs, TestSupport.offer(1).os("ChromeOS").build()))
                .isEqualTo(Exclusion.OS_MISMATCH);
        assertThat(onlyExclusion(TestSupport.needs(999_999, Purpose.DOCUMENT),
                TestSupport.offer(1).price(1_000_000).build()))
                .isEqualTo(Exclusion.OVER_BUDGET);
        assertThat(onlyExclusion(needs, TestSupport.offer(1).cpu("N100").ram(4).build()))
                .isEqualTo(Exclusion.PURPOSE_INSUFFICIENT);
        assertThat(onlyExclusion(needs, TestSupport.offer(1).cpu(null).ram(16).build()))
                .isEqualTo(Exclusion.PURPOSE_UNKNOWN);

        // Earlier reasons win when several conditions fail.
        assertThat(onlyExclusion(required, TestSupport.offer(1).active(false).weight(2.0).build()))
                .isEqualTo(Exclusion.NOT_LINKED);
        assertThat(onlyExclusion(required, TestSupport.offer(1)
                .sourceProductUrl("https://www.coupang.com/vp/products/1").weight(2.0).build()))
                .isEqualTo(Exclusion.OPTION_UNVERIFIED);
        assertThat(onlyExclusion(required, TestSupport.offer(1).status(OfferStatus.SOLD_OUT)
                .weight(2.0).build())).isEqualTo(Exclusion.NOT_AVAILABLE);
        assertThat(onlyExclusion(required, TestSupport.offer(1)
                .priceCheckedAt(TestSupport.NOW.minus(Duration.ofHours(49))).weight(2.0).build()))
                .isEqualTo(Exclusion.STALE_PRICE);
        assertThat(onlyExclusion(required, TestSupport.offer(1).weight(0.5).screen(14).build()))
                .isEqualTo(Exclusion.SPEC_HELD);
        BuyerNeeds osAndBudget = new BuyerNeeds(500_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                Set.of(OsChoice.MACOS), false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        assertThat(onlyExclusion(osAndBudget, TestSupport.offer(1).price(1_000_000).build()))
                .isEqualTo(Exclusion.OS_MISMATCH);
        BuyerNeeds tight = TestSupport.needs(500_000, Purpose.DOCUMENT);
        assertThat(onlyExclusion(tight, TestSupport.offer(1).price(1_000_000).cpu("N100").ram(8).build()))
                .isEqualTo(Exclusion.OVER_BUDGET);
    }

    @Test
    void freshnessBoundaryIsInclusiveAndFutureIsNotFresh() {
        BuyerNeeds needs = TestSupport.needs(2_000_000, Purpose.DOCUMENT);
        LaptopOffer exact = TestSupport.offer(1)
                .priceCheckedAt(TestSupport.NOW.minus(Duration.ofHours(48))).build();
        assertThat(recommend(needs, exact).economical()).isNotEmpty();

        LaptopOffer tooOld = TestSupport.offer(1)
                .priceCheckedAt(TestSupport.NOW.minus(Duration.ofHours(48)).minusSeconds(1)).build();
        assertThat(onlyExclusion(needs, tooOld)).isEqualTo(Exclusion.STALE_PRICE);

        LaptopOffer future = TestSupport.offer(1)
                .priceCheckedAt(TestSupport.NOW.plusSeconds(1)).build();
        assertThat(onlyExclusion(needs, future)).isEqualTo(Exclusion.STALE_PRICE);

        RecommendationEngine oneHour = new RecommendationEngine(
                new EnginePolicy(Duration.ofHours(1), null, 100_000));
        LaptopOffer hourExact = TestSupport.offer(1)
                .priceCheckedAt(TestSupport.NOW.minus(Duration.ofHours(1))).build();
        assertThat(oneHour.recommend(needs, List.of(hourExact), TestSupport.NOW).economical()).isNotEmpty();
        LaptopOffer hourOld = TestSupport.offer(1)
                .priceCheckedAt(TestSupport.NOW.minus(Duration.ofHours(1)).minusMillis(1)).build();
        assertThat(oneHour.recommend(needs, List.of(hourOld), TestSupport.NOW).economical()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
            "1.6,false", "1.6001,true"
    })
    void requiredMaxWeightBoundary(double weight, boolean violated) {
        BuyerNeeds needs = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false,
                new Constraints(1.6, null, null, null, null, null), Constraints.none());
        LaptopOffer offer = TestSupport.offer(1).weight(weight).screen(14).build();
        if (violated) {
            assertThat(onlyExclusion(needs, offer)).isEqualTo(Exclusion.REQUIRED_VIOLATED);
        } else {
            assertThat(recommend(needs, offer).economical()).isNotEmpty();
        }
    }

    @ParameterizedTest
    @CsvSource({"16,false", "15,true"})
    void requiredMinRamBoundary(int ram, boolean violated) {
        BuyerNeeds needs = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false,
                new Constraints(null, 16, null, null, null, null), Constraints.none());
        LaptopOffer offer = TestSupport.offer(1).ram(ram).build();
        if (violated) {
            assertThat(onlyExclusion(needs, offer)).isEqualTo(Exclusion.REQUIRED_VIOLATED);
        } else {
            assertThat(recommend(needs, offer).economical()).isNotEmpty();
        }
    }

    @Test
    void requiredRamUpgradeableBoundary() {
        BuyerNeeds requiredTrue = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false,
                new Constraints(null, null, true, null, null, null), Constraints.none());
        assertThat(recommend(requiredTrue, TestSupport.offer(1).ramUpgradeable(true).build())
                .economical()).isNotEmpty();
        assertThat(onlyExclusion(requiredTrue, TestSupport.offer(1).ramUpgradeable(false).build()))
                .isEqualTo(Exclusion.REQUIRED_VIOLATED);
        assertThat(onlyExclusion(requiredTrue, TestSupport.offer(1).ramUpgradeable(null).build()))
                .isEqualTo(Exclusion.REQUIRED_UNKNOWN);

        BuyerNeeds requiredFalse = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false,
                new Constraints(null, null, false, null, null, null), Constraints.none());
        assertThat(recommend(requiredFalse, TestSupport.offer(1).ramUpgradeable(false).build())
                .economical()).isNotEmpty();
        assertThat(onlyExclusion(requiredFalse, TestSupport.offer(1).ramUpgradeable(true).build()))
                .isEqualTo(Exclusion.REQUIRED_VIOLATED);
    }

    @ParameterizedTest
    @CsvSource({"512,false", "511,true"})
    void requiredStorageBoundary(int storage, boolean violated) {
        BuyerNeeds needs = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false,
                new Constraints(null, null, null, 512, null, null), Constraints.none());
        LaptopOffer offer = TestSupport.offer(1).storage(storage).build();
        if (violated) {
            assertThat(onlyExclusion(needs, offer)).isEqualTo(Exclusion.REQUIRED_VIOLATED);
        } else {
            assertThat(recommend(needs, offer).economical()).isNotEmpty();
        }
    }

    @Test
    void requiredScreenBoundaries() {
        BuyerNeeds needs = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false,
                new Constraints(null, null, null, null, 14, 16), Constraints.none());
        assertThat(recommend(needs, TestSupport.offer(1).screen(14).build()).economical()).isNotEmpty();
        assertThat(recommend(needs, TestSupport.offer(1).screen(16).build()).economical()).isNotEmpty();
        assertThat(onlyExclusion(needs, TestSupport.offer(1).screen(13).build()))
                .isEqualTo(Exclusion.REQUIRED_VIOLATED);
        assertThat(onlyExclusion(needs, TestSupport.offer(1).screen(17).build()))
                .isEqualTo(Exclusion.REQUIRED_VIOLATED);
        assertThat(onlyExclusion(needs, TestSupport.offer(1).screen(null).build()))
                .isEqualTo(Exclusion.REQUIRED_UNKNOWN);
    }

    @Test
    void unknownRequiredValuesWinOverLaterChecksInFieldOrder() {
        BuyerNeeds needs = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                Set.of(OsChoice.MACOS), false, Priority.BALANCED, false,
                new Constraints(null, 16, null, null, null, null), Constraints.none());
        LaptopOffer offer = TestSupport.offer(1).ram(15).os("Windows 11 Home").build();
        assertThat(onlyExclusion(needs, offer)).isEqualTo(Exclusion.REQUIRED_VIOLATED);
        BuyerNeeds weightAndRam = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                Set.of(OsChoice.MACOS), false, Priority.BALANCED, false,
                new Constraints(1.5, 32, null, null, null, null), Constraints.none());
        assertThat(onlyExclusion(weightAndRam, TestSupport.offer(1).weight(null).ram(16).build()))
                .isEqualTo(Exclusion.REQUIRED_UNKNOWN);
    }

    @ParameterizedTest
    @CsvSource({
            "DAILY,1.6,false", "DAILY,1.6001,true",
            "SOMETIMES,2.3,false", "SOMETIMES,2.3001,true"
    })
    void carryWeightPreferenceIsSoftAndBoundaryIsInclusive(Carry carry, double weight, boolean caution) {
        BuyerNeeds needs = TestSupport.needs(2_000_000, Purpose.DOCUMENT, carry);
        LaptopOffer offer = TestSupport.offer(1).weight(weight).screen(16).build();
        Recommendation recommendation = recommend(needs, offer);
        assertThat(recommendation.economical()).isNotEmpty();
        Pick pick = recommendation.economical().get();
        if (caution) {
            assertThat(pick.cautions()).extracting(Note::code).contains("CARRY_WEIGHT");
        } else {
            assertThat(pick.cautions()).extracting(Note::code).doesNotContain("CARRY_WEIGHT");
        }
    }

    @Test
    void dailyCarryRequiresKnownWeightWhileOtherCarryModesStayUnchanged() {
        BuyerNeeds daily = TestSupport.needs(2_000_000, Purpose.DOCUMENT, Carry.DAILY);
        LaptopOffer noWeight = TestSupport.offer(1).weight(null).build();
        assertThat(onlyExclusion(daily, noWeight)).isEqualTo(Exclusion.REQUIRED_UNKNOWN);

        BuyerNeeds sometimes = TestSupport.needs(2_000_000, Purpose.DOCUMENT, Carry.SOMETIMES);
        Recommendation sometimesRecommendation = recommend(sometimes, noWeight);
        assertThat(sometimesRecommendation.excluded()).isEmpty();
        assertThat(sometimesRecommendation.economical()).isPresent();
        Pick sometimesPick = sometimesRecommendation.economical().get();
        assertThat(sometimesPick.unknowns()).extracting(Note::code).contains("WEIGHT_UNKNOWN");

        BuyerNeeds home = TestSupport.needs(2_000_000, Purpose.DOCUMENT, Carry.HOME);
        Recommendation homeRecommendation = recommend(home, noWeight);
        assertThat(homeRecommendation.excluded()).isEmpty();
        assertThat(homeRecommendation.economical()).isPresent();
        assertThat(homeRecommendation.economical().get().unknowns())
                .extracting(Note::code).doesNotContain("WEIGHT_UNKNOWN");
    }

    @Test
    void homeHasNoCarryWeightPreference() {
        BuyerNeeds needs = TestSupport.needs(2_000_000, Purpose.DOCUMENT, Carry.HOME);
        LaptopOffer offer = TestSupport.offer(1).weight(2.9).screen(16).build();
        Pick pick = recommend(needs, offer).economical().orElseThrow();
        assertThat(pick.cautions()).extracting(Note::code).doesNotContain("CARRY_WEIGHT");
    }

    @Test
    void preferredConditionsOnlyCountAsMismatches() {
        BuyerNeeds needs = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(Purpose.CODING),
                Carry.HOME, EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false,
                Constraints.none(),
                new Constraints(1.2, 32, null, null, null, null));
        LaptopOffer offer = TestSupport.offer(1).weight(1.4).ram(16).screen(14).build();
        Recommendation recommendation = recommend(needs, offer);
        assertThat(recommendation.economical()).isPresent();
        Pick pick = recommendation.economical().get();
        assertThat(pick.cautions()).extracting(Note::code)
                .contains("PREFERRED_WEIGHT", "PREFERRED_RAM")
                .doesNotContain("SECONDARY_FIT_INSUFFICIENT");
        assertThat(pick.reasons()).extracting(Note::code).contains("SECONDARY_FIT_OK");
    }

    @Test
    void insufficientSecondaryPurposeIsExcluded() {
        BuyerNeeds needs = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(Purpose.HEAVY_GAME),
                Carry.HOME, EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        LaptopOffer offer = TestSupport.offer(1).weight(1.4).ram(16).screen(14).build();
        assertThat(onlyExclusion(needs, offer)).isEqualTo(Exclusion.PURPOSE_INSUFFICIENT);
    }

    @Test
    void unknownSecondaryPurposeIsExcluded() {
        BuyerNeeds needs = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(Purpose.LIGHT_GAME),
                Carry.HOME, EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        LaptopOffer offer = TestSupport.offer(1).cpu("120U").ram(16).gpu(null).build();
        assertThat(onlyExclusion(needs, offer)).isEqualTo(Exclusion.PURPOSE_UNKNOWN);
    }
}
