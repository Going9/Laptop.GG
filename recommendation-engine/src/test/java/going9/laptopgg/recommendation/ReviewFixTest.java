package going9.laptopgg.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ReviewFixTest {
    private final RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());

    private static BuyerNeeds documentNeeds(Carry carry) {
        return new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), carry,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
    }

    private Pick onlyPick(BuyerNeeds needs, LaptopOffer offer) {
        return engine.recommend(needs, List.of(offer), TestSupport.NOW).economical().orElseThrow();
    }

    @ParameterizedTest
    @CsvSource({
            "DAILY,1.6,true,false",
            "DAILY,1.61,false,false",
            "SOMETIMES,1.9,true,false",
            "SOMETIMES,1.91,false,false",
            "SOMETIMES,1.99,false,false",
            "SOMETIMES,2.0,false,true",
            "SOMETIMES,2.3,false,true",
            "SOMETIMES,2.31,false,true",
            "DAILY,2.0,false,true"
    })
    void mobilityReasonUsesSeparateThresholdFromPreference(
            Carry carry, double weight, boolean mobilityReason, boolean heavyCaution
    ) {
        LaptopOffer offer = TestSupport.offer(1).cpu("125U").ram(16).storage(512)
                .weight(weight).screen(16).build();
        Pick pick = onlyPick(documentNeeds(carry), offer);
        boolean hasMobility = pick.reasons().stream().anyMatch(n -> n.code().equals("MOBILITY_OK"));
        boolean hasHeavy = pick.cautions().stream().anyMatch(n -> n.code().equals("WEIGHT_HEAVY"));
        assertThat(hasMobility).as("mobility reason").isEqualTo(mobilityReason);
        assertThat(hasHeavy).as("heavy caution").isEqualTo(heavyCaution);
        assertThat(hasMobility && hasHeavy).isFalse();
    }

    @Test
    void sometimesWeightBetweenOnePointNineAndTwoPointThreeStillSatisfiesPreference() {
        LaptopOffer offer = TestSupport.offer(1).cpu("125U").ram(16).storage(512)
                .weight(2.1).screen(16).build();
        Pick pick = onlyPick(documentNeeds(Carry.SOMETIMES), offer);
        assertThat(pick.reasons()).extracting(Note::code).doesNotContain("MOBILITY_OK");
        assertThat(pick.cautions()).extracting(Note::code)
                .contains("WEIGHT_HEAVY")
                .doesNotContain("CARRY_WEIGHT");
        assertThat(pick.reasons()).extracting(Note::text)
                .noneMatch(text -> text.contains("부담이 적어요"));

        LaptopOffer edge = TestSupport.offer(1).cpu("125U").ram(16).storage(512)
                .weight(2.3).screen(16).build();
        Pick edgePick = onlyPick(documentNeeds(Carry.SOMETIMES), edge);
        assertThat(edgePick.cautions()).extracting(Note::code).doesNotContain("CARRY_WEIGHT");
        assertThat(edgePick.cautions()).extracting(Note::code).contains("WEIGHT_HEAVY");
    }

    @Test
    void homeNeverGetsMobilityReasonOrHeavyCaution() {
        BuyerNeeds needs = documentNeeds(Carry.HOME);
        for (double weight : List.of(1.2, 2.0, 2.9)) {
            LaptopOffer offer = TestSupport.offer(1).cpu("125U").ram(16).storage(512)
                    .weight(weight).screen(16).build();
            Pick pick = onlyPick(needs, offer);
            assertThat(pick.reasons()).extracting(Note::code).doesNotContain("MOBILITY_OK");
            assertThat(pick.cautions()).extracting(Note::code).doesNotContain("WEIGHT_HEAVY");
        }
    }

    @Test
    void snapdragonIsOnePreferenceMismatchRegardlessOfPurpose() {
        BuyerNeeds needs = documentNeeds(Carry.HOME);
        LaptopOffer snap = TestSupport.offer(1).cpuManufacturer("퀄컴").cpu("Snapdragon X")
                .gpu("Adreno").ram(16).os("Windows 11 Home").build();
        LaptopOffer normal = TestSupport.offer(2).cpu("125U").ram(16)
                .os("Windows 11 Home").build();

        Assessor.Profile snapProfile = Assessor.profile(snap);
        Assessor.Profile normalProfile = Assessor.profile(normal);
        List<Preferences.Item> snapItems = Preferences.items(needs, snap, snapProfile);
        List<Preferences.Item> normalItems = Preferences.items(needs, normal, normalProfile);
        assertThat(snapItems).filteredOn(i -> i.type() == Preferences.Type.SNAPDRAGON)
                .singleElement().extracting(Preferences.Item::satisfied).isEqualTo(false);
        assertThat(normalItems).filteredOn(i -> i.type() == Preferences.Type.SNAPDRAGON)
                .singleElement().extracting(Preferences.Item::satisfied).isEqualTo(true);
        assertThat(Preferences.mismatches(snapItems)).isEqualTo(1);
        assertThat(Preferences.mismatches(normalItems)).isZero();
    }

    @Test
    void snapdragonIsNotFirstChoiceWhenNonSnapdragonIsAvailable() {
        BuyerNeeds needs = documentNeeds(Carry.HOME);
        LaptopOffer snapCheap = TestSupport.offer(1).price(900_000).cpuManufacturer("퀄컴")
                .cpu("Snapdragon X").gpu("Adreno").ram(16).os("Windows 11 Home").build();
        LaptopOffer normalExpensive = TestSupport.offer(2).price(1_000_000).cpu("125U").ram(16)
                .os("Windows 11 Home").build();
        Recommendation recommendation = engine.recommend(
                needs, List.of(snapCheap, normalExpensive), TestSupport.NOW);
        assertThat(recommendation.economical()).isPresent();
        assertThat(recommendation.economical().get().offer().id()).isEqualTo(2L);
        assertThat(recommendation.excluded()).isEmpty();
    }

    @Test
    void snapdragonStillRecommendedWithCautionWhenItIsTheOnlyCandidate() {
        BuyerNeeds needs = documentNeeds(Carry.HOME);
        LaptopOffer snap = TestSupport.offer(1).price(900_000).cpuManufacturer("퀄컴")
                .cpu("Snapdragon X").gpu("Adreno").ram(16).os("Windows 11 Home").build();
        Recommendation recommendation = engine.recommend(needs, List.of(snap), TestSupport.NOW);
        assertThat(recommendation.economical()).isPresent();
        assertThat(recommendation.economical().get().offer().id()).isEqualTo(1L);
        assertThat(recommendation.economical().get().cautions()).extracting(Note::text)
                .contains("일부 보안 프로그램·프린터·게임이 동작하지 않을 수 있어 "
                        + "쓰는 프로그램을 먼저 확인하세요.");
    }

    @Test
    void snapdragonIsBlockedAsAlternativeWhenBaseIsNotSnapdragon() {
        BuyerNeeds needs = documentNeeds(Carry.HOME);
        LaptopOffer base = TestSupport.offer(1).price(1_000_000).cpu("125U").ram(16)
                .os("freedos").build();
        LaptopOffer snapWithWindows = TestSupport.offer(2).price(1_200_000).cpuManufacturer("퀄컴")
                .cpu("Snapdragon X").gpu("Adreno").ram(16).os("Windows 11 Home").build();
        Recommendation recommendation = engine.recommend(
                needs, List.of(base, snapWithWindows), TestSupport.NOW);
        assertThat(recommendation.economical().orElseThrow().offer().id()).isEqualTo(1L);
        assertThat(recommendation.alternative()).isEmpty();
    }

    @Test
    void cheaperTradeoffNeverProposesUnrepresentableSnapdragonWaiver() {
        BuyerNeeds needs = documentNeeds(Carry.HOME);
        LaptopOffer normal = TestSupport.offer(1).price(1_200_000).cpu("125U").ram(16)
                .storage(512).os("Windows 11 Home").build();
        LaptopOffer snapCheap = TestSupport.offer(2).price(1_000_000).cpuManufacturer("퀄컴")
                .cpu("Snapdragon X").gpu("Adreno").ram(16).storage(512).os("Windows 11 Home").build();

        Recommendation recommendation = engine.recommend(
                needs, List.of(normal, snapCheap), TestSupport.NOW);
        assertThat(recommendation.economical().orElseThrow().offer().id()).isEqualTo(1L);
        assertThat(recommendation.cheaperTradeoff()).isEmpty();
    }

    @Test
    void arcB370AndB390IntegratedGpusAreNotTreatedAsExternalGpu() {
        BuyerNeeds heavy = new BuyerNeeds(2_000_000, Purpose.HEAVY_GAME, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        for (String gpu : List.of("Arc B390", "Intel Arc B370")) {
            String cpu = gpu.contains("B390") ? "358H" : "338H";
            LaptopOffer lowTgp = TestSupport.offer(1).cpu(cpu).gpu(gpu).tgp(30).ram(16).build();
            assertThat(Assessor.profile(lowTgp).externalGpu())
                    .as(gpu + " is an integrated GPU")
                    .isFalse();
            assertThat(engine.assess(lowTgp).fits().get(Purpose.HEAVY_GAME))
                    .isEqualTo(engine.assess(TestSupport.offer(2).cpu(cpu).gpu(gpu).tgp(90).ram(16).build())
                            .fits().get(Purpose.HEAVY_GAME));

            LaptopOffer unknownTgp = TestSupport.offer(1).cpu(cpu).gpu(gpu).tgp(null).ram(16).build();
            PurchaseCheck check = engine.check(heavy, unknownTgp, List.of(), TestSupport.NOW);
            assertThat(check.unknowns()).extracting(Note::code).doesNotContain("TGP_UNKNOWN");
        }
    }
}
