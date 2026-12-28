package going9.laptopgg.advice;

import going9.laptopgg.ai.NeedsTemplateCatalog;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.recommendation.BuyerNeeds;
import going9.laptopgg.recommendation.EnginePolicy;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.RecommendationEngine;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Computes and caches the lowest eligible total cost for each category's base template. */
@Service
public class CategoryPriceService {
    private static final Duration TTL = Duration.ofMinutes(10);
    private static final int WON_PER_MANWON = 10_000;

    private final PublicCatalog catalog;
    private final RecommendationEngine engine;
    private final Clock clock;
    private final NeedsTemplateCatalog templateCatalog;
    private final TemplateNeedsAdapter adapter;
    private volatile Snapshot snapshot;

    public CategoryPriceService(PublicCatalog catalog, RecommendationEngine engine, EnginePolicy policy,
                                Clock clock, NeedsTemplateCatalog templateCatalog) {
        this.catalog = catalog;
        this.engine = engine;
        this.clock = clock;
        this.templateCatalog = templateCatalog;
        this.adapter = new TemplateNeedsAdapter(templateCatalog);
    }

    public Map<String, Integer> pricesUsingOffers(List<LaptopOffer> offers) {
        long now = clock.millis();
        Snapshot current = snapshot;
        if (current != null && now < current.expiresAtMillis()) {
            return current.prices();
        }
        synchronized (this) {
            now = clock.millis();
            current = snapshot;
            if (current != null && now < current.expiresAtMillis()) {
                return current.prices();
            }
            Map<String, Integer> computed = compute(offers == null ? List.of() : offers, clock.instant());
            snapshot = new Snapshot(computed, now + TTL.toMillis());
            return computed;
        }
    }

    public Map<String, Integer> prices() {
        long now = clock.millis();
        Snapshot current = snapshot;
        if (current != null && now < current.expiresAtMillis()) {
            return current.prices();
        }
        return pricesUsingOffers(catalog.engineOffers());
    }

    public Integer startPrice(String categoryId) {
        return prices().get(categoryId);
    }

    public List<Integer> budgetPresets(String categoryId) {
        Integer price = startPrice(categoryId);
        if (price == null) {
            return List.of();
        }
        int base = (int) (((long) price + 99_999L) / 100_000L * 100_000L);
        return List.of(base, base + 300_000, base + 600_000, base + 1_000_000);
    }

    private Map<String, Integer> compute(List<LaptopOffer> offers, Instant now) {
        LinkedHashMap<String, Integer> result = new LinkedHashMap<>();
        for (NeedsTemplateCatalog.Category category : templateCatalog.categories()) {
            BuyerNeeds baseNeeds = adapter.toBuyerNeeds(new RecommendationNeeds(
                    category.id(), List.of(), 1, List.of()));
            Optional<Long> lowest = engine.lowestRecommendedCostWon(baseNeeds, offers, now);
            if (lowest.isEmpty()) {
                continue;
            }
            long rounded = (lowest.get() + WON_PER_MANWON - 1L) / WON_PER_MANWON * WON_PER_MANWON;
            if (rounded <= Integer.MAX_VALUE) {
                result.put(category.id(), (int) rounded);
            }
        }
        return Map.copyOf(result);
    }

    private record Snapshot(Map<String, Integer> prices, long expiresAtMillis) {
    }
}
