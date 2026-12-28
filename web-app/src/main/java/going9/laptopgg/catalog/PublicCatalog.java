package going9.laptopgg.catalog;

import going9.laptopgg.recommendation.EnginePolicy;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.RecommendationEngine;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Read-only projection. Unpublished and legacy rows are never part of the public directory. */
@Service
@Transactional(readOnly = true)
public class PublicCatalog {
    private final LaptopRepository repository;
    private final RecommendationEngine engine;
    private final EnginePolicy policy;
    private final Clock clock;

    @Autowired
    public PublicCatalog(LaptopRepository repository, RecommendationEngine engine,
                         EnginePolicy policy, Clock clock) {
        this.repository = repository;
        this.engine = engine;
        this.policy = policy;
        this.clock = clock;
    }

    public PublicCatalog(LaptopRepository repository) {
        this(repository, null, null, null);
    }

    public List<PublicCatalogCard> publishedByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return new ArrayList<>();
        }
        return new ArrayList<>(repository.findPublishedCardsByIds(ids));
    }

    public List<Long> publishedIds() {
        return repository.findPublishedIds();
    }

    public List<PublicCatalogCard> affordableEligible(int limit) {
        if (limit <= 0 || engine == null || policy == null || clock == null) {
            return List.of();
        }
        return affordableEligible(publishedForDirectory(), limit);
    }

    public List<PublicCatalogCard> affordableEligible(List<PublishedLaptop> rows, int limit) {
        if (limit <= 0 || engine == null || policy == null || clock == null || rows == null) {
            return List.of();
        }
        Instant now = clock.instant();
        return rows.stream()
                .filter(row -> row.card().getVisiblePrice() != null)
                .filter(row -> PurchaseEligibility.eligible(row.offer(), engine, policy, now))
                .sorted(Comparator
                        .comparing((PublishedLaptop row) -> row.offer().priceWon(),
                                Comparator.nullsLast(Integer::compareTo))
                        .thenComparingLong(row -> row.offer().id()))
                .limit(limit)
                .map(PublishedLaptop::card)
                .toList();
    }

    public List<LaptopOffer> engineOffers() {
        return repository.findPublishedForEngine().stream().map(LaptopOfferMapper::toOffer).toList();
    }

    public List<PublishedLaptop> publishedForDirectory() {
        return repository.findPublishedForEngine().stream()
                .map(laptop -> new PublishedLaptop(LaptopOfferMapper.toOffer(laptop), card(laptop)))
                .toList();
    }

    public Optional<LaptopOffer> findPublishedOffer(Long id) {
        if (id == null || id <= 0) {
            return Optional.empty();
        }
        return repository.findById(id)
                .filter(laptop -> laptop.isAffiliateActive() && laptop.getAffiliateUrl() != null)
                .map(LaptopOfferMapper::toOffer);
    }

    public List<LaptopOffer> publishedOffersByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        Map<Long, Laptop> rows = new HashMap<>();
        for (Laptop laptop : repository.findAllById(ids)) {
            if (laptop.isAffiliateActive() && laptop.getAffiliateUrl() != null && laptop.getId() != null) {
                rows.put(laptop.getId(), laptop);
            }
        }
        List<LaptopOffer> ordered = new ArrayList<>();
        for (Long id : ids) {
            Laptop laptop = rows.get(id);
            if (laptop != null) {
                ordered.add(LaptopOfferMapper.toOffer(laptop));
            }
        }
        return ordered;
    }

    public Map<Long, PublicCatalogCard> cardsByIds(Collection<Long> ids) {
        Map<Long, PublicCatalogCard> result = new LinkedHashMap<>();
        for (PublicCatalogCard card : publishedByIds(ids)) {
            result.put(card.id(), card);
        }
        return result;
    }

    public static PublicCatalogCard card(Laptop laptop) {
        String image = "/image-placeholder.svg".equals(laptop.getImageUrl()) ? null : laptop.getImageUrl();
        return new PublicCatalogCard(
                laptop.getId(),
                laptop.getName(),
                image,
                laptop.getPrice(),
                laptop.getCpu(),
                laptop.getRamSize(),
                laptop.getStorageCapacity(),
                laptop.getPriceCheckedAt(),
                laptop.getResolution(),
                laptop.getCpuManufacturer(),
                laptop.getOs(),
                laptop.getScreenSize());
    }

    public record PublishedLaptop(LaptopOffer offer, PublicCatalogCard card) {
    }
}
