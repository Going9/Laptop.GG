package going9.laptopgg.recommendation;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

class ConditionListTest {
    private final RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());

    private record RequirementCase(
            Condition condition,
            Object desired,
            Supplier<TestSupport.OfferBuilder> satisfied,
            Supplier<TestSupport.OfferBuilder> violated,
            Supplier<TestSupport.OfferBuilder> unknown,
            String relaxedValue
    ) {
    }

    private static Supplier<TestSupport.OfferBuilder> offer() {
        return () -> TestSupport.offer(1);
    }

    private static List<RequirementCase> newConditionCases() {
        return List.of(
                new RequirementCase(Condition.CPU_TIER, 3,
                        () -> offer().get().cpu("125U"),
                        () -> offer().get().cpu("120U"),
                        () -> offer().get().cpu(null), "2"),
                new RequirementCase(Condition.GPU_TIER, 3,
                        () -> offer().get().gpu("RTX 4050"),
                        () -> offer().get().gpu("RTX 3050"),
                        () -> offer().get().gpu(null), "2"),
                new RequirementCase(Condition.RESOLUTION, 2560,
                        () -> offer().get().resolution("2880x1800"),
                        () -> offer().get().resolution("1920x1200"),
                        () -> offer().get().resolution(null), "1920"),
                new RequirementCase(Condition.BRIGHTNESS, 400,
                        () -> offer().get().brightness(500),
                        () -> offer().get().brightness(300),
                        () -> offer().get().brightness(null), "300"),
                new RequirementCase(Condition.REFRESH_RATE, 120,
                        () -> offer().get().refreshRate(144),
                        () -> offer().get().refreshRate(60),
                        () -> offer().get().refreshRate(null), "60"),
                new RequirementCase(Condition.COLOR, 95,
                        () -> offer().get().gamut("sRGB 100%"),
                        () -> offer().get().gamut("sRGB 90%"),
                        () -> offer().get().gamut(null), "90"),
                new RequirementCase(Condition.BATTERY, 65,
                        () -> offer().get().battery(70.0),
                        () -> offer().get().battery(59.0),
                        () -> offer().get().battery(null), "59"),
                new RequirementCase(Condition.USB_C, true,
                        () -> offer().get().usbC(true),
                        () -> offer().get().usbC(false),
                        () -> offer().get().usbC(null), "false"),
                new RequirementCase(Condition.BRAND_INCLUDE, Set.of(Manufacturer.SAMSUNG),
                        () -> offer().get().manufacturer(Manufacturer.SAMSUNG),
                        () -> offer().get().manufacturer(Manufacturer.LG),
                        () -> offer().get().manufacturer(null), "LG,SAMSUNG"),
                new RequirementCase(Condition.BRAND_EXCLUDE, Set.of(Manufacturer.LG),
                        () -> offer().get().manufacturer(Manufacturer.SAMSUNG),
                        () -> offer().get().manufacturer(Manufacturer.LG),
                        () -> offer().get().manufacturer(null), ""),
                new RequirementCase(Condition.AS_TIER, 2,
                        () -> offer().get().manufacturer(Manufacturer.APPLE),
                        () -> offer().get().manufacturer(Manufacturer.ASUS),
                        () -> offer().get().manufacturer(null), "3"));
    }

    private static BuyerNeeds needs(
            Conditions required,
            Conditions preferred,
            Conditions categoryPreferred,
            AsWeight asWeight
    ) {
        return new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false,
                required, preferred, categoryPreferred, asWeight);
    }

    private static BuyerNeeds required(Condition condition, Object desired) {
        return needs(Conditions.of(condition, desired), Conditions.none(), Conditions.none(), AsWeight.LOW);
    }

    @Test
    void conditionKeysDirectionsAndUnitsMatchTheTemplateContract() {
        assertThat(java.util.Arrays.stream(Condition.values()).map(Condition::key))
                .containsExactlyInAnyOrder(
                        "weight", "ram", "ramUpgrade", "storage", "screenMin", "screenMax",
                        "cpuTier", "gpuTier", "resolution", "brightness", "refreshRate", "color",
                        "battery", "usbC", "brandInclude", "brandExclude", "asTier");
        assertThat(Condition.WEIGHT.direction()).isEqualTo(Condition.Direction.MAX);
        assertThat(Condition.WEIGHT.unit()).isEqualTo("kg");
        assertThat(Condition.RAM.direction()).isEqualTo(Condition.Direction.MIN);
        assertThat(Condition.RAM.unit()).isEqualTo("GB");
        assertThat(Condition.RAM_UPGRADE.direction()).isEqualTo(Condition.Direction.EQUALS);
        assertThat(Condition.SCREEN_MIN.direction()).isEqualTo(Condition.Direction.MIN);
        assertThat(Condition.SCREEN_MAX.direction()).isEqualTo(Condition.Direction.MAX);
        assertThat(Condition.USB_C.direction()).isEqualTo(Condition.Direction.EQUALS);
        assertThat(Condition.BRAND_INCLUDE.direction()).isEqualTo(Condition.Direction.INCLUDE);
        assertThat(Condition.BRAND_EXCLUDE.direction()).isEqualTo(Condition.Direction.EXCLUDE);
        assertThat(Condition.AS_TIER.direction()).isEqualTo(Condition.Direction.MAX);
        assertThat(Condition.fromKey("resolution")).contains(Condition.RESOLUTION);
        assertThat(Condition.fromKey("carry")).isEmpty();
    }

    @Test
    void readsNewConditionValuesIncludingColorP3AndNtscCriteria() {
        LaptopOffer full = TestSupport.offer(1)
                .cpu("255H").gpu("RTX 5060").resolution("2880x1800")
                .brightness(500).refreshRate(120).gamut("sRGB 95%, DCI-P3 100%")
                .battery(65.0).usbC(true).manufacturer(Manufacturer.SAMSUNG).build();
        assertThat(Condition.CPU_TIER.valueOf(full)).isEqualTo(4);
        assertThat(Condition.GPU_TIER.valueOf(full)).isEqualTo(4);
        assertThat(Condition.RESOLUTION.valueOf(full)).isEqualTo(2880);
        assertThat(Condition.BRIGHTNESS.valueOf(full)).isEqualTo(500);
        assertThat(Condition.REFRESH_RATE.valueOf(full)).isEqualTo(120);
        assertThat(((Number) Condition.COLOR.valueOf(full)).doubleValue()).isEqualTo(100.0, offset(1e-9));
        assertThat(Condition.BATTERY.valueOf(full)).isEqualTo(65.0);
        assertThat(Condition.USB_C.valueOf(full)).isEqualTo(true);
        assertThat(Condition.BRAND_INCLUDE.valueOf(full)).isEqualTo(Manufacturer.SAMSUNG);
        assertThat(Condition.AS_TIER.valueOf(full)).isEqualTo(1);

        LaptopOffer p3 = TestSupport.offer(2).gamut("DCI-P3 90%").build();
        assertThat(((Number) Condition.COLOR.valueOf(p3)).doubleValue()).isEqualTo(95.0, offset(1e-9));
        LaptopOffer ntsc = TestSupport.offer(3).gamut("NTSC 72%").build();
        assertThat(((Number) Condition.COLOR.valueOf(ntsc)).doubleValue()).isEqualTo(100.0, offset(1e-9));
        LaptopOffer lowNtsc = TestSupport.offer(4).gamut("NTSC 45%").build();
        assertThat(((Number) Condition.COLOR.valueOf(lowNtsc)).doubleValue()).isEqualTo(62.5, offset(1e-9));

        LaptopOffer bare = TestSupport.offer(5).cpu(null).gpu(null).resolution("bad")
                .brightness(null).refreshRate(null).gamut(null).battery(null).usbC(null)
                .manufacturer(null).build();
        for (Condition condition : List.of(Condition.CPU_TIER, Condition.GPU_TIER,
                Condition.RESOLUTION, Condition.BRIGHTNESS, Condition.REFRESH_RATE, Condition.COLOR,
                Condition.BATTERY, Condition.USB_C, Condition.BRAND_INCLUDE, Condition.BRAND_EXCLUDE,
                Condition.AS_TIER)) {
            assertThat(condition.valueOf(bare)).as(condition.key()).isNull();
        }
    }

    @Test
    void everyNewConditionWorksAsMustAndExcludesUnknownProducts() {
        for (RequirementCase item : newConditionCases()) {
            String name = item.condition().key();
            Recommendation satisfied = engine.recommend(
                    required(item.condition(), item.desired()),
                    List.of(item.satisfied().get().build()), TestSupport.NOW);
            assertThat(satisfied.best()).as(name + " satisfied").isPresent();

            Recommendation violated = engine.recommend(
                    required(item.condition(), item.desired()),
                    List.of(item.violated().get().build()), TestSupport.NOW);
            assertThat(violated.best()).as(name + " violated").isEmpty();
            assertThat(violated.excluded()).as(name + " violated").containsEntry(Exclusion.REQUIRED_VIOLATED, 1);

            Recommendation unknown = engine.recommend(
                    required(item.condition(), item.desired()),
                    List.of(item.unknown().get().build()), TestSupport.NOW);
            assertThat(unknown.best()).as(name + " unknown").isEmpty();
            assertThat(unknown.excluded()).as(name + " unknown").containsEntry(Exclusion.REQUIRED_UNKNOWN, 1);
        }
    }

    @Test
    void everyNewConditionWorksAsWantAndOnlyUserWarningsAreShown() {
        for (RequirementCase item : newConditionCases()) {
            String name = item.condition().key();
            LaptopOffer offer = item.violated().get().build();
            BuyerNeeds userNeeds = needs(Conditions.none(),
                    Conditions.of(item.condition(), item.desired()), Conditions.none(), AsWeight.LOW);
            Recommendation user = engine.recommend(userNeeds, List.of(offer), TestSupport.NOW);
            assertThat(user.best()).as(name + " user best").isPresent();
            List<Note> userWarnings = user.best().get().cautions().stream()
                    .filter(note -> note.code().startsWith("PREFERRED_"))
                    .toList();
            assertThat(userWarnings).as(name + " user warning").hasSize(1);
            assertThat(userWarnings.get(0).text()).as(name + " warning text")
                    .doesNotContain("티어", "등급", "단계", "선호 기준");

            BuyerNeeds categoryNeeds = needs(Conditions.none(), Conditions.none(),
                    Conditions.of(item.condition(), item.desired()), AsWeight.LOW);
            Recommendation category = engine.recommend(categoryNeeds, List.of(offer), TestSupport.NOW);
            assertThat(category.best()).as(name + " category best").isPresent();
            assertThat(category.best().get().cautions()).as(name + " category warning")
                    .noneMatch(note -> note.code().startsWith("PREFERRED_"));
        }
    }

    @Test
    void userAndCategoryWantWeightsAndMissingDegreeUseTheSpecifiedNumbers() {
        BuyerNeeds baseNeeds = needs(Conditions.none(), Conditions.none(), Conditions.none(), AsWeight.LOW);
        LaptopOffer heavy = TestSupport.offer(1).weight(1.4).build();
        double base = score(baseNeeds, heavy);
        double missingWeight = (1.4 - 1.2) / (1.2 * 0.3);
        double userWeightPenalty = base - score(needs(Conditions.none(),
                Conditions.of(Condition.WEIGHT, 1.2), Conditions.none(), AsWeight.LOW), heavy);
        double categoryWeightPenalty = base - score(needs(Conditions.none(), Conditions.none(),
                Conditions.of(Condition.WEIGHT, 1.2), AsWeight.LOW), heavy);
        assertThat(userWeightPenalty).isEqualTo(14.0 * missingWeight, offset(1e-9));
        assertThat(categoryWeightPenalty).isEqualTo(2.0 * missingWeight, offset(1e-9));
        assertThat(userWeightPenalty).isEqualTo(7.0 * categoryWeightPenalty, offset(1e-9));

        LaptopOffer asus = TestSupport.offer(2).manufacturer(Manufacturer.ASUS).build();
        double asusBase = score(baseNeeds, asus);
        double missingOneGrade = 0.6;
        assertThat(asusBase - score(needs(Conditions.none(), Conditions.none(),
                Conditions.of(Condition.AS_TIER, 2), AsWeight.HIGH), asus))
                .isEqualTo(13.0 * missingOneGrade, offset(1e-9));
        assertThat(asusBase - score(needs(Conditions.none(), Conditions.none(),
                Conditions.of(Condition.AS_TIER, 2), AsWeight.NORMAL), asus))
                .isEqualTo(3.0 * missingOneGrade, offset(1e-9));
        assertThat(asusBase - score(needs(Conditions.none(), Conditions.none(),
                Conditions.of(Condition.AS_TIER, 2), AsWeight.LOW), asus))
                .isEqualTo(0.0, offset(1e-9));
        assertThat(asusBase - score(needs(Conditions.none(),
                Conditions.of(Condition.AS_TIER, 2), Conditions.none(), AsWeight.LOW), asus))
                .isEqualTo(20.0 * missingOneGrade, offset(1e-9));

        assertThat(PreferenceScore.missing(Condition.RAM, 16, 12)).isEqualTo(0.5, offset(1e-9));
        assertThat(PreferenceScore.missing(Condition.RAM, 16, 4)).isEqualTo(1.0, offset(1e-9));
        assertThat(PreferenceScore.missing(Condition.WEIGHT, 1.4, 1.61)).isEqualTo(0.5, offset(1e-9));
        assertThat(PreferenceScore.missing(Condition.WEIGHT, 1.4, 2.0)).isEqualTo(1.0, offset(1e-9));
        assertThat(PreferenceScore.missing(Condition.CPU_TIER, 4, 3)).isEqualTo(0.6, offset(1e-9));
        assertThat(PreferenceScore.missing(Condition.CPU_TIER, 4, 2)).isEqualTo(1.0, offset(1e-9));
        assertThat(PreferenceScore.missing(Condition.AS_TIER, 2, 3)).isEqualTo(0.6, offset(1e-9));
        assertThat(PreferenceScore.missing(Condition.AS_TIER, 1, 3)).isEqualTo(1.0, offset(1e-9));
        assertThat(PreferenceScore.missing(Condition.RAM_UPGRADE, true, false)).isEqualTo(1.0, offset(1e-9));
        assertThat(PreferenceScore.missing(Condition.BRAND_INCLUDE, Set.of(Manufacturer.SAMSUNG),
                Manufacturer.LG)).isEqualTo(1.0, offset(1e-9));
        assertThat(PreferenceScore.missing(Condition.BATTERY, 65, null)).isEqualTo(0.5, offset(1e-9));
        assertThat(PreferenceScore.missing(Condition.BATTERY, 65, 65.0)).isEqualTo(0.0, offset(1e-9));
    }

    @Test
    void newPreferenceWarningsUseVisitorCopyWithConcreteValuesAndNoForbiddenWords() {
        Recommendation battery = engine.recommend(
                needs(Conditions.none(), Conditions.of(Condition.BATTERY, 65), Conditions.none(), AsWeight.LOW),
                List.of(TestSupport.offer(1).battery(59.0).build()), TestSupport.NOW);
        assertThat(battery.best().orElseThrow().cautions())
                .extracting(Note::text)
                .contains("배터리가 59Wh라 원하는 65Wh보다 적어요.");

        Recommendation as = engine.recommend(
                needs(Conditions.none(), Conditions.of(Condition.AS_TIER, 2), Conditions.none(), AsWeight.NORMAL),
                List.of(TestSupport.offer(1).manufacturer(Manufacturer.ASUS).build()), TestSupport.NOW);
        assertThat(as.best().orElseThrow().cautions())
                .extracting(Note::text)
                .contains("AS가 편한 제조사가 아니에요.");
        assertThat(as.best().orElseThrow().cautions())
                .extracting(Note::text)
                .allMatch(text -> !text.contains("티어") && !text.contains("등급"));

        Recommendation ram = engine.recommend(
                needs(Conditions.none(), Conditions.of(Condition.RAM, 32), Conditions.none(), AsWeight.LOW),
                List.of(TestSupport.offer(1).ram(16).build()), TestSupport.NOW);
        assertThat(ram.best().orElseThrow().cautions())
                .extracting(Note::text)
                .contains("RAM이 16GB라 원하는 32GB보다 적어요.");

        Recommendation cpu = engine.recommend(
                needs(Conditions.none(), Conditions.of(Condition.CPU_TIER, 3), Conditions.none(), AsWeight.LOW),
                List.of(TestSupport.offer(1).cpu("120U").build()), TestSupport.NOW);
        assertThat(cpu.best().orElseThrow().cautions())
                .extracting(Note::text)
                .contains("CPU가 원하는 성능보다 느려요.");

        Recommendation gpu = engine.recommend(
                needs(Conditions.none(), Conditions.of(Condition.GPU_TIER, 3), Conditions.none(), AsWeight.LOW),
                List.of(TestSupport.offer(1).gpu("RTX 3050").build()), TestSupport.NOW);
        assertThat(gpu.best().orElseThrow().cautions())
                .extracting(Note::text)
                .contains("그래픽이 원하는 성능보다 낮아요.");

        Recommendation categoryOnly = engine.recommend(
                needs(Conditions.none(), Conditions.none(),
                        Conditions.of(Condition.BATTERY, 65), AsWeight.HIGH),
                List.of(TestSupport.offer(1).battery(59.0).build()), TestSupport.NOW);
        assertThat(categoryOnly.best().orElseThrow().cautions())
                .noneMatch(note -> note.code().equals("PREFERRED_BATTERY"));
    }

    @Test
    void everyNewConditionProducesAConditionRelaxation() {
        for (RequirementCase item : newConditionCases()) {
            String name = item.condition().key();
            Recommendation recommendation = engine.recommend(
                    required(item.condition(), item.desired()),
                    List.of(item.violated().get().build()), TestSupport.NOW);
            assertThat(recommendation.best()).as(name).isEmpty();
            Relaxation relaxation = recommendation.relaxations().stream()
                    .filter(itemRelaxation -> itemRelaxation.kind() == Relaxation.Kind.CONDITION
                            && itemRelaxation.condition() == item.condition())
                    .findFirst().orElseThrow(() -> new AssertionError("missing relaxation for " + name));
            assertThat(relaxation.value()).as(name + " new value").isEqualTo(item.relaxedValue());
            assertThat(relaxation.exampleLaptopId()).as(name + " example").isEqualTo(1L);
            assertThat(relaxation.exampleTotalCostWon()).as(name + " cost").isEqualTo(1_000_000L);
        }
    }

    @Test
    void conditionRelaxationsSortByRelativeChangeAndStayWithinThreeSuggestions() {
        BuyerNeeds needs = needs(
                Conditions.builder()
                        .put(Condition.WEIGHT, 1.5)
                        .put(Condition.RAM, 32)
                        .put(Condition.STORAGE, 1024)
                        .put(Condition.BRIGHTNESS, 1000)
                        .build(),
                Conditions.none(), Conditions.none(), AsWeight.LOW);
        LaptopOffer heavier = TestSupport.offer(1).weight(1.8).ram(32).storage(1024).brightness(1000).build();
        LaptopOffer lessRam = TestSupport.offer(2).weight(1.5).ram(16).storage(1024).brightness(1000).build();
        LaptopOffer lessStorage = TestSupport.offer(3).weight(1.5).ram(32).storage(512).brightness(1000).build();
        LaptopOffer dimmer = TestSupport.offer(4).weight(1.5).ram(32).storage(1024).brightness(900).build();

        Recommendation recommendation = engine.recommend(
                needs, List.of(heavier, lessRam, lessStorage, dimmer), TestSupport.NOW);

        assertThat(recommendation.relaxations()).hasSize(3);
        assertThat(recommendation.relaxations().stream()
                .filter(item -> item.kind() == Relaxation.Kind.CONDITION)
                .map(Relaxation::condition).toList())
                .containsExactly(Condition.BRIGHTNESS, Condition.WEIGHT, Condition.RAM);
    }

    @Test
    void serviceAlternativeIsChosenAfterCheaperAndOnlyWhenAsMatters() {
        BuyerNeeds high = needs(Conditions.none(), Conditions.none(), Conditions.none(), AsWeight.HIGH);
        LaptopOffer grade3 = TestSupport.offer(1).manufacturer(Manufacturer.ASUS).build();
        LaptopOffer grade2 = TestSupport.offer(2).manufacturer(Manufacturer.APPLE).build();
        Recommendation service = engine.recommend(high, List.of(grade3, grade2), TestSupport.NOW);
        assertThat(service.best().orElseThrow().offer().id()).isEqualTo(1L);
        assertThat(service.alternativeBenefit()).contains(BenefitKind.SERVICE);
        assertThat(service.alternative().orElseThrow().offer().id()).isEqualTo(2L);

        Recommendation normal = engine.recommend(
                needs(Conditions.none(), Conditions.none(), Conditions.none(), AsWeight.NORMAL),
                List.of(grade3, grade2), TestSupport.NOW);
        assertThat(normal.alternativeBenefit()).contains(BenefitKind.SERVICE);

        Recommendation low = engine.recommend(
                needs(Conditions.none(), Conditions.none(), Conditions.none(), AsWeight.LOW),
                List.of(grade3, grade2), TestSupport.NOW);
        assertThat(low.alternativeBenefit()).isNotEqualTo(java.util.Optional.of(BenefitKind.SERVICE));

        LaptopOffer alsoGrade3 = TestSupport.offer(3).manufacturer(Manufacturer.LENOVO).build();
        Recommendation noService = engine.recommend(high, List.of(grade3, alsoGrade3), TestSupport.NOW);
        assertThat(noService.alternativeBenefit()).isNotEqualTo(java.util.Optional.of(BenefitKind.SERVICE));
    }

    @Test
    void highAsWeightPrefersServiceCandidateOverCheaperWhileNormalKeepsCheaperFirst() {
        BuyerNeeds high = needs(Conditions.none(), Conditions.none(), Conditions.none(), AsWeight.HIGH);
        BuyerNeeds normal = needs(Conditions.none(), Conditions.none(), Conditions.none(), AsWeight.NORMAL);
        Candidate a = candidate(
                TestSupport.offer(1).manufacturer(Manufacturer.ASUS).build(),
                1_000_000, 80.0, Fit.SUFFICIENT);
        Candidate service = candidate(
                TestSupport.offer(2).manufacturer(Manufacturer.APPLE).build(),
                1_100_000, 75.0, Fit.SUFFICIENT);
        Candidate cheap = candidate(
                TestSupport.offer(3).manufacturer(Manufacturer.LENOVO).build(),
                800_000, 75.0, Fit.SUFFICIENT);
        Candidate serviceAtTwelve = candidate(
                TestSupport.offer(4).manufacturer(Manufacturer.SAMSUNG).build(),
                1_100_000, 68.0, Fit.SUFFICIENT);
        Candidate serviceOverTwelve = candidate(
                TestSupport.offer(5).manufacturer(Manufacturer.LG).build(),
                1_100_000, 67.9, Fit.SUFFICIENT);

        Evaluator.Alternative highPick = Evaluator.findAlternative(
                high, a, List.of(a, service, cheap)).orElseThrow();
        assertThat(highPick.kind()).isEqualTo(BenefitKind.SERVICE);
        assertThat(highPick.candidate().offer().id()).isEqualTo(2L);

        Evaluator.Alternative normalPick = Evaluator.findAlternative(
                normal, a, List.of(a, service, cheap)).orElseThrow();
        assertThat(normalPick.kind()).isEqualTo(BenefitKind.CHEAPER);
        assertThat(normalPick.candidate().offer().id()).isEqualTo(3L);

        assertThat(Evaluator.findAlternative(high, a, List.of(a, serviceAtTwelve, cheap))
                .orElseThrow().kind()).isEqualTo(BenefitKind.SERVICE);
        assertThat(Evaluator.findAlternative(high, a, List.of(a, serviceOverTwelve, cheap))
                .orElseThrow().kind()).isEqualTo(BenefitKind.CHEAPER);
    }

    @Test
    void serviceBoundaryAndCheaperOrderFollowTheDocumentedRules() {
        BuyerNeeds high = needs(Conditions.none(), Conditions.none(), Conditions.none(), AsWeight.HIGH);
        BuyerNeeds normal = needs(Conditions.none(), Conditions.none(), Conditions.none(), AsWeight.NORMAL);
        BuyerNeeds low = needs(Conditions.none(), Conditions.none(), Conditions.none(), AsWeight.LOW);
        LaptopOffer grade3 = TestSupport.offer(1).manufacturer(Manufacturer.ASUS).build();
        LaptopOffer grade2 = TestSupport.offer(2).manufacturer(Manufacturer.APPLE).build();
        Candidate a = candidate(grade3, 1_000_000, 80.0, Fit.SUFFICIENT);
        Candidate bAtTen = candidate(grade2, 1_000_000, 70.0, Fit.SUFFICIENT);
        Candidate bAtTwelve = candidate(grade2, 1_000_000, 68.0, Fit.SUFFICIENT);
        Candidate bOverTwelve = candidate(grade2, 1_000_000, 67.9, Fit.SUFFICIENT);
        Candidate cheap = candidate(TestSupport.offer(3).manufacturer(Manufacturer.DELL).build(),
                800_000, 66.0, Fit.SUFFICIENT);

        assertThat(Evaluator.alternativeKind(high, a, bAtTen)).isEqualTo(BenefitKind.SERVICE);
        assertThat(Evaluator.alternativeKind(high, a, bAtTwelve)).isEqualTo(BenefitKind.SERVICE);
        assertThat(Evaluator.alternativeKind(high, a, bOverTwelve)).isNull();
        assertThat(Evaluator.alternativeKind(normal, a, bAtTen)).isEqualTo(BenefitKind.SERVICE);
        assertThat(Evaluator.alternativeKind(normal, a, bAtTwelve)).isNull();
        assertThat(Evaluator.alternativeKind(low, a, bAtTen)).isNull();
        assertThat(Evaluator.alternativeKind(high, a, cheap)).isEqualTo(BenefitKind.CHEAPER);
    }

    private double score(BuyerNeeds needs, LaptopOffer offer) {
        return Evaluator.toCandidate(needs, offer, Assessor.profile(offer), EnginePolicy.defaults(), false)
                .matchScore().score();
    }

    private static Candidate candidate(LaptopOffer offer, long cost, double score, Fit fit) {
        double[] features = new double[13];
        double[] weights = new double[13];
        return new Candidate(offer, Assessor.profile(offer), cost, false, fit, List.of(), 0,
                new MatchScore(score, features, weights, 0, 0));
    }
}
