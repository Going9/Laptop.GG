package going9.laptopgg.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class FitAndSpecBoundaryTest {
    private final RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());

    static Stream<Arguments> fitCases() {
        return Stream.of(
                // DOCUMENT
                Arguments.of("DOCUMENT", "120U", 16, 256, "Intel Graphics", null, "Windows 11 Home", 14, Fit.SUFFICIENT),
                Arguments.of("DOCUMENT", "120U", 8, 256, "Intel Graphics", null, "Windows 11 Home", 14, Fit.POSSIBLE),
                Arguments.of("DOCUMENT", "N100", 8, 256, "Intel Graphics", null, "Windows 11 Home", 14, Fit.POSSIBLE),
                Arguments.of("DOCUMENT", "N100", 7, 256, "Intel Graphics", null, "Windows 11 Home", 14, Fit.INSUFFICIENT),
                Arguments.of("DOCUMENT", null, 16, 256, "Intel Graphics", null, "Windows 11 Home", 14, Fit.UNKNOWN),
                Arguments.of("DOCUMENT", "N100", 4, 256, "Intel Graphics", null, "Windows 11 Home", 14, Fit.INSUFFICIENT),
                // CODING
                Arguments.of("CODING", "125U", 16, 512, "Intel Graphics", null, "Windows 11 Home", 14, Fit.SUFFICIENT),
                Arguments.of("CODING", "120U", 16, 512, "Intel Graphics", null, "Windows 11 Home", 14, Fit.POSSIBLE),
                Arguments.of("CODING", "125U", 15, 512, "Intel Graphics", null, "Windows 11 Home", 14, Fit.INSUFFICIENT),
                Arguments.of("CODING", "125U", 16, 256, "Intel Graphics", null, "Windows 11 Home", 14, Fit.POSSIBLE),
                Arguments.of("CODING", "125U", 16, null, "Intel Graphics", null, "Windows 11 Home", 14, Fit.POSSIBLE),
                // PHOTO_DESIGN
                Arguments.of("PHOTO_DESIGN", "125U", 16, 512, "Intel Graphics", null, "Windows 11 Home", 14, Fit.SUFFICIENT),
                Arguments.of("PHOTO_DESIGN", "125U", 16, 256, "Intel Graphics", null, "Windows 11 Home", 14, Fit.POSSIBLE),
                Arguments.of("PHOTO_DESIGN", "120U", 16, 512, "Intel Graphics", null, "Windows 11 Home", 14, Fit.INSUFFICIENT),
                Arguments.of("PHOTO_DESIGN", null, 16, 512, "Intel Graphics", null, "Windows 11 Home", 14, Fit.UNKNOWN),
                // VIDEO_EDIT
                Arguments.of("VIDEO_EDIT", "255H", 32, 1024, "RTX5060", null, "Windows 11 Home", 14, Fit.SUFFICIENT),
                Arguments.of("VIDEO_EDIT", "255H", 32, 1024, "RTX3050", null, "Windows 11 Home", 14, Fit.POSSIBLE),
                Arguments.of("VIDEO_EDIT", "255H", 32, 512, "RTX5060", null, "Windows 11 Home", 14, Fit.POSSIBLE),
                Arguments.of("VIDEO_EDIT", "125U", 16, 512, "RTX3050", null, "Windows 11 Home", 14, Fit.POSSIBLE),
                Arguments.of("VIDEO_EDIT", "125U", 16, 512, "Intel Graphics", null, "Windows 11 Home", 14, Fit.INSUFFICIENT),
                // LIGHT_GAME
                Arguments.of("LIGHT_GAME", "125U", 16, 512, "Radeon 680M", null, "Windows 11 Home", 14, Fit.SUFFICIENT),
                Arguments.of("LIGHT_GAME", "125U", 16, 512, "Intel Graphics", null, "Windows 11 Home", 14, Fit.POSSIBLE),
                Arguments.of("LIGHT_GAME", "120U", 8, 512, "Intel Graphics", null, "Windows 11 Home", 14, Fit.POSSIBLE),
                Arguments.of("LIGHT_GAME", "N100", 8, 512, "Intel Graphics", null, "Windows 11 Home", 14, Fit.INSUFFICIENT),
                Arguments.of("LIGHT_GAME", "125U", 16, 512, null, null, "Windows 11 Home", 14, Fit.UNKNOWN),
                // HEAVY_GAME
                Arguments.of("HEAVY_GAME", "255H", 16, 512, "RTX5060", 90, "Windows 11 Home", 14, Fit.SUFFICIENT),
                Arguments.of("HEAVY_GAME", "255H", 16, 512, "RTX4050", 60, "Windows 11 Home", 14, Fit.POSSIBLE),
                Arguments.of("HEAVY_GAME", "255H", 15, 512, "RTX5060", 90, "Windows 11 Home", 14, Fit.INSUFFICIENT),
                Arguments.of("HEAVY_GAME", "255H", 16, 512, "RTX5060", 50, "Windows 11 Home", 14, Fit.POSSIBLE),
                Arguments.of("HEAVY_GAME", "255H", 16, 512, "RTX4050", 59, "Windows 11 Home", 14, Fit.INSUFFICIENT),
                Arguments.of("HEAVY_GAME", "255H", 16, 512, "RTX4050", 0, "Windows 11 Home", 14, Fit.POSSIBLE),
                // CAD_3D
                Arguments.of("CAD_3D", "255H", 32, 512, "RTX5060", 90, "Windows 11 Home", 14, Fit.SUFFICIENT),
                Arguments.of("CAD_3D", "125U", 16, 512, "RTX4050", 90, "Windows 11 Home", 14, Fit.POSSIBLE),
                Arguments.of("CAD_3D", "255H", 32, 512, "RTX3050", 90, "Windows 11 Home", 14, Fit.INSUFFICIENT));
    }

    @ParameterizedTest(name = "{0} cpu={1} ram={2} storage={3} gpu={4} tgp={5} -> {8}")
    @MethodSource("fitCases")
    void purposeFitBoundaries(
            String purpose, String cpu, Integer ram, Integer storage, String gpu, Integer tgp,
            String os, Integer screen, Fit expected
    ) {
        LaptopOffer offer = TestSupport.offer(1)
                .cpu(cpu).ram(ram).storage(storage).gpu(gpu).tgp(tgp).os(os).screen(screen)
                .build();
        assertThat(engine.assess(offer).fits().get(Purpose.valueOf(purpose))).isEqualTo(expected);
    }

    @Test
    void macVideoEditUsesSpecialSufficientRule() {
        LaptopOffer sufficient = TestSupport.offer(1).cpuManufacturer("애플(ARM)").cpu("M5")
                .gpu("10코어").os("macOS Tahoe").ram(24).storage(256).build();
        assertThat(engine.assess(sufficient).fits().get(Purpose.VIDEO_EDIT)).isEqualTo(Fit.SUFFICIENT);

        LaptopOffer possible = TestSupport.offer(1).cpuManufacturer("애플(ARM)").cpu("M5")
                .gpu("10코어").os("macOS Tahoe").ram(23).storage(256).build();
        assertThat(engine.assess(possible).fits().get(Purpose.VIDEO_EDIT)).isEqualTo(Fit.POSSIBLE);

        LaptopOffer possible16 = TestSupport.offer(1).cpuManufacturer("애플(ARM)").cpu("M5")
                .gpu("10코어").os("macOS Tahoe").ram(16).storage(256).build();
        assertThat(engine.assess(possible16).fits().get(Purpose.VIDEO_EDIT)).isEqualTo(Fit.POSSIBLE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Radeon 840M", "Radeon 890M", "Arc 140V", "Adreno"})
    void nonMacVideoEditRequiresGpuTierTwoEvenWithEnoughCpuAndRam(String gpu) {
        LaptopOffer offer = "Adreno".equals(gpu)
                ? TestSupport.offer(1).cpuManufacturer("퀄컴").cpu("Snapdragon X").gpu(gpu)
                .ram(32).storage(1024).build()
                : TestSupport.offer(1).cpu("255H").gpu(gpu).ram(32).storage(1024).build();
        assertThat(engine.assess(offer).fits().get(Purpose.VIDEO_EDIT)).isEqualTo(Fit.INSUFFICIENT);
    }

    @Test
    void nonMacVideoEditAllowsGpuTierTwoAsPossible() {
        LaptopOffer arc = TestSupport.offer(1).cpu("358H").gpu("Arc B390")
                .ram(16).storage(512).build();
        assertThat(engine.assess(arc).fits().get(Purpose.VIDEO_EDIT)).isEqualTo(Fit.POSSIBLE);

        LaptopOffer rtx3050 = TestSupport.offer(2).cpu("255H").gpu("RTX3050")
                .ram(16).storage(512).build();
        assertThat(engine.assess(rtx3050).fits().get(Purpose.VIDEO_EDIT)).isEqualTo(Fit.POSSIBLE);
    }

    @Test
    void videoEditWithUnknownGpuIsUnknown() {
        LaptopOffer missing = TestSupport.offer(1).cpu("255H").gpu(null).ram(32).storage(1024).build();
        assertThat(engine.assess(missing).fits().get(Purpose.VIDEO_EDIT)).isEqualTo(Fit.UNKNOWN);

        LaptopOffer unknown = TestSupport.offer(1).cpu("255H").gpu("Mystery GPU")
                .ram(32).storage(1024).build();
        assertThat(engine.assess(unknown).fits().get(Purpose.VIDEO_EDIT)).isEqualTo(Fit.UNKNOWN);
    }

    @ParameterizedTest
    @ValueSource(strings = {"LIGHT_GAME", "HEAVY_GAME", "CAD_3D"})
    void macAndSnapdragonAreInsufficientForGamesAndCad(String purpose) {
        LaptopOffer mac = TestSupport.offer(1).cpuManufacturer("애플(ARM)").cpu("M5 PRO")
                .gpu("20코어").os("macOS Tahoe").ram(32).build();
        LaptopOffer snap = TestSupport.offer(2).cpuManufacturer("퀄컴").cpu("Snapdragon X")
                .gpu("Adreno").os("Windows 11 Home").ram(32).build();
        assertThat(engine.assess(mac).fits().get(Purpose.valueOf(purpose))).isEqualTo(Fit.INSUFFICIENT);
        assertThat(engine.assess(snap).fits().get(Purpose.valueOf(purpose))).isEqualTo(Fit.INSUFFICIENT);
    }

    @ParameterizedTest
    @CsvSource({
            "13,0.7,false", "13,1.9,false", "13,0.699,true", "13,1.901,true",
            "14,0.75,false", "14,2.3,false", "14,0.749,true", "14,2.301,true",
            "15,0.95,false", "15,3.6,false", "15,0.949,true", "15,3.601,true",
            "16,0.95,false", "16,3.6,false", "16,0.949,true", "16,3.601,true",
            "16,3.4,false", "16,3.7,true",
            "17,1.2,false", "17,4.5,false", "17,1.199,true", "17,4.501,true",
            "18,1.2,false", "18,4.5,false", "18,1.199,true", "18,4.501,true"
    })
    void weightRangePerScreenSize(Integer screen, double weight, boolean issue) {
        LaptopOffer offer = TestSupport.offer(1).screen(screen).weight(weight).build();
        assertThat(!engine.assess(offer).specIssues().isEmpty()).isEqualTo(issue);
    }

    @ParameterizedTest
    @CsvSource({
            "20,false", "100,false", "19.9,true", "100.1,true"
    })
    void batteryRange(double battery, boolean issue) {
        LaptopOffer offer = TestSupport.offer(1).battery(battery).build();
        assertThat(!engine.assess(offer).specIssues().isEmpty()).isEqualTo(issue);
    }

    @ParameterizedTest
    @CsvSource({"150,false", "2000,false", "149,true", "2001,true"})
    void brightnessRange(int brightness, boolean issue) {
        LaptopOffer offer = TestSupport.offer(1).brightness(brightness).build();
        assertThat(!engine.assess(offer).specIssues().isEmpty()).isEqualTo(issue);
    }

    @Test
    void missingSpecValuesAreNotSpecIssues() {
        LaptopOffer offer = TestSupport.offer(1).screen(null).weight(null)
                .battery(null).brightness(null).build();
        assertThat(engine.assess(offer).specIssues()).isEmpty();
    }

    @Test
    void impossibleCpuAndIntegratedGpuCombinationsAreHeld() {
        assertThat(engine.assess(TestSupport.offer(1).cpu("Intel Core Ultra 7 356H")
                .gpu("Intel Arc B390").build()).specIssues()).isNotEmpty();
        assertThat(engine.assess(TestSupport.offer(1).cpu("255H")
                .gpu("Arc B390").build()).specIssues()).isNotEmpty();
        assertThat(engine.assess(TestSupport.offer(1).cpu("Intel Core Ultra 9 388H")
                .gpu("Arc B390").build()).specIssues()).isEmpty();
        assertThat(engine.assess(TestSupport.offer(1).cpu("Intel Core Ultra X7 358H")
                .gpu("Arc B390").build()).specIssues()).isEmpty();
        assertThat(engine.assess(TestSupport.offer(1).cpu("Intel Core Ultra X7 368H")
                .gpu("Arc B390").build()).specIssues()).isEmpty();
    }

    @Test
    void heavyGameRequiresKnownCpuTier() {
        LaptopOffer unknownCpu = TestSupport.offer(1).cpu(null).gpu("RTX5060")
                .tgp(90).ram(16).build();
        assertThat(engine.assess(unknownCpu).fits().get(Purpose.HEAVY_GAME)).isEqualTo(Fit.UNKNOWN);
        LaptopOffer unknownChip = TestSupport.offer(2).cpu("MadeUpChip 9").gpu("RTX5060")
                .tgp(90).ram(16).build();
        assertThat(engine.assess(unknownChip).fits().get(Purpose.HEAVY_GAME)).isEqualTo(Fit.UNKNOWN);
        LaptopOffer knownCpu = TestSupport.offer(3).cpu("N100").gpu("RTX5060")
                .tgp(90).ram(16).build();
        assertThat(engine.assess(knownCpu).fits().get(Purpose.HEAVY_GAME)).isEqualTo(Fit.SUFFICIENT);
        LaptopOffer weakGpu = TestSupport.offer(4).cpu(null).gpu("Intel Graphics").ram(8).build();
        assertThat(engine.assess(weakGpu).fits().get(Purpose.HEAVY_GAME))
                .isEqualTo(Fit.INSUFFICIENT);

        BuyerNeeds heavy = TestSupport.needs(2_000_000, Purpose.HEAVY_GAME);
        Recommendation recommendation = engine.recommend(heavy, List.of(unknownCpu), TestSupport.NOW);
        assertThat(recommendation.economical()).isEmpty();
        assertThat(recommendation.excluded()).containsEntry(Exclusion.PURPOSE_UNKNOWN, 1);
    }

    @Test
    void highEndOffersAreSufficientAcrossPurposeSet() {
        LaptopOffer offer = TestSupport.offer(1).cpu("285H").gpu("RTX 5070 Ti").tgp(115)
                .ram(32).storage(1024).weight(2.4).screen(16).battery(99.0).build();
        Assessment assessment = engine.assess(offer);
        for (Purpose purpose : List.of(Purpose.DOCUMENT, Purpose.CODING, Purpose.PHOTO_DESIGN,
                Purpose.VIDEO_EDIT, Purpose.LIGHT_GAME, Purpose.HEAVY_GAME, Purpose.CAD_3D)) {
            assertThat(assessment.fits().get(purpose)).as(purpose.name()).isEqualTo(Fit.SUFFICIENT);
        }
    }
}
