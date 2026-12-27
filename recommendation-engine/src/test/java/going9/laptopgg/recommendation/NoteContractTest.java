package going9.laptopgg.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class NoteContractTest {
    private final RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());

    private static BuyerNeeds fullNeeds(Purpose primary, Set<Purpose> secondary, Carry carry) {
        return new BuyerNeeds(2_000_000, primary, secondary, carry, EnumSet.allOf(OsChoice.class),
                false, Priority.BALANCED, false, Constraints.none(), Constraints.none());
    }

    private Pick recommendPick(BuyerNeeds needs, LaptopOffer offer) {
        return engine.recommend(needs, List.of(offer), TestSupport.NOW)
                .best().orElseThrow();
    }

    @Test
    void topThreeScoreAdvantagesComeWithConcreteValuesAfterFitAndOsNotes() {
        BuyerNeeds needs = new BuyerNeeds(2_500_000, Purpose.VIDEO_EDIT, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        LaptopOffer offer = TestSupport.offer(1).price(1_500_000).cpu("285H").gpu("RTX 5060")
                .tgp(115).ram(32).storage(1024).weight(1.4).battery(90.0).brightness(500)
                .screen(14).resolution("2880x1800").gamut("sRGB 100%").os("Windows 11 Home").build();
        Pick pick = recommendPick(needs, offer);

        assertThat(pick.reasons()).extracting(Note::code)
                .contains("PRIMARY_FIT_OK", "OS_INCLUDED");
        assertThat(pick.reasons()).extracting(Note::code)
                .filteredOn(code -> !code.equals("PRIMARY_FIT_OK")
                        && !code.equals("SECONDARY_FIT_OK") && !code.equals("OS_INCLUDED"))
                .containsExactly("GPU_OK", "DISPLAY_OK", "COLOR_GAMUT_OK");
        assertThat(pick.reasons()).extracting(Note::text)
                .contains(
                        "영상 편집을 하기에 충분해요.",
                        "윈도우가 포함되어 있어 바로 사용할 수 있어요.",
                        "그래픽이 좋아 영상 편집에 여유가 있어요(RTX 5060, 115W).",
                        "화면이 밝고 또렷해요(500니트, 2880×1800).",
                        "색 표현이 넓어 사진·영상 작업에 좋아요.");
    }

    @Test
    void reasonsUseConcreteValuesAndLeaveOutHomeMobilityAndBattery() {
        BuyerNeeds daily = TestSupport.needs(1_500_000, Purpose.DOCUMENT, Carry.DAILY);
        LaptopOffer dailyOffer = TestSupport.offer(1).price(900_000).cpu("125U").ram(16).storage(512)
                .weight(1.2).battery(30.0).brightness(450).resolution("1920x1080").build();
        Pick dailyPick = recommendPick(daily, dailyOffer);
        assertThat(dailyPick.reasons()).extracting(Note::text)
                .contains("1.2kg이라 매일 들고 다니기 가벼워요.",
                        "화면이 밝고 또렷해요(450니트, 1920×1080).",
                        "예산보다 60만원 덜 들어요.");
        assertThat(dailyPick.reasons()).extracting(Note::code).doesNotContain("BATTERY_OK");

        BuyerNeeds home = TestSupport.needs(2_000_000, Purpose.DOCUMENT, Carry.HOME);
        LaptopOffer homeOffer = TestSupport.offer(1).price(1_200_000).cpu("125U").ram(32)
                .storage(1024).weight(1.4).battery(90.0).brightness(300).build();
        Pick homePick = recommendPick(home, homeOffer);
        assertThat(homePick.reasons()).extracting(Note::code)
                .doesNotContain("MOBILITY_OK", "BATTERY_OK");
        assertThat(homePick.reasons()).extracting(Note::text)
                .contains("RAM 32GB라 여러 작업을 함께 해도 넉넉해요.",
                        "저장 공간이 1TB라 넉넉해요.");

        LaptopOffer quietGpu = TestSupport.offer(2).price(1_500_000).cpu("255H").gpu("RTX 5060")
                .tgp(null).ram(32).storage(1024).weight(1.4).battery(70.0).brightness(300).build();
        BuyerNeeds video = new BuyerNeeds(2_500_000, Purpose.VIDEO_EDIT, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        assertThat(recommendPick(video, quietGpu).reasons()).extracting(Note::text)
                .contains("그래픽이 좋아 영상 편집에 여유가 있어요(RTX 5060).");

        BuyerNeeds dailyBattery = TestSupport.needs(1_500_000, Purpose.DOCUMENT, Carry.DAILY);
        LaptopOffer batteryOffer = TestSupport.offer(3).price(1_300_000).cpu("125U").ram(16)
                .storage(256).weight(2.0).battery(70.0).brightness(300).build();
        assertThat(recommendPick(dailyBattery, batteryOffer).reasons()).extracting(Note::text)
                .contains("배터리 용량이 넉넉해요(70Wh).");
    }

    @Test
    void gpuReasonUsesShortNamesAndOmitsParenthesesWithoutRtxOrGtx() {
        BuyerNeeds video = new BuyerNeeds(2_500_000, Purpose.VIDEO_EDIT, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        LaptopOffer longName = TestSupport.offer(1).price(1_500_000).cpu("255H")
                .gpu("NVIDIA GeForce RTX 5060 Laptop GPU 8GB GDDR7").tgp(115).ram(32)
                .storage(1024).weight(1.6).battery(90.0).brightness(300).os("Windows 11 Home").build();
        assertThat(recommendPick(video, longName).reasons()).extracting(Note::text)
                .contains("그래픽이 좋아 영상 편집에 여유가 있어요(RTX 5060, 115W).");

        BuyerNeeds game = new BuyerNeeds(2_500_000, Purpose.LIGHT_GAME, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        LaptopOffer pro = TestSupport.offer(2).price(1_800_000).cpu("255H")
                .gpu("NVIDIA RTX PRO 2000 Blackwell Laptop GPU").tgp(100).ram(32)
                .storage(1024).weight(1.6).battery(90.0).brightness(300).os("Windows 11 Home").build();
        assertThat(recommendPick(game, pro).reasons()).extracting(Note::text)
                .contains("그래픽이 좋아 게임에 여유가 있어요(RTX PRO 2000, 100W).");

        LaptopOffer ti = TestSupport.offer(3).price(2_000_000).cpu("255H")
                .gpu("NVIDIA GeForce RTX 5070 Ti Laptop GPU 12GB GDDR7").tgp(115).ram(32)
                .storage(1024).weight(1.6).battery(90.0).brightness(300).os("Windows 11 Home").build();
        assertThat(recommendPick(game, ti).reasons()).extracting(Note::text)
                .contains("그래픽이 좋아 게임에 여유가 있어요(RTX 5070 Ti, 115W).");

        LaptopOffer integrated = TestSupport.offer(4).price(1_500_000).cpu("338H")
                .gpu("Intel Arc B370").ram(32).storage(1024).weight(1.6).battery(90.0)
                .brightness(300).os("Windows 11 Home").build();
        assertThat(recommendPick(game, integrated).reasons()).extracting(Note::text)
                .contains("그래픽이 좋아 게임에 여유가 있어요.");

        LaptopOffer mac = TestSupport.offer(5).price(2_000_000).cpuManufacturer("애플(ARM)")
                .cpu("M5 Pro").gpu("20코어").os("macOS Tahoe").ram(32).storage(512)
                .weight(1.6).battery(90.0).brightness(300).build();
        assertThat(recommendPick(video, mac).reasons()).extracting(Note::text)
                .contains("그래픽이 좋아 영상 편집에 여유가 있어요.");
    }

    @Test
    void lowCapacityIsCautionNotReason() {
        BuyerNeeds needs = fullNeeds(Purpose.DOCUMENT, Set.of(), Carry.HOME);
        LaptopOffer offer = TestSupport.offer(1).cpu("125U").ram(8).storage(256)
                .ramUpgradeable(false).build();
        Pick pick = recommendPick(needs, offer);

        assertThat(pick.reasons()).extracting(Note::text)
                .noneMatch(text -> text.contains("8GB"))
                .noneMatch(text -> text.contains("256GB"));
        assertThat(pick.cautions()).extracting(Note::text)
                .contains("RAM이 8GB라 여러 프로그램을 함께 켜면 부족할 수 있어요.")
                .contains("저장 공간이 256GB라 사진·게임이 많으면 부족할 수 있어요.")
                .contains("RAM을 나중에 늘릴 수 없어요.");
    }

    @Test
    void safetyAndDisplayCautionsAppearWithBoundaries() {
        BuyerNeeds daily = fullNeeds(Purpose.DOCUMENT, Set.of(), Carry.DAILY);
        LaptopOffer offer = TestSupport.offer(1).cpu("125U").ram(16).storage(512)
                .weight(2.0).brightness(299).gamut("sRGB 94.9%").os("freedos").build();
        Pick pick = recommendPick(daily, offer);

        assertThat(pick.cautions()).extracting(Note::text)
                .contains("윈도우가 포함되지 않아 별도로 구매해 설치해야 해요.")
                .contains("무게가 2kg이라 들고 다니기 부담스러울 수 있어요.")
                .contains("밝은 곳에서는 화면이 어둡게 보일 수 있어요.")
                .contains("색 표현 범위가 좁아 사진 색을 맞추는 작업에는 맞지 않아요.");

        BuyerNeeds home = fullNeeds(Purpose.DOCUMENT, Set.of(), Carry.HOME);
        LaptopOffer fine = TestSupport.offer(1).cpu("125U").ram(16).storage(512)
                .weight(2.0).brightness(300).gamut("sRGB 95%").build();
        Pick finePick = recommendPick(home, fine);
        assertThat(finePick.cautions()).extracting(Note::code)
                .doesNotContain("WEIGHT_HEAVY", "BRIGHTNESS_LOW", "SRGB_LOW");
    }

    @Test
    void snapdragonAndMacCautionsAreAddedRegardlessOfPurpose() {
        BuyerNeeds document = fullNeeds(Purpose.DOCUMENT, Set.of(), Carry.HOME);
        LaptopOffer snap = TestSupport.offer(1).cpuManufacturer("퀄컴").cpu("Snapdragon X")
                .gpu("Adreno").ram(16).os("Windows 11 Home").build();
        assertThat(recommendPick(document, snap).cautions()).extracting(Note::text)
                .contains("일부 보안 프로그램·프린터·게임이 동작하지 않을 수 있어 "
                        + "쓰는 프로그램을 먼저 확인하세요.");

        LaptopOffer mac = TestSupport.offer(1).cpuManufacturer("애플(ARM)").cpu("M5")
                .gpu("10코어").ram(16).os("macOS Tahoe").build();
        assertThat(recommendPick(document, mac).cautions()).extracting(Note::text)
                .contains("윈도우 전용 프로그램은 바로 쓸 수 없어요.");
    }

    @Test
    void cautionsAreLimitedToFive() {
        BuyerNeeds needs = fullNeeds(Purpose.DOCUMENT, Set.of(), Carry.DAILY);
        LaptopOffer offer = TestSupport.offer(1).cpuManufacturer("퀄컴").cpu("Snapdragon X")
                .gpu("Adreno").ram(8).storage(256).ramUpgradeable(false)
                .weight(2.1).brightness(250).gamut("sRGB 62.5%").os("freedos").build();
        Pick pick = recommendPick(needs, offer);
        assertThat(pick.cautions()).hasSize(5);
    }

    @Test
    void pickUnknownsOnlyContainConclusionRelevantItems() {
        BuyerNeeds documentHome = fullNeeds(Purpose.DOCUMENT, Set.of(), Carry.HOME);
        LaptopOffer bare = TestSupport.offer(1).cpu("125U").ram(16).storage(null)
                .weight(null).battery(null).brightness(null).screen(null).gpu(null)
                .ramUpgradeable(null).gamut(null).build();
        Pick pick = recommendPick(documentHome, bare);
        assertThat(pick.unknowns()).isEmpty();

        Pick dailyPick = recommendPick(fullNeeds(Purpose.DOCUMENT, Set.of(), Carry.DAILY),
                TestSupport.offer(2).cpu("125U").ram(16).storage(null).weight(1.4)
                        .battery(null).brightness(null).screen(null).gpu(null)
                        .ramUpgradeable(null).gamut(null).build());
        assertThat(dailyPick.unknowns()).extracting(Note::code)
                .containsExactly("BATTERY_UNKNOWN");

        Pick sometimesPick = recommendPick(fullNeeds(Purpose.DOCUMENT, Set.of(), Carry.SOMETIMES), bare);
        assertThat(sometimesPick.unknowns()).extracting(Note::code)
                .containsExactly("WEIGHT_UNKNOWN");

        Pick codingPick = recommendPick(fullNeeds(Purpose.CODING, Set.of(), Carry.HOME), bare);
        assertThat(codingPick.unknowns()).extracting(Note::code)
                .containsExactly("STORAGE_UNKNOWN");

        Pick photoPick = recommendPick(fullNeeds(Purpose.PHOTO_DESIGN, Set.of(), Carry.HOME), bare);
        assertThat(photoPick.unknowns()).extracting(Note::code)
                .contains("COLOR_UNKNOWN")
                .doesNotContain("GPU_UNKNOWN", "WEIGHT_UNKNOWN", "BATTERY_UNKNOWN");
    }

    @Test
    void pickUnknownsIncludeTgpUpgradeScreenChargerAndWindowsCostOnlyWhenRelevant() {
        BuyerNeeds heavy = fullNeeds(Purpose.HEAVY_GAME, Set.of(), Carry.HOME);
        LaptopOffer heavyOffer = TestSupport.offer(1).cpu("255H").gpu("RTX5060").tgp(null)
                .ram(16).storage(512).weight(null).build();
        Pick heavyPick = recommendPick(heavy, heavyOffer);
        assertThat(heavyPick.unknowns()).extracting(Note::code)
                .contains("TGP_UNKNOWN")
                .doesNotContain("CPU_UNKNOWN", "WEIGHT_UNKNOWN", "BATTERY_UNKNOWN");

        BuyerNeeds preferred = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, true, Constraints.none(),
                new Constraints(null, null, true, null, 14, null));
        LaptopOffer missing = TestSupport.offer(1).cpu("125U").ram(16).storage(512)
                .ramUpgradeable(null).screen(null).weight(null).battery(null).os("freedos").build();
        Pick missingPick = recommendPick(preferred, missing);
        assertThat(missingPick.unknowns()).extracting(Note::code)
                .contains("RAM_UPGRADE_UNKNOWN", "SCREEN_UNKNOWN", "CHARGER_WEIGHT_UNKNOWN",
                        "WINDOWS_COST_UNKNOWN")
                .doesNotContain("WEIGHT_UNKNOWN", "BATTERY_UNKNOWN");
    }

    @Test
    void possiblePrimaryFitIsRecommendedWithCaution() {
        BuyerNeeds needs = fullNeeds(Purpose.CODING, Set.of(), Carry.HOME);
        LaptopOffer offer = TestSupport.offer(1).cpu("120U").ram(16).storage(256).build();
        Pick pick = recommendPick(needs, offer);
        assertThat(pick.primaryFit()).isEqualTo(Fit.POSSIBLE);
        assertThat(pick.cautions()).extracting(Note::code).contains("PRIMARY_FIT_POSSIBLE");
        assertThat(pick.cautions()).extracting(Note::text)
                .contains("코딩을 하기에는 가능한 수준이지만 여러 프로그램을 함께 쓰면 여유가 크지 않아요.");
    }
}
