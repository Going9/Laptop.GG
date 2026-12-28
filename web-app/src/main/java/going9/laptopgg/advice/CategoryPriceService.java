package going9.laptopgg.advice;

import going9.laptopgg.ai.NeedsTemplateCatalog;
import going9.laptopgg.ai.NeedsTemplateMerger;
import going9.laptopgg.ai.NeedsTemplateResult;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.catalog.PurchaseEligibility;
import going9.laptopgg.recommendation.Condition;
import going9.laptopgg.recommendation.EnginePolicy;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.Manufacturer;
import going9.laptopgg.recommendation.RecommendationEngine;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Computes and caches the lowest eligible total cost for each category's base template. */
@Service
public class CategoryPriceService {
    private static final Duration TTL = Duration.ofMinutes(10);
    private static final int WON_PER_MANWON = 10_000;

    private final PublicCatalog catalog;
    private final RecommendationEngine engine;
    private final EnginePolicy policy;
    private final Clock clock;
    private final NeedsTemplateCatalog templateCatalog;
    private volatile Snapshot snapshot;

    public CategoryPriceService(PublicCatalog catalog, RecommendationEngine engine, EnginePolicy policy,
                                Clock clock, NeedsTemplateCatalog templateCatalog) {
        this.catalog = catalog;
        this.engine = engine;
        this.policy = policy;
        this.clock = clock;
        this.templateCatalog = templateCatalog;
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

    private Map<String, Integer> compute(List<LaptopOffer> offers, java.time.Instant now) {
        LinkedHashMap<String, Integer> result = new LinkedHashMap<>();
        for (NeedsTemplateCatalog.Category category : templateCatalog.categories()) {
            NeedsTemplateResult template = NeedsTemplateMerger.merge(
                    templateCatalog, category.id(), List.of(), List.of());
            Integer lowest = null;
            for (LaptopOffer offer : offers) {
                if (offer.priceWon() == null || offer.priceWon() <= 0) {
                    continue;
                }
                if (!PurchaseEligibility.eligible(offer, engine, policy, now)) {
                    continue;
                }
                if (!matchesBase(template, offer)) {
                    continue;
                }
                if (lowest == null || offer.priceWon() < lowest) {
                    lowest = offer.priceWon();
                }
            }
            if (lowest != null) {
                result.put(category.id(), (int) (((long) lowest + WON_PER_MANWON - 1L)
                        / WON_PER_MANWON * WON_PER_MANWON));
            }
        }
        return Map.copyOf(result);
    }

    private boolean matchesBase(NeedsTemplateResult template, LaptopOffer offer) {
        Object osValue = baseMust(template, "os");
        if (osValue instanceof List<?> allowed && !acceptsOs(offer.os(), allowed)) {
            return false;
        }
        for (NeedsTemplateCatalog.Field field : templateCatalog.fields()) {
            if ("os".equals(field.key())) {
                continue;
            }
            Object desired = baseMust(template, field.key());
            if (desired == null) {
                continue;
            }
            var condition = Condition.fromKey(field.key());
            if (condition.isEmpty()) {
                continue;
            }
            Object actual = condition.get().valueOf(offer);
            if (actual == null || !satisfied(condition.get(), desired, actual)) {
                return false;
            }
        }
        return true;
    }

    private static boolean satisfied(Condition condition, Object desired, Object actual) {
        return switch (condition.direction()) {
            case MIN, MAX -> {
                if (desired instanceof Number wanted && actual instanceof Number value) {
                    yield condition.direction() == Condition.Direction.MIN
                            ? value.doubleValue() >= wanted.doubleValue() - 1e-9
                            : value.doubleValue() <= wanted.doubleValue() + 1e-9;
                }
                yield desired.equals(actual);
            }
            case EQUALS -> desired.equals(actual);
            case INCLUDE -> containsManufacturer(desired, actual);
            case EXCLUDE -> !containsManufacturer(desired, actual);
        };
    }

    private static boolean containsManufacturer(Object desired, Object actual) {
        Manufacturer target = normalizeManufacturer(actual);
        if (target == null) {
            return false;
        }
        if (desired instanceof java.util.Collection<?> collection) {
            for (Object item : collection) {
                if (target == normalizeManufacturer(item)) {
                    return true;
                }
            }
            return false;
        }
        return target == normalizeManufacturer(desired);
    }

    private static Manufacturer normalizeManufacturer(Object value) {
        if (value instanceof Manufacturer manufacturer) {
            return manufacturer;
        }
        if (value instanceof String text) {
            return Manufacturer.fromText(text).orElse(null);
        }
        return null;
    }

    private static Object baseMust(NeedsTemplateResult template, String key) {
        NeedsTemplateResult.FieldValue value = template.fields().get(key);
        return value == null ? null : value.must();
    }

    private static boolean acceptsOs(String raw, List<?> allowed) {
        if (raw == null) {
            return false;
        }
        String lower = raw.toLowerCase(Locale.ROOT);
        String compact = lower.replaceAll("\\s+", "");
        boolean mac = compact.startsWith("macos");
        boolean windows = compact.contains("윈도우") || compact.contains("windows");
        boolean none = compact.contains("freedos") || compact.contains("프리도스")
                || compact.contains("미포함") || compact.contains("리눅스") || compact.contains("linux");
        if (mac) {
            return allowed.contains("MACOS");
        }
        if (windows) {
            return allowed.contains("WINDOWS_PREINSTALLED");
        }
        if (none) {
            return allowed.contains("WINDOWS_SELF_INSTALL");
        }
        return false;
    }

    private record Snapshot(Map<String, Integer> prices, long expiresAtMillis) {
    }
}
