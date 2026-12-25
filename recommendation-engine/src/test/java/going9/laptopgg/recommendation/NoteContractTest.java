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
                .economical().orElseThrow();
    }

    @Test
    void reasonsAreLimitedToFourAndFollowPriorityOrder() {
        BuyerNeeds needs = fullNeeds(Purpose.LIGHT_GAME, Set.of(Purpose.VIDEO_EDIT), Carry.DAILY);
        LaptopOffer offer = TestSupport.offer(1).cpu("125U").gpu("Radeon 680M").ram(16)
                .storage(512).weight(1.4).battery(70.0).os("Windows 11 Home").build();
        Pick pick = recommendPick(needs, offer);

        assertThat(pick.reasons()).hasSize(4);
        assertThat(pick.reasons().get(0).text()).isEqualTo("롤·발로란트 같은 게임을 하기에 충분해요.");
        assertThat(pick.reasons().get(1).text()).contains("영상 편집도 함께");
        assertThat(pick.reasons().get(2).text()).contains("매일 들고 다니기");
        assertThat(pick.reasons().get(3).text()).contains("윈도우가 포함");
        assertThat(pick.reasons()).extracting(Note::text)
                .noneMatch(text -> text.contains("CPU 성능 등급"))
                .noneMatch(text -> text.contains("GPU 성능 등급"))
                .noneMatch(text -> text.contains("예산"));
    }

    @Test
    void maxFourReasonsCutLowerPriorityItems() {
        BuyerNeeds needs = fullNeeds(Purpose.DOCUMENT, Set.of(Purpose.CODING), Carry.DAILY);
        LaptopOffer offer = TestSupport.offer(1).cpu("125U").gpu("Radeon 680M").ram(32)
                .storage(1024).weight(1.2).battery(80.0).os("Windows 11 Home").build();
        Pick pick = recommendPick(needs, offer);

        assertThat(pick.reasons()).hasSize(4);
        assertThat(pick.reasons()).extracting(Note::code)
                .containsExactly("PRIMARY_FIT_OK", "SECONDARY_FIT_OK", "MOBILITY_OK", "OS_INCLUDED");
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
    void heavyGameCheckReportsUnknownCpuAndTgpAsRelevant() {
        BuyerNeeds heavy = fullNeeds(Purpose.HEAVY_GAME, Set.of(), Carry.HOME);
        LaptopOffer offer = TestSupport.offer(0).price(900_000).cpu(null).gpu("RTX5060").tgp(null)
                .ram(16).storage(512).weight(1.4).os("Windows 11 Home").build();
        PurchaseCheck check = engine.check(heavy, offer, List.of(), TestSupport.NOW);
        assertThat(check.unknowns()).extracting(Note::code)
                .contains("CPU_UNKNOWN", "TGP_UNKNOWN", "PRIMARY_FIT_UNKNOWN");
    }

    @Test
    void purchaseCheckUnknownsAndQuestionsPrioritizeUpgradeOsAndWeight() {
        BuyerNeeds needs = fullNeeds(Purpose.DOCUMENT, Set.of(), Carry.HOME);
        LaptopOffer target = TestSupport.offer(0).affiliateUrl(null).sourceProductUrl(null)
                .cpu("125U").ram(16).storage(512).screen(14).battery(60.0).brightness(400)
                .ramUpgradeable(null).os(null).weight(null).build();
        PurchaseCheck check = engine.check(needs, target, List.of(), TestSupport.NOW);

        assertThat(check.unknowns()).extracting(Note::code)
                .containsExactly("RAM_UPGRADE_UNKNOWN", "OS_UNKNOWN", "WEIGHT_UNKNOWN");
        assertThat(check.sellerQuestions()).hasSize(3);
        assertThat(check.sellerQuestions().get(0))
                .isEqualTo("이 상품은 RAM을 직접 추가할 수 있나요? 빈 슬롯이 몇 개인지 알려 주세요.");
        assertThat(check.sellerQuestions().get(1)).contains("운영체제");
        assertThat(check.sellerQuestions().get(2)).contains("무게");
    }

    @Test
    void purchaseCheckUnknownsUsePurposeRelevanceButKeepUpgradeOsAndWeight() {
        BuyerNeeds needs = fullNeeds(Purpose.DOCUMENT, Set.of(), Carry.DAILY);
        LaptopOffer target = TestSupport.offer(0).affiliateUrl(null).sourceProductUrl(null)
                .cpu("125U").ram(16).storage(512).screen(null).battery(null).brightness(null)
                .weight(null).os("Windows 11 Home").gamut(null).build();
        PurchaseCheck check = engine.check(needs, target, List.of(), TestSupport.NOW);
        assertThat(check.unknowns()).extracting(Note::code)
                .contains("WEIGHT_UNKNOWN", "SCREEN_UNKNOWN", "BATTERY_UNKNOWN", "BRIGHTNESS_UNKNOWN")
                .doesNotContain("COLOR_UNKNOWN", "GPU_UNKNOWN", "TGP_UNKNOWN");
        assertThat(check.sellerQuestions()).hasSize(check.unknowns().size());

        LaptopOffer bareDocument = TestSupport.offer(0).affiliateUrl(null).sourceProductUrl(null)
                .cpu("125U").gpu(null).storage(null).ram(16).screen(14).battery(60.0)
                .brightness(400).ramUpgradeable(null).os(null).weight(null).gamut(null).build();
        PurchaseCheck documentCheck = engine.check(needs, bareDocument, List.of(), TestSupport.NOW);
        assertThat(documentCheck.unknowns()).extracting(Note::code)
                .contains("RAM_UPGRADE_UNKNOWN", "OS_UNKNOWN", "WEIGHT_UNKNOWN")
                .doesNotContain("GPU_UNKNOWN", "STORAGE_UNKNOWN", "COLOR_UNKNOWN");

        BuyerNeeds photoNeeds = fullNeeds(Purpose.PHOTO_DESIGN, Set.of(), Carry.HOME);
        LaptopOffer noGamut = TestSupport.offer(0).affiliateUrl(null).sourceProductUrl(null)
                .cpu("125U").gpu("Intel Graphics").storage(512).ram(16).screen(14).battery(60.0)
                .brightness(400).ramUpgradeable(true).os("Windows 11 Home").weight(1.4).gamut(null).build();
        PurchaseCheck photoCheck = engine.check(photoNeeds, noGamut, List.of(), TestSupport.NOW);
        assertThat(photoCheck.unknowns()).extracting(Note::code).contains("COLOR_UNKNOWN");
        assertThat(photoCheck.sellerQuestions()).hasSize(photoCheck.unknowns().size());
    }
}
