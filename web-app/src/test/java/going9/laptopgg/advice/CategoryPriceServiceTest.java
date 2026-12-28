package going9.laptopgg.advice;

import going9.laptopgg.ai.NeedsTemplateCatalog;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.recommendation.BuyerNeeds;
import going9.laptopgg.recommendation.EnginePolicy;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.Manufacturer;
import going9.laptopgg.recommendation.OfferStatus;
import going9.laptopgg.recommendation.Recommendation;
import going9.laptopgg.recommendation.RecommendationEngine;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class CategoryPriceServiceTest {
    private final NeedsTemplateCatalog catalog = new NeedsTemplateCatalog();
    private final EnginePolicy policy = EnginePolicy.defaults();
    private final RecommendationEngine engine = new RecommendationEngine(policy);
    private final TemplateNeedsAdapter adapter = new TemplateNeedsAdapter(catalog);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-28T00:00:00Z"), ZoneOffset.UTC);
    private final CategoryPriceService service = new CategoryPriceService(
            mock(PublicCatalog.class), engine, policy, clock, catalog);

    @Test
    void everyCategoryStartPriceProducesRecommendationWithEnginePurposeFit() {
        List<LaptopOffer> offers = List.of(
                offer(1L, "고성능 윈도우 노트북", 2_456_789, "인텔", "285H", "RTX 5080",
                        "Windows 11 Home", 32, 1024, 1.4, "sRGB 100%", "3840x2400", 240,
                        Manufacturer.SAMSUNG, true),
                offer(2L, "맥북 프로", 2_789_012, "애플", "M4 Pro", "20코어",
                        "macOS Sequoia", 32, 1024, 1.6, "sRGB 100%", "3456x2234", 120,
                        Manufacturer.APPLE, true));
        Instant now = clock.instant();

        Map<String, Integer> prices = service.pricesUsingOffers(offers);

        assertThat(prices).hasSize(catalog.categories().size());
        for (NeedsTemplateCatalog.Category category : catalog.categories()) {
            Integer start = prices.get(category.id());
            assertThat(start).as(category.id()).isNotNull();
            BuyerNeeds needs = adapter.toBuyerNeeds(new RecommendationNeeds(
                    category.id(), List.of(), start, List.of()));
            Recommendation recommendation = engine.recommend(needs, offers, now);
            assertThat(recommendation.best())
                    .as(category.id() + " at " + start)
                    .isPresent();
            assertThat(recommendation.best().orElseThrow().totalCostWon()).isLessThanOrEqualTo(start);
        }
        assertThat(prices.get("HEAVY_GAME")).isEqualTo(2_460_000);
        assertThat(prices.get("MACBOOK")).isEqualTo(2_790_000);
    }

    private static LaptopOffer offer(
            long id, String name, int price, String cpuMaker, String cpu, String gpu, String os,
            int ram, int storage, double weight, String gamut, String resolution, int refresh,
            Manufacturer manufacturer, boolean usbCPd) {
        Instant now = Instant.parse("2026-12-28T00:00:00Z");
        return new LaptopOffer(
                id, name, "FAM-" + id, price, now,
                "https://link.coupang.com/a/price-" + id,
                "https://www.coupang.com/vp/products/" + (100 + id) + "?itemId=4&vendorItemId=5",
                true, OfferStatus.AVAILABLE, cpuMaker, cpu, gpu, 0, os, 16, 500, ram, true,
                storage, 1, weight, 90.0, gamut, resolution, refresh, manufacturer, usbCPd);
    }
}
