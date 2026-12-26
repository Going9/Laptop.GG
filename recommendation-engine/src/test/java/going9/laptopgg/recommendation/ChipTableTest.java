package going9.laptopgg.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class ChipTableTest {
    private final RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());

    static Stream<Arguments> cpuTiers() {
        return Stream.of(
                Arguments.of("인텔", "N100", 1),
                Arguments.of("Intel", "Core 3 100U", 1),
                Arguments.of("인텔", "i5-1334U", 2),
                Arguments.of("인텔", "1334U", 2),
                Arguments.of("인텔", "120U", 2),
                Arguments.of("인텔", "150U", 2),
                Arguments.of("인텔", "115U", 2),
                Arguments.of("인텔", "Core 5 320", 2),
                Arguments.of("인텔", "Intel Core 5 320", 2),
                Arguments.of("인텔", "125U", 3),
                Arguments.of("인텔", "Intel Core Ultra 5 125U", 3),
                Arguments.of("인텔", "255U", 3),
                Arguments.of("인텔", "Intel Core Ultra 7 255U", 3),
                Arguments.of("인텔", "226V", 3),
                Arguments.of("인텔", "258V", 3),
                Arguments.of("인텔", "322", 3),
                Arguments.of("인텔", "325", 3),
                Arguments.of("인텔", "355", 3),
                Arguments.of("인텔", "125H", 4),
                Arguments.of("인텔", "210H", 4),
                Arguments.of("인텔", "240H", 4),
                Arguments.of("인텔", "Intel Core 7 240H", 4),
                Arguments.of("인텔", "255H", 4),
                Arguments.of("인텔", "356H", 4),
                Arguments.of("인텔", "Intel Core Ultra 7 356H", 4),
                Arguments.of("인텔", "358H", 4),
                Arguments.of("인텔", "Intel Core Ultra X7 358H", 4),
                Arguments.of("인텔", "368H", 4),
                Arguments.of("인텔", "386H", 4),
                Arguments.of("인텔", "Intel Core Ultra 9 386H", 4),
                Arguments.of("인텔", "388H", 4),
                Arguments.of("인텔", "285H", 5),
                Arguments.of("인텔", "Intel Core Ultra 9 285H", 5),
                Arguments.of("인텔", "i7-13645HX", 5),
                Arguments.of("인텔", "Intel Core i7-13645HX", 5),
                Arguments.of("인텔", "i7-14650HX", 5),
                Arguments.of("인텔", "Core i7-14650HX", 5),
                Arguments.of("AMD", "7730U", 2),
                Arguments.of("AMD", "Ryzen 7730U", 2),
                Arguments.of("AMD", "Ryzen 5 125", 2),
                Arguments.of("AMD", "AMD Ryzen 5 125", 2),
                Arguments.of("AMD", "7535HS", 3),
                Arguments.of("AMD", "Ryzen 7535HS", 3),
                Arguments.of("AMD", "Ryzen 7 170", 3),
                Arguments.of("AMD", "Ryzen 7 220", 3),
                Arguments.of("AMD", "Ryzen 7 230", 3),
                Arguments.of("AMD", "340", 3),
                Arguments.of("AMD", "Ryzen AI 7 340", 3),
                Arguments.of("AMD", "430", 3),
                Arguments.of("AMD", "435", 3),
                Arguments.of("AMD", "7840U", 4),
                Arguments.of("AMD", "250", 4),
                Arguments.of("AMD", "Ryzen 7 250", 4),
                Arguments.of("AMD", "AMD Ryzen 7 250", 4),
                Arguments.of("AMD", "260", 4),
                Arguments.of("AMD", "350", 4),
                Arguments.of("AMD", "Ryzen AI 7 350", 4),
                Arguments.of("AMD", "445", 4),
                Arguments.of("AMD", "AMD Ryzen AI 7 445", 4),
                Arguments.of("AMD", "450", 4),
                Arguments.of("AMD", "8940HX", 5),
                Arguments.of("AMD", "AMD Ryzen 9 8940HX", 5),
                Arguments.of("AMD", "HX 370", 5),
                Arguments.of("AMD", "370", 5),
                Arguments.of("AMD", "Ryzen AI 9 HX 370", 5),
                Arguments.of("퀄컴", "Snapdragon X", 3),
                Arguments.of("Qualcomm", "Qualcomm Snapdragon X X1-26-100", 3),
                Arguments.of("퀄컴", "X1-26-100", 3),
                Arguments.of("퀄컴", "Snapdragon X Elite", 3),
                Arguments.of("애플(ARM)", "M5", 4),
                Arguments.of("Apple", "Apple M5", 4),
                Arguments.of("애플(ARM)", "M4", 4),
                Arguments.of("애플(ARM)", "M5 PRO", 5),
                Arguments.of("애플(ARM)", "M5 Pro", 5),
                Arguments.of("애플(ARM)", "M4 MAX", 5),
                Arguments.of("애플(ARM)", "M4 Pro", 5),
                Arguments.of("Apple", "Apple M5 Pro", 5),
                Arguments.of("애플(ARM)", "A18 Pro", 2),
                Arguments.of("Apple", "Apple A18 Pro", 2),
                Arguments.of("애플(ARM)", "A18 프로", 2),
                Arguments.of("Apple", "A18Pro", 2),
                Arguments.of(null, "A18 Pro", 2),
                Arguments.of("", "A18 Pro", 2));
    }

    @ParameterizedTest
    @MethodSource("cpuTiers")
    void classifiesCpuTable(String maker, String cpu, int expectedTier) {
        Integer tier = engine.assess(TestSupport.offer(1).cpuManufacturer(maker).cpu(cpu).build()).cpuTier();
        assertThat(tier).as(maker + " / " + cpu).isEqualTo(expectedTier);
    }

    static Stream<Arguments> unknownCpus() {
        return Stream.of(
                Arguments.of("인텔", "N999"),
                Arguments.of("인텔", "Core 9 999H"),
                Arguments.of("AMD", "Ryzen 5 9999"),
                Arguments.of("AMD", "999"),
                Arguments.of("퀄컴", "Snapdragon 8cx"),
                Arguments.of("애플(ARM)", "M9"),
                Arguments.of("애플(ARM)", "A18"),
                Arguments.of("Apple", "A17 Pro"),
                Arguments.of("Apple", "A19 Pro"),
                Arguments.of(null, "A18"),
                Arguments.of(null, "A17 Pro"),
                Arguments.of(null, "A19 Pro"),
                Arguments.of("인텔", null),
                Arguments.of("인텔", ""));
    }

    @ParameterizedTest
    @MethodSource("unknownCpus")
    void unknownCpuGivesNullTier(String maker, String cpu) {
        LaptopOffer offer = TestSupport.offer(1).cpuManufacturer(maker).cpu(cpu).build();
        assertThat(engine.assess(offer).cpuTier()).isNull();
    }

    @Test
    void numericModelNeedsManufacturer() {
        assertThat(Chips.cpuTier("AMD", "350")).isEqualTo(4);
        assertThat(Chips.cpuTier("인텔", "350")).isEqualTo(2);
        assertThat(Chips.cpuTier(null, "350")).isNull();
        assertThat(Chips.cpuTier("AMD", "340")).isEqualTo(3);
    }

    static Stream<Arguments> gpuTiers() {
        return Stream.of(
                Arguments.of("Intel Graphics", 0),
                Arguments.of("Iris Xe", 0),
                Arguments.of("Radeon Graphics", 0),
                Arguments.of("AMD Radeon Graphics", 0),
                Arguments.of("Arc", 0),
                Arguments.of("Intel Arc Graphics", 0),
                Arguments.of("Radeon 680M", 1),
                Arguments.of("Radeon 740M", 1),
                Arguments.of("Radeon 760M", 1),
                Arguments.of("Radeon 780M", 1),
                Arguments.of("Radeon 840M", 1),
                Arguments.of("Radeon 860M", 1),
                Arguments.of("Radeon 890M", 1),
                Arguments.of("Arc 130V", 1),
                Arguments.of("Arc 140V", 1),
                Arguments.of("Arc 140T", 1),
                Arguments.of("Arc 130T", 1),
                Arguments.of("Intel Arc 130T", 1),
                Arguments.of("Arc 7코어", 1),
                Arguments.of("Arc 8코어", 1),
                Arguments.of("Arc 7-Core", 1),
                Arguments.of("Arc 8-Core", 1),
                Arguments.of("Adreno", 1),
                Arguments.of("Qualcomm Adreno", 1),
                Arguments.of("Adreno (1.7 TFLOPS)", 1),
                Arguments.of("Arc B370", 2),
                Arguments.of("Arc B390", 2),
                Arguments.of("Intel Arc B390", 2),
                Arguments.of("RTX 2050", 2),
                Arguments.of("RTX3050", 2),
                Arguments.of("RTX 3050 Ti", 2),
                Arguments.of("RTX4050", 3),
                Arguments.of("RTX 4050", 3),
                Arguments.of("RTX5050", 3),
                Arguments.of("RTX 5050", 3),
                Arguments.of("RTX4060", 4),
                Arguments.of("RTX 5060", 4),
                Arguments.of("RTX4070", 4),
                Arguments.of("RTX5070", 5),
                Arguments.of("RTX 5070", 5),
                Arguments.of("RTX 5070 Ti", 6),
                Arguments.of("RTX5070TI", 6),
                Arguments.of("RTX 4080", 6),
                Arguments.of("RTX4090", 6),
                Arguments.of("RTX 5080", 6),
                Arguments.of("RTX 5090", 6));
    }

    @ParameterizedTest
    @MethodSource("gpuTiers")
    void classifiesGpuTable(String gpu, int expectedTier) {
        assertThat(engine.assess(TestSupport.offer(1).gpu(gpu).build()).gpuTier()).isEqualTo(expectedTier);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Mystery Graphics", "GTX 1660", "RTX 3090"})
    void unknownGpuGivesNullTier(String gpu) {
        assertThat(engine.assess(TestSupport.offer(1).gpu(gpu).build()).gpuTier()).isNull();
    }

    @Test
    void appleGpuIsDerivedFromCpu() {
        RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer("애플(ARM)")
                .cpu("M5").gpu("10코어").build()).gpuTier()).isEqualTo(1);
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer("애플(ARM)")
                .cpu("M5").gpu("Apple M5 8코어 GPU").build()).gpuTier()).isEqualTo(1);
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer("애플(ARM)")
                .cpu("M5 PRO").gpu("20코어").build()).gpuTier()).isEqualTo(2);
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer("Apple")
                .cpu("Apple M5").gpu("16core").build()).gpuTier()).isEqualTo(1);
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer("Apple")
                .cpu("Apple M4 Pro").gpu("Apple M4 Pro 20코어 GPU").build()).gpuTier()).isEqualTo(2);
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer("애플(ARM)")
                .cpu(null).gpu("5코어").build()).gpuTier()).isNull();
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer("AMD")
                .cpu("350").gpu("10코어").build()).gpuTier()).isNull();
    }

    @Test
    void appleA18ProGpuIsTierOneAcrossGpuWording() {
        for (String gpu : List.of("5코어 GPU", "Apple A18 Pro 5코어 GPU", "Apple 5-core GPU")) {
            assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer("Apple")
                    .cpu("Apple A18 Pro").gpu(gpu).build()).gpuTier())
                    .as(gpu).isEqualTo(1);
            assertThat(engine.assess(TestSupport.offer(2).cpuManufacturer(null)
                    .cpu("A18 Pro").gpu(gpu).build()).gpuTier())
                    .as("missing maker / " + gpu).isEqualTo(1);
            assertThat(engine.assess(TestSupport.offer(3).cpuManufacturer("애플(ARM)")
                    .cpu("A18 프로").gpu(gpu).build()).gpuTier())
                    .as("korean suffix / " + gpu).isEqualTo(1);
        }
    }

    @Test
    void appleA18ProFitIsDocumentPossibleAndOthersInsufficient() {
        for (int storage : List.of(256, 512)) {
            LaptopOffer offer = TestSupport.offer(1).cpuManufacturer("Apple")
                    .cpu("Apple A18 Pro").gpu("5코어 GPU").os("macOS Tahoe")
                    .ram(8).storage(storage).weight(1.23).screen(13).build();
            Assessment assessment = engine.assess(offer);
            assertThat(assessment.cpuTier()).isEqualTo(2);
            assertThat(assessment.gpuTier()).isEqualTo(1);
            assertThat(assessment.fits().get(Purpose.DOCUMENT)).isEqualTo(Fit.POSSIBLE);
            for (Purpose purpose : List.of(Purpose.CODING, Purpose.PHOTO_DESIGN,
                    Purpose.VIDEO_EDIT, Purpose.LIGHT_GAME, Purpose.HEAVY_GAME, Purpose.CAD_3D)) {
                assertThat(assessment.fits().get(purpose))
                        .as(purpose + " / storage " + storage)
                        .isEqualTo(Fit.INSUFFICIENT);
            }
        }
    }

    @Test
    void allCatalogChipsAreRecognized() {
        List<LaptopOffer> catalog = TestSupport.catalog();
        assertThat(catalog).hasSize(101);
        for (LaptopOffer offer : catalog) {
            Assessment assessment = engine.assess(offer);
            if (offer.cpu() != null && !offer.cpu().isBlank()) {
                assertThat(assessment.cpuTier()).as("cpu of " + offer.id() + " " + offer.cpu())
                        .isNotNull();
                assertThat(assessment.gpuTier()).as("gpu of " + offer.id() + " " + offer.gpu())
                        .isNotNull();
            } else {
                assertThat(offer.id()).isEqualTo(2799);
                assertThat(assessment.cpuTier()).isNull();
                assertThat(assessment.gpuTier()).isNull();
            }
        }
    }

    @Test
    void catalogHeldOffersAreFlagged() {
        Assessment weightHeld = engine.assess(TestSupport.catalogOffer(6518));
        assertThat(weightHeld.specIssues()).isNotEmpty();
        assertThat(weightHeld.specIssues().get(0)).contains("0.512");
        Assessment comboHeld = engine.assess(TestSupport.catalogOffer(8627));
        assertThat(comboHeld.specIssues()).isNotEmpty();
        assertThat(comboHeld.specIssues().get(0)).contains("356H").contains("B390");
        for (LaptopOffer offer : TestSupport.catalog()) {
            if (offer.id() != 6518 && offer.id() != 8627) {
                assertThat(engine.assess(offer).specIssues()).as("spec of " + offer.id()).isEmpty();
            }
        }
        BuyerNeeds needs = new BuyerNeeds(6_000_000, Purpose.CODING, java.util.Set.of(),
                Carry.HOME, java.util.EnumSet.allOf(OsChoice.class), false, Priority.BALANCED,
                false, Constraints.none(), Constraints.none());
        Recommendation recommendation = engine.recommend(needs, TestSupport.catalog(), TestSupport.NOW);
        assertThat(recommendation.economical()).isNotEmpty();
        assertThat(recommendation.economical().get().offer().id()).isNotIn(6518L, 8627L);
        assertThat(recommendation.excluded().getOrDefault(Exclusion.SPEC_HELD, 0))
                .isGreaterThanOrEqualTo(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "sRGB 97.9%, DCI-P3 72.2%",
            "DCI-P3 99% (일반값), DCI-P3 ≥95%",
            "DCI-P3 100%",
            "DCI-P3 100% (일반값)",
            "DCI-P3 100%, sRGB 100%",
            "sRGB 95%",
            "sRGB 97,9%",
            "DCI-P3 90%",
            "sRGB 100%, NTSC 72%, Adobe RGB 75.35%"
    })
    void gamutCoverageMeetsPhotoDesign(String gamut) {
        LaptopOffer offer = photoOffer(gamut);
        assertThat(engine.assess(offer).fits().get(Purpose.PHOTO_DESIGN)).isEqualTo(Fit.SUFFICIENT);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {
            "",
            "DCI-P3 120% 컬러 볼륨 (커버리지 아님)",
            "DCI-P3 100% (커버리지 아님), sRGB 100% (커버리지 아님)",
            "DCI-P3",
            "P3 (비율 미공개)",
            "sRGB",
            "NTSC 45%",
            "sRGB 62.5%",
            "DCI-P3 89.9%",
            "sRGB 94.9%",
            "DCI-P3 72.2%"
    })
    void gamutWithoutCoverageCapsPhotoDesignAtPossible(String gamut) {
        LaptopOffer offer = photoOffer(gamut);
        assertThat(engine.assess(offer).fits().get(Purpose.PHOTO_DESIGN)).isEqualTo(Fit.POSSIBLE);
    }

    private static LaptopOffer photoOffer(String gamut) {
        return TestSupport.offer(1).cpu("125U").ram(16).storage(512).gamut(gamut).build();
    }

    @ParameterizedTest
    @CsvSource({
            "macOS Tahoe,MACOS",
            "macOS,MACOS",
            "MACOS 15,MACOS",
            "freedos,NONE",
            "Free DOS,NONE",
            "프리도스,NONE",
            "윈도우 미포함,NONE",
            "리눅스,NONE",
            "Linux,NONE",
            "윈도우11홈,WINDOWS",
            "Windows 11 Home,WINDOWS",
            "Windows 11 Pro,WINDOWS",
            "윈도우11(설치),WINDOWS",
            "ChromeOS,UNKNOWN",
            "기타,UNKNOWN"
    })
    void parsesOperatingSystemStrings(String raw, OsKind expected) {
        assertThat(OsKind.parse(raw)).isEqualTo(expected);
    }

    @Test
    void nullOperatingSystemIsUnknown() {
        assertThat(OsKind.parse(null)).isEqualTo(OsKind.UNKNOWN);
        assertThat(OsKind.parse("   ")).isEqualTo(OsKind.UNKNOWN);
    }
}
