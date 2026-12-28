package going9.laptopgg.web;

import going9.laptopgg.recommendation.EnginePolicy;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.OfferStatus;
import going9.laptopgg.recommendation.RecommendationEngine;
import going9.laptopgg.web.view.ComparePageModel.Standing;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CompareRatingsTest {
    private static final RecommendationEngine ENGINE = new RecommendationEngine(EnginePolicy.defaults());
    private static final Instant CHECKED = Instant.parse("2026-12-25T00:00:00Z");

    @Test
    void twoProductsMarkWinnersAndLosersByTheEnginesDirections() {
        LaptopOffer a = offer(1, 1_000_000, "Intel", "Core Ultra 5 125H", "RTX 4060",
                16, 512, 1.2, 60.0, "Windows 11 Home");
        LaptopOffer b = offer(2, 900_000, "Intel", "i5-1334U", "Intel Graphics",
                32, 512, 1.4, 55.0, "Linux");

        Map<String, List<Standing>> ratings = evaluate(a, b);

        assertThat(ratings.get("price")).containsExactly(Standing.LOSE, Standing.WIN);
        assertThat(ratings.get("weight")).containsExactly(Standing.WIN, Standing.LOSE);
        assertThat(ratings.get("cpuTier")).containsExactly(Standing.WIN, Standing.LOSE);
        assertThat(ratings.get("gpuTier")).containsExactly(Standing.WIN, Standing.LOSE);
        assertThat(ratings.get("ram")).containsExactly(Standing.LOSE, Standing.WIN);
        assertThat(ratings.get("storage")).containsExactly(Standing.NONE, Standing.NONE);
        assertThat(ratings.get("battery")).containsExactly(Standing.WIN, Standing.LOSE);
        assertThat(ratings.get("os")).containsExactly(Standing.WIN, Standing.LOSE);
        assertThat(ratings).doesNotContainKeys("screenSize", "colorGamut");
    }

    @Test
    void threeProductsMarkJointFirstAndLeaveMiddleUnmarked() {
        LaptopOffer a = offer(1, 1_000_000, "Intel", "Core Ultra 5 125H", "RTX 4060",
                32, 1024, 1.2, 60.0, "Windows 11 Home");
        LaptopOffer b = offer(2, 1_000_000, "AMD", "Ryzen 7 8840U", "RTX 4060",
                32, 512, 1.2, 60.0, "Windows 11 Home");
        LaptopOffer c = offer(3, 1_000_000, "Intel", "i5-1334U", "Intel Graphics",
                16, 256, 1.2, 60.0, "Windows 11 Home");

        Map<String, List<Standing>> ratings = evaluate(a, b, c);

        assertThat(ratings.get("ram")).containsExactly(Standing.WIN, Standing.WIN, Standing.LOSE);
        assertThat(ratings.get("storage")).containsExactly(Standing.WIN, Standing.NONE, Standing.LOSE);
        assertThat(ratings.get("cpuTier")).containsExactly(Standing.WIN, Standing.WIN, Standing.LOSE);
    }

    @Test
    void batteryThresholdIgnoresDifferencesUnderFiveWattHoursAndGroupsWithLeaderAndLast() {
        LaptopOffer first = offer(1, 1_000_000, "Intel", "Core Ultra 5 125H", "RTX 4060",
                16, 512, 1.2, 70.0, "Windows 11 Home");
        LaptopOffer second = offer(2, 1_000_000, "Intel", "Core Ultra 5 125H", "RTX 4060",
                16, 512, 1.2, 71.0, "Windows 11 Home");
        assertThat(evaluate(first, second).get("battery"))
                .containsExactly(Standing.NONE, Standing.NONE);

        LaptopOffer third = offer(3, 1_000_000, "Intel", "Core Ultra 5 125H", "RTX 4060",
                16, 512, 1.2, 63.0, "Windows 11 Home");
        assertThat(evaluate(first, second, third).get("battery"))
                .containsExactly(Standing.WIN, Standing.WIN, Standing.LOSE);

        LaptopOffer middle = offer(4, 1_000_000, "Intel", "Core Ultra 5 125H", "RTX 4060",
                16, 512, 1.2, 73.0, "Windows 11 Home");
        LaptopOffer last = offer(5, 1_000_000, "Intel", "Core Ultra 5 125H", "RTX 4060",
                16, 512, 1.2, 76.0, "Windows 11 Home");
        assertThat(evaluate(first, middle, last).get("battery"))
                .containsExactly(Standing.LOSE, Standing.NONE, Standing.WIN);
    }

    @Test
    void priceAndWeightThresholdsUseStrictMinimums() {
        LaptopOffer base = offer(1, 1_000_000, "Intel", "Core Ultra 5 125H", "RTX 4060",
                16, 512, 1.2, 60.0, "Windows 11 Home");
        LaptopOffer cheaperBelow = offer(2, 990_001, "Intel", "Core Ultra 5 125H", "RTX 4060",
                16, 512, 1.249, 60.0, "Windows 11 Home");
        Map<String, List<Standing>> below = evaluate(base, cheaperBelow);
        assertThat(below.get("price")).containsExactly(Standing.NONE, Standing.NONE);
        assertThat(below.get("weight")).containsExactly(Standing.NONE, Standing.NONE);

        LaptopOffer cheaperAtBoundary = offer(3, 990_000, "Intel", "Core Ultra 5 125H", "RTX 4060",
                16, 512, 1.25, 60.0, "Windows 11 Home");
        Map<String, List<Standing>> boundary = evaluate(base, cheaperAtBoundary);
        assertThat(boundary.get("price")).containsExactly(Standing.LOSE, Standing.WIN);
        assertThat(boundary.get("weight")).containsExactly(Standing.WIN, Standing.LOSE);
    }

    @Test
    void missingValuesAreNotMarkedAndRemainingProductsAreCompared() {
        LaptopOffer missingRam = offer(1, 1_000_000, "Intel", "Core Ultra 5 125H", "RTX 4060",
                null, 512, 1.2, 60.0, "Windows 11 Home");
        LaptopOffer smallRam = offer(2, 1_000_000, "Intel", "Core Ultra 5 125H", "RTX 4060",
                16, 512, 1.2, 60.0, "Windows 11 Home");
        LaptopOffer largeRam = offer(3, 1_000_000, "Intel", "Core Ultra 5 125H", "RTX 4060",
                32, 512, 1.2, 60.0, "Windows 11 Home");

        assertThat(evaluate(missingRam, smallRam, largeRam).get("ram"))
                .containsExactly(Standing.NONE, Standing.LOSE, Standing.WIN);

        LaptopOffer missingWeight = offer(4, 1_000_000, "Intel", "Core Ultra 5 125H", "RTX 4060",
                16, 512, null, 60.0, "Windows 11 Home");
        assertThat(evaluate(missingWeight, smallRam).get("weight"))
                .containsExactly(Standing.NONE, Standing.NONE);
    }

    @Test
    void mixedSeparateWindowsCostDisablesPriceColoursButNotesRemain() {
        LaptopOffer freedos = offer(1, 700_000, "Intel", "Core Ultra 5 125H", "RTX 4060",
                16, 512, 1.2, 60.0, "freedos");
        LaptopOffer windows = offer(2, 900_000, "Intel", "Core Ultra 5 125H", "RTX 4060",
                16, 512, 1.2, 60.0, "Windows 11 Home");

        assertThat(evaluate(freedos, windows).get("price"))
                .containsExactly(Standing.NONE, Standing.NONE);
        assertThat(evaluate(freedos, offer(3, 800_000, "Intel", "Core Ultra 5 125H", "RTX 4060",
                16, 512, 1.2, 60.0, "프리도스")).get("price"))
                .containsExactly(Standing.WIN, Standing.LOSE);
    }

    @Test
    void sameCpuTierDoesNotMarkEvenWhenNamesDiffer() {
        LaptopOffer intel = offer(1, 1_000_000, "Intel", "Core Ultra 7 155H", "RTX 4060",
                16, 512, 1.2, 60.0, "Windows 11 Home");
        LaptopOffer amd = offer(2, 1_000_000, "AMD", "Ryzen 7 8840U", "RTX 4060",
                16, 512, 1.2, 60.0, "Windows 11 Home");

        assertThat(ENGINE.assess(intel).cpuTier()).isEqualTo(ENGINE.assess(amd).cpuTier());
        assertThat(evaluate(intel, amd).get("cpuTier"))
                .containsExactly(Standing.NONE, Standing.NONE);
    }

    private static Map<String, List<Standing>> evaluate(LaptopOffer... offers) {
        return CompareRatings.evaluate(List.of(offers), ENGINE);
    }

    private static LaptopOffer offer(long id, Integer price, String cpuManufacturer, String cpu,
                                     String gpu, Integer ramGb, Integer storageGb,
                                     Double weightKg, Double batteryWh, String os) {
        return new LaptopOffer(id, "노트북 " + id, "FAM-" + id, price, CHECKED,
                "https://link.coupang.com/a/test-" + id,
                "https://www.coupang.com/vp/products/" + id + "?itemId=1&vendorItemId=2",
                true, OfferStatus.AVAILABLE, cpuManufacturer, cpu, gpu, 0, os,
                14, 300, ramGb, true, storageGb, 1, weightKg, batteryWh, "sRGB 100%", null, null, null);
    }
}
