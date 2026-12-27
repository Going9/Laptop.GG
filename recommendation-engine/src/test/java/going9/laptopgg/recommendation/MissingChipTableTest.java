package going9.laptopgg.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class MissingChipTableTest {
    private final RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());

    static Stream<Arguments> addedCpuRows() {
        return Stream.of(
                // Intel tier 2
                Arguments.of("인텔", "Intel Core 7 350", 2),
                Arguments.of("인텔", "Intel Core 7 360", 2),
                Arguments.of("인텔", "Intel Core 5 315", 2),
                Arguments.of("인텔", "Intel Core 5 330", 2),
                Arguments.of("인텔", "Intel Core 5 220U", 2),
                Arguments.of("인텔", "Intel Core 7 250U", 2),
                Arguments.of("인텔", "Intel Core i5-1245U", 2),
                Arguments.of("인텔", "Intel Core i7-1265U", 2),
                Arguments.of("인텔", "Intel Core i5-1345U", 2),
                Arguments.of("인텔", "Intel Core i7-1365U", 2),
                Arguments.of("인텔", "Intel Core i5-1250P", 2),
                Arguments.of("인텔", "Intel Core i7-1270P", 2),
                // Intel tier 3
                Arguments.of("인텔", "Intel Core i5-12600H", 3),
                Arguments.of("인텔", "Intel Core Ultra 7 266V", 3),
                Arguments.of("인텔", "Intel Core Ultra 5 235U", 3),
                Arguments.of("인텔", "Intel Core i5-1340P", 3),
                Arguments.of("인텔", "Intel Core i5-1350P", 3),
                Arguments.of("인텔", "Intel Core i7-1370P", 3),
                Arguments.of("인텔", "Intel Core i5-12450HX", 3),
                // Intel tier 4
                Arguments.of("인텔", "Intel Core i7-12650H", 4),
                Arguments.of("인텔", "Intel Core i7-12800H", 4),
                Arguments.of("인텔", "Intel Core i9-12900H", 4),
                Arguments.of("인텔", "Intel Core i9-13905H", 4),
                Arguments.of("인텔", "Intel Core 7 220H", 4),
                Arguments.of("인텔", "Intel Core 7 250H", 4),
                Arguments.of("인텔", "Intel Core 7 270H", 4),
                Arguments.of("인텔", "Intel Core Ultra X9 378H", 4),
                Arguments.of("인텔", "Intel Core i9-14900H", 4),
                Arguments.of("인텔", "Intel Core 5 205H", 4),
                // Intel tier 5
                Arguments.of("인텔", "Intel Core i5-12600HX", 5),
                Arguments.of("인텔", "Intel Core i7-12650HX", 5),
                Arguments.of("인텔", "Intel Core i7-12800HX", 5),
                Arguments.of("인텔", "Intel Core i7-12850HX", 5),
                Arguments.of("인텔", "Intel Core i9-12900HX", 5),
                Arguments.of("인텔", "Intel Core i5-13500HX", 5),
                Arguments.of("인텔", "Intel Core i5-13600HX", 5),
                Arguments.of("인텔", "Intel Core i7-13850HX", 5),
                Arguments.of("인텔", "Intel Core i9-13900HX", 5),
                Arguments.of("인텔", "Intel Core i9-13950HX", 5),
                Arguments.of("인텔", "Intel Core Ultra 7 235HX", 5),
                Arguments.of("인텔", "Intel Core Ultra 7 245HX", 5),
                Arguments.of("인텔", "Intel Core Ultra 7 265HX", 5),
                Arguments.of("인텔", "Intel Core Ultra 7 270HX", 5),
                Arguments.of("인텔", "Intel Core Ultra 7 285HX", 5),
                Arguments.of("인텔", "Intel Core Ultra 9 290HX", 5),
                Arguments.of("인텔", "Intel Core i9-12950HX", 5),
                Arguments.of("인텔", "Intel Core Ultra 7 251HX", 5),
                // AMD tier 1
                Arguments.of("AMD", "AMD Ryzen 3 30", 1),
                Arguments.of("AMD", "AMD Ryzen 5 110", 1),
                Arguments.of("AMD", "AMD Ryzen 3 7330U", 1),
                Arguments.of("AMD", "AMD Ryzen 5 7335U", 1),
                // AMD tier 2
                Arguments.of("AMD", "AMD Ryzen 5 130", 2),
                Arguments.of("AMD", "AMD Ryzen 5 210", 2),
                Arguments.of("AMD", "AMD Ryzen 5 7235HS", 2),
                Arguments.of("AMD", "AMD Ryzen 5 7440U", 2),
                Arguments.of("AMD", "AMD Ryzen 5 8440U", 2),
                Arguments.of("AMD", "AMD Ryzen 7 7535U", 2),
                // AMD tier 3
                Arguments.of("AMD", "AMD Ryzen 7 155", 3),
                Arguments.of("AMD", "AMD Ryzen 7 7445HS", 3),
                Arguments.of("AMD", "AMD Ryzen 7 7445H", 3),
                Arguments.of("AMD", "AMD Ryzen AI 7 345", 3),
                Arguments.of("AMD", "AMD Ryzen 5 160", 3),
                Arguments.of("AMD", "AMD Ryzen 5 440", 3),
                Arguments.of("AMD", "AMD Ryzen 5 7640HS", 3),
                Arguments.of("AMD", "AMD Ryzen 7 7735U", 3),
                Arguments.of("AMD", "AMD Ryzen 7 8540U", 3),
                Arguments.of("AMD", "AMD Ryzen 7 8640HS", 3),
                // AMD tier 4
                Arguments.of("AMD", "AMD Ryzen 7 6800H", 4),
                Arguments.of("AMD", "AMD Ryzen 7 6800HS", 4),
                Arguments.of("AMD", "AMD Ryzen 9 6900HS", 4),
                Arguments.of("AMD", "AMD Ryzen 9 6900HX", 4),
                Arguments.of("AMD", "AMD Ryzen 7 7435HS", 4),
                Arguments.of("AMD", "AMD Ryzen 7 7645HX", 4),
                Arguments.of("AMD", "AMD Ryzen 7 8745H", 4),
                Arguments.of("AMD", "AMD Ryzen 7 8745HS", 4),
                // AMD tier 5
                Arguments.of("AMD", "AMD Ryzen 9 8840HX", 5),
                Arguments.of("AMD", "AMD Ryzen 9 9850HX", 5),
                Arguments.of("AMD", "AMD Ryzen 9 9955HX3D", 5),
                Arguments.of("AMD", "AMD Ryzen 9 7945HX3D", 5),
                Arguments.of("AMD", "AMD Ryzen AI 7 388", 5),
                Arguments.of("AMD", "AMD Ryzen AI 9 392", 5),
                Arguments.of("AMD", "AMD Ryzen AI 9 475", 5),
                Arguments.of("AMD", "AMD Ryzen 7 7840HX", 5),
                Arguments.of("AMD", "AMD Ryzen 9 7940HX", 5),
                // Apple and Qualcomm additions
                Arguments.of("애플(ARM)", "Apple M6", 4),
                Arguments.of("Apple", "M6", 4),
                Arguments.of("퀄컴", "Snapdragon X2 Plus X2P-42-100", 3));
    }

    @ParameterizedTest(name = "{0} / {1} -> {2}")
    @MethodSource("addedCpuRows")
    void addedCpuGetsRequestedTier(String maker, String cpu, int expectedTier) {
        Integer tier = engine.assess(TestSupport.offer(1).cpuManufacturer(maker).cpu(cpu).build()).cpuTier();
        assertThat(tier).as(maker + " / " + cpu).isEqualTo(expectedTier);
    }

    static Stream<Arguments> addedGpuRows() {
        return Stream.of(
                Arguments.of("NVIDIA RTX PRO 500 Blackwell", 2),
                Arguments.of("NVIDIA RTX PRO 1000 Blackwell", 3),
                Arguments.of("NVIDIA RTX PRO 2000 Blackwell", 4),
                Arguments.of("NVIDIA RTX PRO 3000 Blackwell", 5),
                Arguments.of("NVIDIA RTX PRO 4000 Blackwell", 6),
                Arguments.of("NVIDIA RTX PRO 5000 Blackwell", 6),
                Arguments.of("NVIDIA RTX A500", 2),
                Arguments.of("NVIDIA RTX A3000", 3),
                Arguments.of("NVIDIA RTX A5500 Laptop GPU", 4),
                Arguments.of("NVIDIA RTX 5000 Ada", 6),
                Arguments.of("NVIDIA RTX 4000 Ada Generation", 6),
                Arguments.of("RTX 4000 Ada", 6),
                Arguments.of("NVIDIA RTX 3500 Ada Generation", 5),
                Arguments.of("RTX 3500 Ada", 5),
                Arguments.of("NVIDIA RTX 3000 Ada Generation", 4),
                Arguments.of("RTX 3000 Ada", 4),
                Arguments.of("NVIDIA RTX 2000 Ada Generation", 4),
                Arguments.of("RTX 2000 Ada", 4),
                Arguments.of("NVIDIA RTX 1000 Ada Generation", 3),
                Arguments.of("RTX 1000 Ada", 3),
                Arguments.of("NVIDIA RTX 500 Ada Generation", 2),
                Arguments.of("RTX 500 Ada", 2),
                Arguments.of("RTX PRO 1000", 3),
                Arguments.of("RTX PRO 2000", 4),
                Arguments.of("RTX PRO 3000", 5),
                Arguments.of("RTX PRO 4000", 6),
                Arguments.of("RTX A3000", 3),
                Arguments.of("RTX PRO 500", 2),
                Arguments.of("RTX PRO 5000", 6),
                Arguments.of("Radeon 820M", 0),
                Arguments.of("AMD Radeon 820M", 0));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("addedGpuRows")
    void addedGpuGetsRequestedTier(String gpu, int expectedTier) {
        Integer tier = engine.assess(TestSupport.offer(1).gpu(gpu).build()).gpuTier();
        assertThat(tier).as(gpu).isEqualTo(expectedTier);
    }

    @Test
    void numbersOverlappingAcrossManufacturersDoNotMix() {
        assertThat(Chips.cpuTier("인텔", "350")).isEqualTo(2);
        assertThat(Chips.cpuTier("AMD", "350")).isEqualTo(4);
        assertThat(Chips.cpuTier("인텔", "360")).isEqualTo(2);
        assertThat(Chips.cpuTier("AMD", "360")).isNull();
        assertThat(Chips.cpuTier("AMD", "155")).isEqualTo(3);
        assertThat(Chips.cpuTier("인텔", "155")).isNull();
        assertThat(Chips.cpuTier("인텔", "155U")).isEqualTo(3);
        assertThat(Chips.cpuTier("AMD", "30")).isNull();
        assertThat(Chips.cpuTier("AMD", "Ryzen 3 30")).isEqualTo(1);
        assertThat(Chips.cpuTier("AMD", "Ryzen 5 30")).isNull();
    }

    @Test
    void rtxA500AndA5500DoNotMix() {
        assertThat(Chips.gpuTier(null, null, "RTX A500")).isEqualTo(2);
        assertThat(Chips.gpuTier(null, null, "RTX A5500")).isEqualTo(4);
        assertThat(Chips.gpuTier(null, null, "NVIDIA RTX A5500 Laptop GPU")).isEqualTo(4);
    }

    @Test
    void rtxAdaTiersDoNotMixWithWorkstationOrOlderNames() {
        assertThat(Chips.gpuTier(null, null, "RTX 500 Ada")).isEqualTo(2);
        assertThat(Chips.gpuTier(null, null, "NVIDIA RTX 500 Ada Generation")).isEqualTo(2);
        assertThat(Chips.gpuTier(null, null, "RTX 5000 Ada")).isEqualTo(6);
        assertThat(Chips.gpuTier(null, null, "NVIDIA RTX 5000 Ada Generation")).isEqualTo(6);
        assertThat(Chips.gpuTier(null, null, "RTX A1000")).isNull();
        assertThat(Chips.gpuTier(null, null, "RTX A2000")).isNull();
        assertThat(Chips.gpuTier(null, null, "RTX A3000")).isEqualTo(3);
    }

    @Test
    void longRtxProModelsDoNotMatchTheShortOne() {
        assertThat(Chips.gpuTier(null, null, "RTX PRO 500")).isEqualTo(2);
        assertThat(Chips.gpuTier(null, null, "RTX PRO 5000")).isEqualTo(6);
        assertThat(Chips.gpuTier(null, null, "RTX PRO 5000 Ti")).isEqualTo(6);
        assertThat(Chips.gpuTier(null, null, "RTX PRO 500 Ti")).isEqualTo(2);
    }
}
