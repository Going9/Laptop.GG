package going9.laptopgg.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class RepresentativeScenarioTest {
    private static final RecommendationEngine ENGINE = new RecommendationEngine(EnginePolicy.defaults());

    record Scenario(
            String name,
            BuyerNeeds needs,
            List<LaptopOffer> offers,
            Set<Long> presentIds,
            Set<Long> absentIds,
            Map<Exclusion, Integer> excluded,
            Relaxation.Kind relaxationKind,
            String unknownCode,
            String cautionCode,
            Boolean windowsCostUnknown,
            Long totalCost
    ) {
    }

    private static BuyerNeeds custom(int budget, Purpose purpose, Set<Purpose> secondary, Carry carry,
                                     Set<OsChoice> os, boolean license, boolean charger, Conditions required) {
        return new BuyerNeeds(budget, purpose, secondary, carry, os, license, Priority.BALANCED,
                charger, required, Conditions.none());
    }

    private static Set<OsChoice> allOs() {
        return EnumSet.allOf(OsChoice.class);
    }

    private static Set<Long> ids(Long... ids) {
        return new LinkedHashSet<>(List.of(ids));
    }

    private static Scenario s(String name, BuyerNeeds needs, List<LaptopOffer> offers, Set<Long> present,
                              Set<Long> absent, Map<Exclusion, Integer> excluded, Relaxation.Kind relaxation,
                              String unknown, String caution, Boolean windowsUnknown, Long totalCost) {
        return new Scenario(name, needs, offers, present, absent, excluded, relaxation, unknown, caution,
                windowsUnknown, totalCost);
    }

    static Stream<Scenario> scenarios() {
        return Stream.of(
                s("80만원 이하 대학생", TestSupport.needs(800_000, Purpose.DOCUMENT, Carry.DAILY),
                        List.of(TestSupport.offer(101).price(750_000).cpu("120U").ram(8).storage(256).build(),
                                TestSupport.offer(103).price(900_000).cpu("120U").ram(16).build()),
                        ids(101L), ids(103L), Map.of(Exclusion.OVER_BUDGET, 1), null, null, null, null, null),
                s("100만원 사무", TestSupport.needs(1_000_000, Purpose.DOCUMENT, Carry.HOME),
                        List.of(TestSupport.offer(201).price(980_000).cpu("120U").ram(16).build(),
                                TestSupport.offer(202).price(1_050_000).cpu("120U").ram(16).build()),
                        ids(201L), ids(202L), Map.of(Exclusion.OVER_BUDGET, 1), null, null, null, null, null),
                s("120만원 게임", TestSupport.needs(1_200_000, Purpose.LIGHT_GAME, Carry.HOME),
                        List.of(TestSupport.offer(301).price(1_100_000).cpu("125U").gpu("Radeon 680M").build(),
                                TestSupport.offer(302).price(1_150_000).cpu("125U").gpu("Intel Graphics").build(),
                                TestSupport.offer(303).price(1_300_000).cpu("125U").gpu("Radeon 680M").build()),
                        ids(301L), ids(302L, 303L), Map.of(Exclusion.OVER_BUDGET, 1), null, null, null, null, null),
                s("150만원 영상", TestSupport.needs(1_500_000, Purpose.VIDEO_EDIT, Carry.HOME),
                        List.of(TestSupport.offer(401).price(1_450_000).cpu("255H").ram(32).gpu("RTX5060")
                                        .storage(1024).weight(1.8).screen(16).build(),
                                TestSupport.offer(402).price(1_400_000).cpu("125U").ram(16).gpu("RTX3050")
                                        .storage(512).build()),
                        ids(401L), ids(402L), Map.of(), null, null, null, null, null),
                s("휴대 최우선 통학", new BuyerNeeds(2_000_000, Purpose.CODING, Set.of(), Carry.DAILY,
                                allOs(), false, Priority.PORTABILITY, false, Conditions.none(), Conditions.none()),
                        List.of(TestSupport.offer(501).price(1_200_000).cpu("125U").ram(16).storage(512)
                                        .weight(1.1).build(),
                                TestSupport.offer(502).price(900_000).cpu("125U").ram(16).storage(512)
                                        .weight(1.5).build()),
                        ids(501L, 502L), ids(), Map.of(), null, null, null, null, null),
                s("부모님", custom(1_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                                Set.of(OsChoice.WINDOWS_PREINSTALLED), false, false, Conditions.none()),
                        List.of(TestSupport.offer(601).price(950_000).cpu("120U").ram(16).storage(512).build(),
                                TestSupport.offer(602).price(900_000).cpu("120U").ram(16).storage(512)
                                        .os("freedos").build()),
                        ids(601L), ids(602L), Map.of(Exclusion.OS_MISMATCH, 1), null, null, null, null, null),
                s("윈도우 필수", custom(1_200_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                                Set.of(OsChoice.WINDOWS_PREINSTALLED), false, false, Conditions.none()),
                        List.of(TestSupport.offer(701).price(1_000_000).os("Windows 11 Home").build(),
                                TestSupport.offer(702).price(900_000).os("freedos").build(),
                                TestSupport.offer(703).price(950_000).os("macOS Tahoe").build()),
                        ids(701L), ids(702L, 703L), Map.of(Exclusion.OS_MISMATCH, 2), null, null, null, null, null),
                s("RAM 증설 필수", custom(1_500_000, Purpose.DOCUMENT, Set.of(), Carry.HOME, allOs(), false,
                                false, TestSupport.conditions(null, null, true, null, null, null)),
                        List.of(TestSupport.offer(801).price(1_000_000).ramUpgradeable(true).build(),
                                TestSupport.offer(802).price(900_000).ramUpgradeable(false).build(),
                                TestSupport.offer(803).price(950_000).ramUpgradeable(null).build()),
                        ids(801L), ids(802L, 803L),
                        Map.of(Exclusion.REQUIRED_VIOLATED, 1, Exclusion.REQUIRED_UNKNOWN, 1),
                        null, null, null, null, null),
                s("같은 모델 다른 옵션", TestSupport.needs(1_500_000, Purpose.DOCUMENT, Carry.SOMETIMES),
                        List.of(TestSupport.offer(901).price(950_000).cpu("125U").ram(16).storage(512)
                                        .weight(1.5).modelFamily("ModelX").build(),
                                TestSupport.offer(902).price(1_100_000).cpu("125U").ram(32).storage(1024)
                                        .weight(1.5).modelFamily("ModelX").build()),
                        ids(901L, 902L), ids(), Map.of(), null, null, null, null, null),
                s("품절", TestSupport.needs(1_500_000, Purpose.DOCUMENT, Carry.HOME),
                        List.of(TestSupport.offer(1001).price(800_000).status(OfferStatus.SOLD_OUT).build(),
                                TestSupport.offer(1002).price(900_000).build()),
                        ids(1002L), ids(1001L), Map.of(Exclusion.NOT_AVAILABLE, 1), null, null, null, null, null),
                s("오래된 가격", TestSupport.needs(1_500_000, Purpose.DOCUMENT, Carry.HOME),
                        List.of(TestSupport.offer(1101).price(800_000)
                                        .priceCheckedAt(TestSupport.NOW.minus(java.time.Duration.ofHours(49))).build(),
                                TestSupport.offer(1102).price(900_000).build()),
                        ids(1102L), ids(1101L), Map.of(Exclusion.STALE_PRICE, 1), null, null, null, null, null),
                s("잘못된 링크", TestSupport.needs(1_500_000, Purpose.DOCUMENT, Carry.HOME),
                        List.of(TestSupport.offer(1201).price(800_000).affiliateUrl("https://evil.com/a").build(),
                                TestSupport.offer(1202).price(850_000)
                                        .sourceProductUrl("https://www.coupang.com/vp/products/1202").build(),
                                TestSupport.offer(1203).price(900_000).build()),
                        ids(1203L), ids(1201L, 1202L),
                        Map.of(Exclusion.NOT_LINKED, 1, Exclusion.OPTION_UNVERIFIED, 1),
                        null, null, null, null, null),
                s("후보 없음", TestSupport.needs(500_000, Purpose.DOCUMENT, Carry.HOME),
                        List.of(TestSupport.offer(1301).price(1_000_000).build()),
                        ids(), ids(1301L), Map.of(Exclusion.OVER_BUDGET, 1), Relaxation.Kind.RAISE_BUDGET,
                        null, null, null, null),
                s("맥 허용 코딩", custom(2_000_000, Purpose.CODING, Set.of(), Carry.HOME,
                                EnumSet.of(OsChoice.WINDOWS_PREINSTALLED, OsChoice.MACOS), false, false,
                                Conditions.none()),
                        List.of(TestSupport.offer(1401).price(1_900_000).cpuManufacturer("애플(ARM)").cpu("M5")
                                        .gpu("10코어").os("macOS Tahoe").build(),
                                TestSupport.offer(1402).price(1_200_000).cpu("120U").ram(16).storage(512).build()),
                        ids(1401L, 1402L), ids(), Map.of(), null, null, null, null, null),
                s("롤 대학생에게 맥·스냅드래곤 금지", TestSupport.needs(2_000_000, Purpose.LIGHT_GAME, Carry.HOME),
                        List.of(TestSupport.offer(1501).price(1_500_000).cpuManufacturer("애플(ARM)").cpu("M5 PRO")
                                        .gpu("20코어").os("macOS Tahoe").ram(32).build(),
                                TestSupport.offer(1502).price(1_000_000).cpuManufacturer("퀄컴")
                                        .cpu("Snapdragon X").gpu("Adreno").ram(32).build(),
                                TestSupport.offer(1503).price(1_600_000).cpu("125U").gpu("Radeon 680M").build()),
                        ids(1503L), ids(1501L, 1502L), Map.of(Exclusion.PURPOSE_INSUFFICIENT, 2),
                        null, null, null, null, null),
                s("CAD", TestSupport.needs(3_000_000, Purpose.CAD_3D, Carry.HOME),
                        List.of(TestSupport.offer(1601).price(2_800_000).cpu("255H").ram(32).gpu("RTX5060")
                                        .tgp(90).weight(1.8).screen(16).storage(1024).build(),
                                TestSupport.offer(1602).price(2_000_000).cpu("125U").ram(16).gpu("RTX4050")
                                        .tgp(90).build()),
                        ids(1601L, 1602L), ids(), Map.of(), null, null, null, null, null),
                s("화면 크기 필수", custom(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME, allOs(), false,
                                false, TestSupport.conditions(null, null, null, null, 16, null)),
                        List.of(TestSupport.offer(1701).screen(14).price(800_000).build(),
                                TestSupport.offer(1702).screen(16).weight(1.7).price(1_100_000).build()),
                        ids(1702L), ids(1701L), Map.of(Exclusion.REQUIRED_VIOLATED, 1), null, null, null, null, null),
                s("저장 공간 필수", custom(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME, allOs(), false,
                                false, TestSupport.conditions(null, null, null, 512, null, null)),
                        List.of(TestSupport.offer(1801).storage(256).price(800_000).build(),
                                TestSupport.offer(1802).storage(512).price(1_000_000).build()),
                        ids(1802L), ids(1801L), Map.of(Exclusion.REQUIRED_VIOLATED, 1), null, null, null, null, null),
                s("라이선스 있음", custom(1_100_000, Purpose.CODING, Set.of(), Carry.HOME,
                                Set.of(OsChoice.WINDOWS_SELF_INSTALL), true, false, Conditions.none()),
                        List.of(TestSupport.offer(1901).price(1_050_000).cpu("125U").ram(16).storage(512)
                                .os("freedos").build()),
                        ids(1901L), ids(), Map.of(), null, null, null, false, 1_050_000L),
                s("라이선스 없음", custom(1_050_000, Purpose.CODING, Set.of(), Carry.HOME,
                                Set.of(OsChoice.WINDOWS_SELF_INSTALL), false, false, Conditions.none()),
                        List.of(TestSupport.offer(2001).price(1_000_000).cpu("125U").ram(16).storage(512)
                                .os("freedos").build()),
                        ids(2001L), ids(), Map.of(), null, "WINDOWS_COST_UNKNOWN",
                        "WINDOWS_PURCHASE_REQUIRED", true, 1_000_000L),
                s("충전기 휴대", custom(1_000_000, Purpose.DOCUMENT, Set.of(), Carry.DAILY, allOs(), false,
                                true, Conditions.none()),
                        List.of(TestSupport.offer(2101).price(900_000).weight(1.4).build()),
                        ids(2101L), ids(), Map.of(), null, "CHARGER_WEIGHT_UNKNOWN", null, null, null),
                s("예산 정확히 같음", TestSupport.needs(950_000, Purpose.DOCUMENT, Carry.HOME),
                        List.of(TestSupport.offer(2201).price(950_000).build(),
                                TestSupport.offer(2202).price(950_001).build()),
                        ids(2201L), ids(2202L), Map.of(Exclusion.OVER_BUDGET, 1), null, null, null, null, null),
                s("확인되지 않은 무게가 필수", custom(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                                allOs(), false, false, TestSupport.conditions(1.8, null, null, null, null, null)),
                        List.of(TestSupport.offer(2301).price(800_000).weight(null).build(),
                                TestSupport.offer(2302).price(1_000_000).weight(1.6).build()),
                        ids(2302L), ids(2301L), Map.of(Exclusion.REQUIRED_UNKNOWN, 1), null, null, null, null, null),
                s("맥 허용 영상 편집", custom(2_000_000, Purpose.VIDEO_EDIT, Set.of(), Carry.HOME,
                                EnumSet.of(OsChoice.WINDOWS_PREINSTALLED, OsChoice.MACOS), false, false,
                                Conditions.none()),
                        List.of(TestSupport.offer(2401).price(1_800_000).cpuManufacturer("애플(ARM)").cpu("M5")
                                        .gpu("10코어").os("macOS Tahoe").ram(24).storage(512).build(),
                                TestSupport.offer(2402).price(1_500_000).cpu("255H").ram(32).gpu("RTX3050")
                                        .storage(512).build()),
                        ids(2401L, 2402L), ids(), Map.of(), null, null, null, null, null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("scenarios")
    void representativeScenario(Scenario scenario) {
        Recommendation recommendation = ENGINE.recommend(
                scenario.needs(), scenario.offers(), TestSupport.NOW);
        assertThat(recommendation.excluded()).containsAllEntriesOf(scenario.excluded());
        if (scenario.presentIds().isEmpty()) {
            assertThat(recommendation.best()).as("no candidate").isEmpty();
            assertThat(recommendation.alternative()).isEmpty();
        } else {
            List<Long> drawn = new ArrayList<>();
            recommendation.best().ifPresent(p -> drawn.add(p.offer().id()));
            recommendation.alternative().ifPresent(p -> drawn.add(p.offer().id()));
            assertThat(drawn).as("picked ids").containsExactlyInAnyOrderElementsOf(scenario.presentIds());
            if (!scenario.absentIds().isEmpty()) {
                assertThat(drawn).doesNotContainAnyElementsOf(scenario.absentIds());
            }
            Pick economical = recommendation.best().orElseThrow();
            if (scenario.totalCost() != null) {
                assertThat(economical.totalCostWon()).isEqualTo(scenario.totalCost());
            }
            if (scenario.windowsCostUnknown() != null) {
                assertThat(economical.windowsCostUnknown()).isEqualTo(scenario.windowsCostUnknown());
            }
            if (scenario.unknownCode() != null) {
                assertThat(economical.unknowns()).extracting(Note::code)
                        .contains(scenario.unknownCode());
            }
            if (scenario.cautionCode() != null) {
                assertThat(economical.cautions()).extracting(Note::code)
                        .contains(scenario.cautionCode());
            }
        }
        if (scenario.relaxationKind() != null) {
            assertThat(recommendation.relaxations()).extracting(Relaxation::kind)
                    .contains(scenario.relaxationKind());
            assertThat(recommendation.relaxations()).hasSizeLessThanOrEqualTo(3);
        }
    }
}
