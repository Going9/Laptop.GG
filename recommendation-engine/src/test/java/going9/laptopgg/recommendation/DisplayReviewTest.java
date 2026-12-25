package going9.laptopgg.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class DisplayReviewTest {
    private final RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());

    private static BuyerNeeds needs(
            Purpose primary, Set<Purpose> secondary, Carry carry, boolean license
    ) {
        return new BuyerNeeds(2_000_000, primary, secondary, carry, EnumSet.allOf(OsChoice.class),
                license, Priority.BALANCED, false, Constraints.none(), Constraints.none());
    }

    @Test
    void tierDifferencesNamePartsAndUseStepOrLargeWording() {
        LaptopOffer base = TestSupport.offer(1).cpu("125U").gpu("RTX 5060").build();
        LaptopOffer higher = TestSupport.offer(2).cpu("255H").gpu("RTX 5070").build();
        List<Difference> up = engine.compare(base, higher);
        assertThat(up).filteredOn(d -> d.field().equals("gpuTier")).singleElement()
                .extracting(Difference::text)
                .isEqualTo("그래픽 성능이 한 단계 높아요(RTX 5060 → RTX 5070).");
        assertThat(up).filteredOn(d -> d.field().equals("cpuTier")).singleElement()
                .extracting(Difference::text)
                .isEqualTo("처리 속도가 한 단계 빨라요(125U → 255H).");

        LaptopOffer muchLower = TestSupport.offer(3).cpu("N100").gpu("RTX 3050").build();
        List<Difference> bigUp = engine.compare(muchLower, higher);
        assertThat(bigUp).filteredOn(d -> d.field().equals("gpuTier")).singleElement()
                .extracting(Difference::text)
                .isEqualTo("그래픽 성능이 크게 높아요(RTX 3050 → RTX 5070).");
        assertThat(bigUp).filteredOn(d -> d.field().equals("cpuTier")).singleElement()
                .extracting(Difference::text)
                .isEqualTo("처리 속도가 크게 빨라요(N100 → 255H).");

        List<Difference> down = engine.compare(higher, base);
        assertThat(down).filteredOn(d -> d.field().equals("gpuTier")).singleElement()
                .extracting(Difference::text)
                .isEqualTo("그래픽 성능이 한 단계 낮아요(RTX 5070 → RTX 5060).");
        assertThat(down).filteredOn(d -> d.field().equals("cpuTier")).singleElement()
                .extracting(Difference::text)
                .isEqualTo("처리 속도가 한 단계 느려요(255H → 125U).");

        List<Difference> bigDown = engine.compare(higher, muchLower);
        assertThat(bigDown).filteredOn(d -> d.field().equals("gpuTier")).singleElement()
                .extracting(Difference::text)
                .isEqualTo("그래픽 성능이 크게 낮아요(RTX 5070 → RTX 3050).");
        assertThat(bigDown).filteredOn(d -> d.field().equals("cpuTier")).singleElement()
                .extracting(Difference::text)
                .isEqualTo("처리 속도가 크게 느려요(255H → N100).");
    }

    @Test
    void wideGamutReasonOnlyAppearsForPhotoOrVideoPurposes() {
        LaptopOffer offer = TestSupport.offer(1).cpu("255H").gpu("RTX5060").ram(32)
                .storage(1000).weight(1.4).battery(60.0).os("freedos").gamut("sRGB 100%").build();

        Pick document = engine.recommend(
                needs(Purpose.DOCUMENT, Set.of(), Carry.HOME, false), List.of(offer), TestSupport.NOW)
                .economical().orElseThrow();
        assertThat(document.reasons()).extracting(Note::code).doesNotContain("COLOR_GAMUT_OK");

        LaptopOffer photoOffer = TestSupport.offer(2).cpu("255H").gpu("Intel Graphics").ram(16)
                .storage(512).weight(1.4).battery(60.0).os("freedos").gamut("sRGB 100%").build();
        Pick photo = engine.recommend(
                needs(Purpose.PHOTO_DESIGN, Set.of(), Carry.HOME, false),
                List.of(photoOffer), TestSupport.NOW)
                .economical().orElseThrow();
        assertThat(photo.reasons()).extracting(Note::code).contains("COLOR_GAMUT_OK");

        Pick video = engine.recommend(
                needs(Purpose.VIDEO_EDIT, Set.of(), Carry.HOME, false), List.of(offer), TestSupport.NOW)
                .economical().orElseThrow();
        assertThat(video.reasons()).extracting(Note::code).contains("COLOR_GAMUT_OK");

        BuyerNeeds documentWithVideo = needs(Purpose.DOCUMENT, Set.of(Purpose.VIDEO_EDIT), Carry.HOME, false);
        LaptopOffer videoPossible = TestSupport.offer(2).cpu("125U").gpu("Radeon 680M").ram(16)
                .storage(null).weight(1.4).battery(60.0).os("freedos").gamut("sRGB 100%").build();
        Pick secondaryVideo = engine.recommend(documentWithVideo, List.of(videoPossible), TestSupport.NOW)
                .economical().orElseThrow();
        assertThat(secondaryVideo.reasons()).extracting(Note::code).contains("COLOR_GAMUT_OK");
    }

    @Test
    void generalCautionsReuseWordingAndCapAtSix() {
        LaptopOffer manyIssues = TestSupport.offer(1).cpuManufacturer("퀄컴").cpu("Snapdragon X")
                .gpu("Adreno").ram(8).ramUpgradeable(false).storage(256).brightness(299)
                .gamut("sRGB 94.9%").weight(2.0).os("freedos").build();
        List<Note> cautions = engine.generalCautions(manyIssues);
        assertThat(cautions).hasSize(6);
        assertThat(cautions).extracting(Note::code).containsExactly(
                "WINDOWS_PURCHASE_REQUIRED", "RAM_LOW", "RAM_UPGRADE_FIXED",
                "STORAGE_LOW", "BRIGHTNESS_LOW", "SRGB_LOW");
        assertThat(cautions).extracting(Note::text).contains(
                "윈도우가 포함되지 않아 별도로 구매해 설치해야 해요.",
                "RAM이 8GB라 여러 프로그램을 함께 켜면 부족할 수 있어요.",
                "RAM을 나중에 늘릴 수 없어요.",
                "저장 공간이 256GB라 사진·게임이 많으면 부족할 수 있어요.",
                "밝은 곳에서는 화면이 어둡게 보일 수 있어요.",
                "색 표현 범위가 좁아 사진 색을 맞추는 작업에는 맞지 않아요.");

        LaptopOffer clean = TestSupport.offer(2).cpu("255H").gpu("Intel Graphics").ram(16)
                .ramUpgradeable(true).storage(512).brightness(300).gamut("sRGB 95%").weight(1.99)
                .os("Windows 11 Home").build();
        assertThat(engine.generalCautions(clean)).isEmpty();

        LaptopOffer snap = TestSupport.offer(3).cpuManufacturer("퀄컴").cpu("Snapdragon X")
                .gpu("Adreno").os("Windows 11 Home").build();
        assertThat(engine.generalCautions(snap)).extracting(Note::text)
                .containsExactly("일부 보안 프로그램·프린터·게임이 동작하지 않을 수 있어 "
                        + "쓰는 프로그램을 먼저 확인하세요.");

        LaptopOffer mac = TestSupport.offer(4).cpuManufacturer("애플(ARM)").cpu("M5")
                .gpu("10코어").os("macOS Tahoe").build();
        assertThat(engine.generalCautions(mac)).extracting(Note::text)
                .containsExactly("윈도우 전용 프로그램은 바로 쓸 수 없어요.");
    }

    @Test
    void recommendationExposesDominantAlternativeBenefit() {
        LaptopOffer gameBase = TestSupport.offer(1).price(1_000_000).cpu("125U")
                .gpu("Radeon 680M").ram(16).storage(512).build();
        LaptopOffer gameBetter = TestSupport.offer(2).price(1_200_000).cpu("125U")
                .gpu("RTX4060").ram(16).storage(512).build();
        Recommendation game = engine.recommend(
                needs(Purpose.LIGHT_GAME, Set.of(), Carry.HOME, false),
                List.of(gameBase, gameBetter), TestSupport.NOW);
        assertThat(game.alternative()).isPresent();
        assertThat(game.alternativeBenefit()).contains(BenefitKind.GPU);

        LaptopOffer freedos = TestSupport.offer(1).price(1_000_000).cpu("125U")
                .ram(16).storage(512).os("freedos").build();
        LaptopOffer windows = TestSupport.offer(2).price(1_200_000).cpu("125U")
                .ram(16).storage(512).os("Windows 11 Home").build();
        Recommendation windowsPick = engine.recommend(
                needs(Purpose.DOCUMENT, Set.of(), Carry.HOME, true),
                List.of(freedos, windows), TestSupport.NOW);
        assertThat(windowsPick.alternative()).isPresent();
        assertThat(windowsPick.alternativeBenefit()).contains(BenefitKind.WINDOWS);

        LaptopOffer heavy = TestSupport.offer(1).price(1_000_000).cpu("120U")
                .weight(1.6).ram(16).storage(512).build();
        LaptopOffer light = TestSupport.offer(2).price(1_200_000).cpu("120U")
                .weight(1.4).ram(16).storage(512).build();
        Recommendation lightPick = engine.recommend(
                needs(Purpose.DOCUMENT, Set.of(), Carry.DAILY, false),
                List.of(heavy, light), TestSupport.NOW);
        assertThat(lightPick.alternative()).isPresent();
        assertThat(lightPick.alternativeBenefit()).contains(BenefitKind.WEIGHT);
    }
}
