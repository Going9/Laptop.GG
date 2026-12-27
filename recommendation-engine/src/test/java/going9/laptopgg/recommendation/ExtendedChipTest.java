package going9.laptopgg.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ExtendedChipTest {
    private final RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());

    static Stream<Arguments> cpuCases() {
        return Stream.of(
                // Intel tier 1
                Arguments.of("인텔", "N95", 1), Arguments.of("인텔", "N97", 1),
                Arguments.of("인텔", "N100", 1), Arguments.of("인텔", "N150", 1),
                Arguments.of("인텔", "N200", 1), Arguments.of("인텔", "N250", 1),
                Arguments.of("인텔", "N305", 1), Arguments.of("인텔", "i3-N305", 1),
                Arguments.of("인텔", "Core 3 100U", 1), Arguments.of("인텔", "Celeron N4020", 1),
                Arguments.of("인텔", "Pentium Gold 8505", 1), Arguments.of("인텔", "i3-1115G4", 1),
                Arguments.of("인텔", "i3-1215U", 1), Arguments.of("인텔", "i3-1315U", 1),
                // AMD tier 1
                Arguments.of("AMD", "Athlon Silver 7120U", 1), Arguments.of("AMD", "Ryzen 3 7320U", 1),
                Arguments.of("AMD", "Ryzen 5 7520U", 1), Arguments.of("AMD", "Ryzen 5 40", 1),
                Arguments.of("AMD", "40", 1),
                // Intel tier 2
                Arguments.of("인텔", "i5-1135G7", 2), Arguments.of("인텔", "i5-1155G7", 2),
                Arguments.of("인텔", "i5-1235U", 2), Arguments.of("인텔", "i5-1240P", 2),
                Arguments.of("인텔", "i5-1335U", 2), Arguments.of("인텔", "i7-1165G7", 2),
                Arguments.of("인텔", "i7-1255U", 2), Arguments.of("인텔", "i7-1260P", 2),
                Arguments.of("인텔", "i7-1355U", 2), Arguments.of("인텔", "Core 5 120U", 2),
                Arguments.of("인텔", "Core 7 150U", 2),
                // AMD tier 2
                Arguments.of("AMD", "Ryzen 5 5500U", 2), Arguments.of("AMD", "Ryzen 5 5625U", 2),
                Arguments.of("AMD", "Ryzen 5 7430U", 2), Arguments.of("AMD", "Ryzen 5 7530U", 2),
                Arguments.of("AMD", "Ryzen 7 5700U", 2), Arguments.of("AMD", "Ryzen 7 5825U", 2),
                Arguments.of("애플(ARM)", "Apple M1", 2),
                // Intel tier 3
                Arguments.of("인텔", "i5-12450H", 3), Arguments.of("인텔", "i5-12500H", 3),
                Arguments.of("인텔", "i5-13420H", 3), Arguments.of("인텔", "i5-13500H", 3),
                Arguments.of("인텔", "i7-1360P", 3), Arguments.of("인텔", "Core Ultra 5 135U", 3),
                Arguments.of("인텔", "Core Ultra 5 225U", 3), Arguments.of("인텔", "Ultra 7 155U", 3),
                Arguments.of("인텔", "Ultra 7 165U", 3), Arguments.of("인텔", "Ultra 7 265U", 3),
                Arguments.of("인텔", "228V", 3), Arguments.of("인텔", "236V", 3),
                Arguments.of("인텔", "238V", 3), Arguments.of("인텔", "256V", 3),
                Arguments.of("인텔", "268V", 3), Arguments.of("인텔", "288V", 3),
                Arguments.of("인텔", "332", 3), Arguments.of("인텔", "335", 3),
                Arguments.of("인텔", "365", 3),
                // AMD tier 3
                Arguments.of("AMD", "Ryzen 5 6600H", 3), Arguments.of("AMD", "Ryzen 5 7533HS", 3),
                Arguments.of("AMD", "Ryzen 5 150", 3), Arguments.of("AMD", "150", 3),
                Arguments.of("AMD", "Ryzen 5 7535H", 3),
                Arguments.of("AMD", "Ryzen 5 7540U", 3), Arguments.of("AMD", "Ryzen 5 7640U", 3),
                Arguments.of("AMD", "Ryzen 5 8640U", 3), Arguments.of("AMD", "Ryzen 5 8645HS", 3),
                Arguments.of("AMD", "Ryzen 5 240", 3), Arguments.of("AMD", "Ryzen AI 5 330", 3),
                Arguments.of("애플(ARM)", "M2", 3), Arguments.of("애플(ARM)", "M3", 3),
                // Qualcomm tier 3 and 4
                Arguments.of("퀄컴", "Snapdragon X Plus X1P-64-100", 3),
                Arguments.of("퀄컴", "Snapdragon X Elite X1E-78-100", 3),
                Arguments.of("퀄컴", "X1P-64-100", 3), Arguments.of("퀄컴", "X1E-78-100", 3),
                Arguments.of("퀄컴", "X2E-84-100", 4),
                // Intel tier 4
                Arguments.of("인텔", "i7-12700H", 4), Arguments.of("인텔", "i7-13620H", 4),
                Arguments.of("인텔", "i7-13700H", 4), Arguments.of("인텔", "i9-13900H", 4),
                Arguments.of("인텔", "Core Ultra 5 135H", 4), Arguments.of("인텔", "Ultra 5 225H", 4),
                Arguments.of("인텔", "Ultra 5 235H", 4), Arguments.of("인텔", "Ultra 7 155H", 4),
                Arguments.of("인텔", "Ultra 7 165H", 4), Arguments.of("인텔", "Ultra 7 265H", 4),
                Arguments.of("인텔", "Ultra 9 185H", 4), Arguments.of("인텔", "336H", 4),
                Arguments.of("인텔", "338H", 4), Arguments.of("인텔", "366H", 4),
                // AMD tier 4
                Arguments.of("AMD", "Ryzen 7 7735HS", 4), Arguments.of("AMD", "Ryzen 7 7840HS", 4),
                Arguments.of("AMD", "Ryzen 7 8840U", 4), Arguments.of("AMD", "Ryzen 7 8840HS", 4),
                Arguments.of("AMD", "Ryzen 7 8845HS", 4), Arguments.of("AMD", "Ryzen 7 255", 4),
                Arguments.of("AMD", "Ryzen 9 7940HS", 4), Arguments.of("AMD", "Ryzen 9 8945HS", 4),
                Arguments.of("AMD", "Ryzen 9 270", 4), Arguments.of("AMD", "Ryzen AI 9 365", 4),
                Arguments.of("AMD", "Ryzen AI 7 350 40 TOPS", 4),
                // Intel tier 5
                Arguments.of("인텔", "i5-13450HX", 5), Arguments.of("인텔", "i5-14450HX", 5),
                Arguments.of("인텔", "i5-14500HX", 5),
                Arguments.of("인텔", "i7-13650HX", 5), Arguments.of("인텔", "i7-13700HX", 5),
                Arguments.of("인텔", "i7-14700HX", 5), Arguments.of("인텔", "i9-13980HX", 5),
                Arguments.of("인텔", "i9-14900HX", 5), Arguments.of("인텔", "Ultra 7 255HX", 5),
                Arguments.of("인텔", "Ultra 9 275HX", 5),
                // AMD tier 5
                Arguments.of("AMD", "Ryzen 7 7745HX", 5), Arguments.of("AMD", "Ryzen 7 8745HX", 5),
                Arguments.of("AMD", "Ryzen 9 7845HX", 5), Arguments.of("AMD", "Ryzen 9 7945HX", 5),
                Arguments.of("AMD", "Ryzen 9 8945HX", 5), Arguments.of("AMD", "Ryzen 9 9955HX", 5),
                Arguments.of("AMD", "Ryzen AI 9 HX 375", 5), Arguments.of("AMD", "Ryzen AI 9 465", 5),
                Arguments.of("AMD", "Ryzen AI 9 HX 470", 5), Arguments.of("AMD", "Ryzen AI Max 385", 5),
                Arguments.of("AMD", "Ryzen AI Max 390", 5), Arguments.of("AMD", "Ryzen AI Max 395", 5));
    }

    @ParameterizedTest(name = "{0} / {1} -> {2}")
    @MethodSource("cpuCases")
    void broadenedCpuTable(String maker, String cpu, int tier) {
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer(maker).cpu(cpu).build()).cpuTier())
                .isEqualTo(tier);
    }

    static Stream<Arguments> gpuCases() {
        return Stream.of(
                Arguments.of("GTX 1650", 2), Arguments.of("GTX 1650 Ti", 2),
                Arguments.of("RTX 3050 Ti", 2), Arguments.of("RTX 3060", 3),
                Arguments.of("RTX 3070", 4), Arguments.of("RTX 3080", 4),
                Arguments.of("Radeon 610M", 0), Arguments.of("Radeon Vega 8", 0),
                Arguments.of("Intel UHD Graphics", 0), Arguments.of("UHD Graphics", 0),
                Arguments.of("Radeon 880M", 1), Arguments.of("Radeon 660M", 1),
                Arguments.of("Radeon 8050S", 3),
                Arguments.of("Radeon 8060S", 3));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("gpuCases")
    void broadenedGpuTable(String gpu, int tier) {
        assertThat(engine.assess(TestSupport.offer(1).cpu("125U").gpu(gpu).build()).gpuTier())
                .isEqualTo(tier);
    }

    @Test
    void prefixesOverrideMissingOrWrongManufacturer() {
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer("AMD")
                .cpu("Intel Core Ultra 7 356H").build()).cpuTier()).isEqualTo(4);
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer("인텔")
                .cpu("Ryzen 7 170").build()).cpuTier()).isEqualTo(3);
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer("AMD")
                .cpu("M4").build()).cpuTier()).isEqualTo(4);
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer(null)
                .cpu("i5-1334U").build()).cpuTier()).isEqualTo(2);
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer(null)
                .cpu("Core Ultra 7 356H").build()).cpuTier()).isEqualTo(4);
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer(null)
                .cpu("Ryzen 7 170").build()).cpuTier()).isEqualTo(3);
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer("AMD")
                .cpu("Ultra 7 155U").build()).cpuTier()).isEqualTo(3);
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer("인텔")
                .cpu("AI 9 HX 375").build()).cpuTier()).isEqualTo(5);
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer("인텔")
                .cpu("M5 PRO").build()).cpuTier()).isEqualTo(5);
    }

    @Test
    void manufacturerUsedOnlyForAmbiguousNumbersWithoutPrefix() {
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer("AMD")
                .cpu("350").build()).cpuTier()).isEqualTo(4);
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer("인텔")
                .cpu("350").build()).cpuTier()).isEqualTo(2);
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer(null)
                .cpu("350").build()).cpuTier()).isNull();
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer("AMD")
                .cpu("340").build()).cpuTier()).isEqualTo(3);
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer(null)
                .cpu("356H").build()).cpuTier()).isEqualTo(4);
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer(null)
                .cpu("7535HS").build()).cpuTier()).isEqualTo(3);
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer(null)
                .cpu("125U").build()).cpuTier()).isEqualTo(3);
    }

    @Test
    void appleGpuUsesCpuPrefixEvenWhenManufacturerMissingOrWrong() {
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer("AMD")
                .cpu("M5").gpu("10코어").build()).gpuTier()).isEqualTo(1);
        assertThat(engine.assess(TestSupport.offer(1).cpuManufacturer(null)
                .cpu("M5 PRO").gpu("20코어").build()).gpuTier()).isEqualTo(2);
    }

    @Test
    void arcCombinationValidityIsNarrowed() {
        assertThat(engine.assess(TestSupport.offer(1).cpu("358H").gpu("Arc B390").build())
                .specIssues()).isEmpty();
        assertThat(engine.assess(TestSupport.offer(1).cpu("368H").gpu("Arc B390").build())
                .specIssues()).isEmpty();
        assertThat(engine.assess(TestSupport.offer(1).cpu("388H").gpu("Arc B390").build())
                .specIssues()).isEmpty();
        assertThat(engine.assess(TestSupport.offer(1).cpu("378H").gpu("Arc B390").build())
                .specIssues()).isEmpty();
        assertThat(engine.assess(TestSupport.offer(1).cpu("386H").gpu("Arc B390").build())
                .specIssues()).isNotEmpty();
        assertThat(engine.assess(TestSupport.offer(1).cpu("356H").gpu("Arc B390").build())
                .specIssues()).isNotEmpty();
        assertThat(engine.assess(TestSupport.offer(1).cpu("338H").gpu("Arc B370").build())
                .specIssues()).isEmpty();
        assertThat(engine.assess(TestSupport.offer(1).cpu("358H").gpu("Arc B370").build())
                .specIssues()).isNotEmpty();
        assertThat(engine.assess(TestSupport.offer(1).cpu("338H").gpu("Arc B390").build())
                .specIssues()).isNotEmpty();
    }
}
