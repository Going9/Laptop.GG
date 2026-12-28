package going9.laptopgg.advice;

import going9.laptopgg.ai.NeedsTemplateCatalog;
import going9.laptopgg.ai.NeedsTemplateMerger;
import going9.laptopgg.recommendation.BuyerNeeds;
import going9.laptopgg.recommendation.Condition;
import going9.laptopgg.recommendation.EnginePolicy;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.Manufacturer;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.OfferStatus;
import going9.laptopgg.recommendation.Recommendation;
import going9.laptopgg.recommendation.RecommendationEngine;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TemplateCategoryRecommendationTest {
    private static final Instant NOW = Instant.parse("2026-12-28T00:00:00Z");
    private final NeedsTemplateCatalog catalog = new NeedsTemplateCatalog();
    private final TemplateNeedsAdapter adapter = new TemplateNeedsAdapter(catalog);
    private final RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());

    @Test
    void studentAtEightHundredThousandWithTwelveGbIsRecommended() {
        BuyerNeeds needs = adapter.toBuyerNeeds(new RecommendationNeeds(
                "STUDENT", List.of(), 800_000, List.of()));
        assertThat(needs.required().get(Condition.RAM)).isNull();
        assertThat(needs.categoryPreferred().get(Condition.RAM)).isEqualTo(16L);

        LaptopOffer acer = offer(1L, "에이서 스위프트 에어 14", 800_000, "인텔", "120U",
                "Intel Graphics", "Windows 11 Home", 12, 512, 1.2,
                "sRGB 100%", "1920x1200", 60, Manufacturer.ACER);
        Recommendation recommendation = engine.recommend(needs, List.of(acer), NOW);

        assertThat(recommendation.best()).isPresent();
        assertThat(recommendation.best().orElseThrow().offer().id()).isEqualTo(1L);
        assertThat(recommendation.best().orElseThrow().totalCostWon()).isLessThanOrEqualTo(800_000);
    }

    @Test
    void videoWithMacOsRecommendsMacBookWithoutRequiredGpuTier() {
        BuyerNeeds needs = adapter.toBuyerNeeds(new RecommendationNeeds(
                "VIDEO", List.of(), 2_000_000,
                List.of(new NeedsTemplateMerger.Change("os", "MUST", List.of("MACOS")))));
        assertThat(needs.allowedOs()).containsExactly(OsChoice.MACOS);
        assertThat(needs.required().get(Condition.GPU_TIER)).isNull();
        assertThat(needs.categoryPreferred().get(Condition.GPU_TIER)).isEqualTo(3L);

        LaptopOffer macBook = offer(2L, "맥북 에어 13", 1_590_000, "애플", "M4",
                "8코어", "macOS Sequoia", 16, 512, 1.24,
                "sRGB 100%", "2560x1664", 60, Manufacturer.APPLE);
        Recommendation recommendation = engine.recommend(needs, List.of(macBook), NOW);

        assertThat(recommendation.best()).isPresent();
        assertThat(recommendation.best().orElseThrow().offer().id()).isEqualTo(2L);
        assertThat(recommendation.best().orElseThrow().totalCostWon()).isLessThanOrEqualTo(2_000_000);
    }

    @Test
    void dislikedManufacturerAlongsideDesiredManufacturersDoesNotChangeRecommendation() {
        RecommendationNeeds desiredOnly = new RecommendationNeeds(
                "STUDENT", List.of(), 1_500_000,
                List.of(new NeedsTemplateMerger.Change(
                        "brandInclude", "MUST", List.of("SAMSUNG", "LG"))));
        RecommendationNeeds desiredAndDisliked = new RecommendationNeeds(
                "STUDENT", List.of(), 1_500_000,
                List.of(
                        new NeedsTemplateMerger.Change(
                                "brandInclude", "MUST", List.of("SAMSUNG", "LG")),
                        new NeedsTemplateMerger.Change(
                                "brandExclude", "MUST", List.of("APPLE"))));
        List<LaptopOffer> offers = List.of(
                offer(11L, "삼성 노트북", 1_000_000, "인텔", "255H", "Intel Graphics",
                        "Windows 11 Home", 16, 512, 1.4, "sRGB 100%", "1920x1200", 60,
                        Manufacturer.SAMSUNG),
                offer(12L, "LG 노트북", 1_020_000, "인텔", "255H", "Intel Graphics",
                        "Windows 11 Home", 16, 512, 1.4, "sRGB 100%", "1920x1200", 60,
                        Manufacturer.LG),
                offer(13L, "애플 노트북", 990_000, "애플", "M4", "8코어",
                        "macOS Sequoia", 16, 512, 1.4, "sRGB 100%", "1920x1200", 60,
                        Manufacturer.APPLE));

        BuyerNeeds firstNeeds = adapter.toBuyerNeeds(desiredOnly);
        BuyerNeeds bothNeeds = adapter.toBuyerNeeds(desiredAndDisliked);
        assertThat(bothNeeds.required().get(Condition.BRAND_INCLUDE))
                .isEqualTo(java.util.List.of(Manufacturer.SAMSUNG, Manufacturer.LG));
        assertThat(bothNeeds.required().get(Condition.BRAND_EXCLUDE))
                .isEqualTo(java.util.List.of(Manufacturer.APPLE));
        Recommendation first = engine.recommend(firstNeeds, offers, NOW);
        Recommendation both = engine.recommend(bothNeeds, offers, NOW);

        assertThat(both.best().map(pick -> pick.offer().id()))
                .isEqualTo(first.best().map(pick -> pick.offer().id()));
        assertThat(both.alternative().map(pick -> pick.offer().id()))
                .isEqualTo(first.alternative().map(pick -> pick.offer().id()));
        assertThat(both.best()).isPresent();
        assertThat(both.best().orElseThrow().offer().manufacturer())
                .isIn(Manufacturer.SAMSUNG, Manufacturer.LG);
    }

    private static LaptopOffer offer(long id, String name, int price, String cpuMaker, String cpu, String gpu,
                                     String os, int ram, int storage, double weight, String gamut,
                                     String resolution, int refresh, Manufacturer manufacturer) {
        return new LaptopOffer(
                id, name, "FAM-" + id, price, NOW,
                "https://link.coupang.com/a/category-" + id,
                "https://www.coupang.com/vp/products/" + (200 + id) + "?itemId=4&vendorItemId=5",
                true, OfferStatus.AVAILABLE, cpuMaker, cpu, gpu, 0, os, 14, 500, ram, true,
                storage, 1, weight, 60.0, gamut, resolution, refresh, manufacturer, true);
    }
}
