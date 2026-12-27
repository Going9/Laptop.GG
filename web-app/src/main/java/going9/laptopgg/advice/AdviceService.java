package going9.laptopgg.advice;

import going9.laptopgg.catalog.InvalidCommandException;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.catalog.PurchaseEligibility;
import going9.laptopgg.catalog.ResourceNotFoundException;
import going9.laptopgg.recommendation.BuyerNeeds;
import going9.laptopgg.recommendation.EnginePolicy;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.Recommendation;
import going9.laptopgg.recommendation.RecommendationEngine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class AdviceService {
    private final PublicCatalog catalog;
    private final RecommendationEngine engine;
    private final EnginePolicy policy;
    private final Clock clock;

    public AdviceService(PublicCatalog catalog, RecommendationEngine engine, EnginePolicy policy, Clock clock) {
        this.catalog = catalog;
        this.engine = engine;
        this.policy = policy;
        this.clock = clock;
    }

    public Recommendation recommend(NeedsForm form) {
        return recommend(form.toBuyerNeeds());
    }

    public Recommendation recommend(NeedsForm form, List<LaptopOffer> offers) {
        return recommend(form.toBuyerNeeds(), offers);
    }

    public Recommendation recommend(BuyerNeeds needs) {
        return recommend(needs, catalog.engineOffers());
    }

    public Recommendation recommend(BuyerNeeds needs, List<LaptopOffer> offers) {
        return engine.recommend(needs, offers, clock.instant());
    }

    public List<LaptopOffer> engineOffers() {
        return catalog.engineOffers();
    }

    public List<LaptopOffer> compareByIds(List<Long> ids) {
        if (ids == null || ids.size() < 2 || ids.size() > 3) {
            throw new InvalidCommandException("비교할 상품은 2~3개를 선택해 주세요.");
        }
        Set<Long> unique = new HashSet<>();
        for (Long id : ids) {
            if (id == null || id <= 0) {
                throw new InvalidCommandException("상품 id를 확인해 주세요.");
            }
            if (!unique.add(id)) {
                throw new InvalidCommandException("같은 상품을 중복으로 비교할 수 없어요.");
            }
        }
        List<LaptopOffer> offers = catalog.publishedOffersByIds(ids);
        if (offers.size() != ids.size()) {
            for (Long id : ids) {
                if (catalog.findPublishedOffer(id).isEmpty()) {
                    throw new ResourceNotFoundException("Laptop", id);
                }
            }
            throw new ResourceNotFoundException("Laptop", ids);
        }
        return offers;
    }

    public boolean linkable(LaptopOffer offer) {
        return PurchaseEligibility.linkable(offer);
    }

    public boolean eligible(LaptopOffer offer) {
        return PurchaseEligibility.eligible(offer, engine, policy, clock.instant());
    }

    public EnginePolicy policy() {
        return policy;
    }

    public Instant now() {
        return clock.instant();
    }
}
