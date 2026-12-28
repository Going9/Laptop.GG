package going9.laptopgg.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class MatchRankingTest {
    private final RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());

    private static BuyerNeeds document(int budget, Carry carry) {
        return TestSupport.needs(budget, Purpose.DOCUMENT, carry);
    }

    private static Candidate candidate(
            long id,
            long cost,
            double score,
            TestSupport.OfferBuilder builder,
            double gpu,
            double display,
            double battery
    ) {
        LaptopOffer offer = builder.price((int) cost).build();
        Assessor.Profile profile = Assessor.profile(offer);
        double[] features = new double[13];
        Arrays.fill(features, 0.5);
        features[MatchScore.DISPLAY] = display;
        features[MatchScore.BATTERY] = battery;
        MatchScore matchScore = new MatchScore(score, features, new double[13], gpu, 0.5);
        return new Candidate(offer, profile, cost, false, Fit.SUFFICIENT, List.of(), 0, matchScore);
    }

    @Test
    void lighterLaptopWithGoodScreenBeatsCheaperHeavyOneForDailyDocument() {
        BuyerNeeds needs = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.DAILY,
                EnumSet.of(OsChoice.WINDOWS_PREINSTALLED), false, Priority.BALANCED, false,
                Conditions.none(), Conditions.none());
        LaptopOffer cheapHeavy = TestSupport.offer(1).price(900_000).cpu("120U").ram(16)
                .storage(512).weight(1.9).screen(15).brightness(300).resolution("1920x1080")
                .gamut("sRGB 62.5%").os("Windows 11 Home").build();
        LaptopOffer lightGood = TestSupport.offer(2).price(1_500_000).cpu("120U").ram(16)
                .storage(512).weight(1.2).screen(14).brightness(500).resolution("2880x1800")
                .gamut("DCI-P3 100%").os("Windows 11 Home").build();

        Recommendation recommendation = engine.recommend(
                needs, List.of(cheapHeavy, lightGood), TestSupport.NOW);

        assertThat(recommendation.best()).isPresent();
        Pick best = recommendation.best().get();
        assertThat(best.offer().id()).isEqualTo(2L);
        assertThat(best.reasons()).extracting(Note::text)
                .contains("1.2kg이라 매일 들고 다니기 가벼워요.",
                        "화면이 밝고 또렷해요(500니트, 2880×1800).");
    }

    @Test
    void strongExternalGraphicsBeatsWeakOneForVideoEdit() {
        BuyerNeeds needs = new BuyerNeeds(2_500_000, Purpose.VIDEO_EDIT, Set.of(), Carry.HOME,
                EnumSet.of(OsChoice.WINDOWS_PREINSTALLED), false, Priority.BALANCED, false,
                Conditions.none(), Conditions.none());
        LaptopOffer weak = TestSupport.offer(1).price(1_200_000).cpu("255H").gpu("RTX 3050")
                .tgp(90).ram(32).storage(1024).weight(1.7).screen(15).brightness(400)
                .resolution("1920x1200").os("Windows 11 Home").build();
        LaptopOffer strong = TestSupport.offer(2).price(1_800_000).cpu("255H").gpu("RTX 5060")
                .tgp(115).ram(32).storage(1024).weight(1.7).screen(15).brightness(400)
                .resolution("1920x1200").os("Windows 11 Home").build();

        Recommendation recommendation = engine.recommend(needs, List.of(weak, strong), TestSupport.NOW);

        assertThat(recommendation.best()).isPresent();
        assertThat(recommendation.best().get().offer().id()).isEqualTo(2L);
    }

    @Test
    void preferredMismatchLowersTheMatchScore() {
        BuyerNeeds satisfied = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false, Conditions.none(),
                TestSupport.conditions(1.4, null, null, null, null, null));
        BuyerNeeds violated = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false, Conditions.none(),
                TestSupport.conditions(1.2, null, null, null, null, null));
        LaptopOffer offer = TestSupport.offer(1).cpu("125U").ram(16).storage(512)
                .weight(1.4).build();

        double satisfiedScore = Evaluator.toCandidate(
                satisfied, offer, Assessor.profile(offer), EnginePolicy.defaults(), false)
                .matchScore().score();
        double violatedScore = Evaluator.toCandidate(
                violated, offer, Assessor.profile(offer), EnginePolicy.defaults(), false)
                .matchScore().score();

        assertThat(violatedScore).isLessThan(satisfiedScore);
        assertThat(satisfiedScore - violatedScore).isEqualTo(
                14.0 * ((1.4 - 1.2) / (1.2 * 0.3)),
                org.assertj.core.data.Offset.offset(1e-9));
    }

    @Test
    void cheaperAlternativeQualifiesAtEightyEightPercentAndFourteenPointBoundary() {
        BuyerNeeds needs = document(2_000_000, Carry.HOME);
        Candidate best = candidate(1, 1_000_000, 80.0,
                TestSupport.offer(1).cpu("125U").weight(1.4), 100, 0.5, 0.5);
        Candidate exact = candidate(2, 880_000, 66.0,
                TestSupport.offer(2).cpu("125U").weight(1.4), 100, 0.5, 0.5);
        Candidate tooExpensive = candidate(3, 880_001, 66.0,
                TestSupport.offer(3).cpu("125U").weight(1.4), 100, 0.5, 0.5);
        Candidate tooLow = candidate(4, 880_000, 65.9,
                TestSupport.offer(4).cpu("125U").weight(1.4), 100, 0.5, 0.5);

        assertThat(Evaluator.alternativeKind(needs, best, exact)).isEqualTo(BenefitKind.CHEAPER);
        Evaluator.Alternative picked = Evaluator.findAlternative(
                needs, best, List.of(best, exact, tooExpensive, tooLow)).orElseThrow();
        assertThat(picked.candidate().offer().id()).isEqualTo(2L);
        assertThat(picked.kind()).isEqualTo(BenefitKind.CHEAPER);

        assertThat(Evaluator.alternativeKind(needs, best, tooExpensive)).isNull();
        assertThat(Evaluator.alternativeKind(needs, best, tooLow)).isNull();
        assertThat(Evaluator.findAlternative(needs, best, List.of(best, tooExpensive))).isEmpty();
        assertThat(Evaluator.findAlternative(needs, best, List.of(best, tooLow))).isEmpty();
    }

    @Test
    void dailyCarryDropsHeavyAlternativeThatIsHeavierThanBest() {
        BuyerNeeds daily = document(2_000_000, Carry.DAILY);
        Candidate best = candidate(1, 1_000_000, 80.0,
                TestSupport.offer(1).cpu("125U").ram(16).weight(1.6), 100, 0.5, 0.5);
        Candidate heavy = candidate(2, 1_050_000, 75.0,
                TestSupport.offer(2).cpu("125U").ram(32).weight(2.0), 100, 0.5, 0.5);
        Candidate justBelow = candidate(3, 1_050_000, 75.0,
                TestSupport.offer(3).cpu("125U").ram(32).weight(1.99), 100, 0.5, 0.5);

        assertThat(Evaluator.findAlternative(daily, best, List.of(best, heavy))).isEmpty();
        Evaluator.Alternative allowed = Evaluator.findAlternative(
                daily, best, List.of(best, justBelow)).orElseThrow();
        assertThat(allowed.candidate().offer().id()).isEqualTo(3L);
        assertThat(allowed.kind()).isEqualTo(BenefitKind.RAM);
    }

    @Test
    void snapdragonAlternativeIsDroppedWhenBestIsNotSnapdragon() {
        BuyerNeeds needs = document(2_000_000, Carry.HOME);
        Candidate best = candidate(1, 1_000_000, 80.0,
                TestSupport.offer(1).cpu("125U").ram(16).gpu("Intel Graphics"), 100, 0.5, 0.5);
        Candidate snapdragon = candidate(2, 1_050_000, 75.0,
                TestSupport.offer(2).cpuManufacturer("퀄컴").cpu("Snapdragon X").gpu("Adreno")
                        .ram(32), 100, 0.5, 0.5);

        assertThat(Evaluator.findAlternative(needs, best, List.of(best, snapdragon))).isEmpty();

        Candidate snapBest = candidate(3, 1_000_000, 80.0,
                TestSupport.offer(3).cpuManufacturer("퀄컴").cpu("Snapdragon X").gpu("Adreno")
                        .ram(16), 100, 0.5, 0.5);
        Evaluator.Alternative allowed = Evaluator.findAlternative(
                needs, snapBest, List.of(snapBest, snapdragon)).orElseThrow();
        assertThat(allowed.candidate().offer().id()).isEqualTo(2L);
        assertThat(allowed.kind()).isEqualTo(BenefitKind.RAM);
    }

    @Test
    void missingBrightnessResolutionBatteryAndTgpStillProduceAFiniteScore() {
        BuyerNeeds needs = document(2_000_000, Carry.HOME);
        LaptopOffer bare = TestSupport.offer(1).cpu("255H").gpu("RTX 5060").tgp(null)
                .ram(16).storage(512).weight(1.5).brightness(null).resolution(null)
                .battery(null).os("Windows 11 Home").build();

        Candidate scored = Evaluator.toCandidate(
                needs, bare, Assessor.profile(bare), EnginePolicy.defaults(), false);
        assertThat(Double.isFinite(scored.matchScore().score())).isTrue();
        assertThat(scored.matchScore().score()).isBetween(0.0, 100.0);
        assertThat(engine.recommend(needs, List.of(bare), TestSupport.NOW).best()).isPresent();
    }

    @Test
    void alternativeKindCoversEveryTrait() {
        BuyerNeeds home = document(2_000_000, Carry.HOME);
        BuyerNeeds sometimes = document(2_000_000, Carry.SOMETIMES);
        BuyerNeeds game = new BuyerNeeds(2_000_000, Purpose.LIGHT_GAME, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false,
                Conditions.none(), Conditions.none());
        Candidate base = candidate(1, 1_000_000, 80.0,
                TestSupport.offer(1).cpu("255H").ram(16).gpu("RTX 5060").tgp(100)
                        .weight(1.6).screen(14).battery(60.0), 100, 0.5, 0.5);

        Candidate lighter = candidate(2, 1_000_000, 80.0,
                TestSupport.offer(2).cpu("255H").ram(16).gpu("RTX 5060").tgp(100)
                        .weight(1.3).screen(14).battery(60.0), 100, 0.5, 0.5);
        assertThat(Evaluator.alternativeKind(sometimes, base, lighter)).isEqualTo(BenefitKind.LIGHTER);

        Candidate faster = candidate(3, 1_000_000, 80.0,
                TestSupport.offer(3).cpu("255H").ram(16).gpu("RTX 5070").tgp(115)
                        .weight(1.6).screen(14).battery(60.0), 120, 0.5, 0.5);
        assertThat(Evaluator.alternativeKind(game, base, faster)).isEqualTo(BenefitKind.FASTER);

        Candidate ram = candidate(4, 1_000_000, 80.0,
                TestSupport.offer(4).cpu("255H").ram(24).gpu("RTX 5060").tgp(100)
                        .weight(1.6).screen(14).battery(60.0), 100, 0.5, 0.5);
        assertThat(Evaluator.alternativeKind(home, base, ram)).isEqualTo(BenefitKind.RAM);

        Candidate battery = candidate(5, 1_000_000, 80.0,
                TestSupport.offer(5).cpu("255H").ram(16).gpu("RTX 5060").tgp(100)
                        .weight(1.6).screen(14).battery(75.0), 100, 0.5, 0.75);
        assertThat(Evaluator.alternativeKind(sometimes, base, battery)).isEqualTo(BenefitKind.BATTERY);

        Candidate bigger = candidate(6, 1_000_000, 80.0,
                TestSupport.offer(6).cpu("255H").ram(16).gpu("RTX 5060").tgp(100)
                        .weight(1.6).screen(16).battery(60.0), 100, 0.5, 0.5);
        assertThat(Evaluator.alternativeKind(home, base, bigger)).isEqualTo(BenefitKind.BIGGER_SCREEN);

        Candidate display = candidate(7, 1_000_000, 80.0,
                TestSupport.offer(7).cpu("255H").ram(16).gpu("RTX 5060").tgp(100)
                        .weight(1.6).screen(14).battery(60.0), 100, 0.75, 0.5);
        assertThat(Evaluator.alternativeKind(home, base, display)).isEqualTo(BenefitKind.BETTER_DISPLAY);
    }

    @Test
    void pickOrderBreaksTiesByCostThenFreshnessThenId() {
        Instant checked = TestSupport.NOW.minusSeconds(3600);
        Candidate cheap = candidate(1, 900_000, 80.0,
                TestSupport.offer(1).cpu("125U"), 100, 0.5, 0.5);
        Candidate newer = candidate(2, 1_000_000, 80.0,
                TestSupport.offer(2).cpu("125U").priceCheckedAt(checked), 100, 0.5, 0.5);
        Candidate older = candidate(3, 1_000_000, 80.0,
                TestSupport.offer(3).cpu("125U").priceCheckedAt(checked.minusSeconds(60)),
                100, 0.5, 0.5);
        Candidate lowId = candidate(4, 1_000_000, 80.0,
                TestSupport.offer(4).cpu("125U").priceCheckedAt(checked), 100, 0.5, 0.5);
        Candidate highId = candidate(5, 1_000_000, 80.0,
                TestSupport.offer(5).cpu("125U").priceCheckedAt(checked), 100, 0.5, 0.5);

        List<Candidate> sorted = new java.util.ArrayList<>(
                List.of(highId, older, lowId, newer, cheap));
        sorted.sort(Evaluator.PICK_ORDER);
        assertThat(sorted).extracting(c -> c.offer().id())
                .containsExactly(1L, 2L, 4L, 5L, 3L);
    }

    @Test
    void pickScoreIsRoundedToOneDecimalPlace() {
        BuyerNeeds needs = document(2_000_000, Carry.HOME);
        LaptopOffer offer = TestSupport.offer(1).cpu("125U").ram(16).storage(512).weight(1.4).build();
        Recommendation recommendation = engine.recommend(needs, List.of(offer), TestSupport.NOW);
        double raw = Evaluator.toCandidate(
                needs, offer, Assessor.profile(offer), EnginePolicy.defaults(), false)
                .matchScore().score();

        assertThat(recommendation.best().orElseThrow().score())
                .isEqualTo(Math.round(raw * 10.0) / 10.0);
        assertThat(Math.abs(recommendation.best().orElseThrow().score() - raw))
                .isLessThanOrEqualTo(0.05);
    }
}
