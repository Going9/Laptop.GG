package going9.laptopgg.catalog;

import going9.laptopgg.recommendation.AffiliateLinks;
import going9.laptopgg.recommendation.Assessment;
import going9.laptopgg.recommendation.EnginePolicy;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.OfferStatus;
import going9.laptopgg.recommendation.RecommendationEngine;

import java.time.Duration;
import java.time.Instant;

/** Single source of truth for purchase link eligibility and recommendation eligibility. */
public final class PurchaseEligibility {
    private PurchaseEligibility() {
    }

    /** A link readers may be sent to: published, partner link, and currently on sale. */
    public static boolean linkable(LaptopOffer offer) {
        return offer != null
                && offer.active()
                && AffiliateLinks.isPartnerLink(offer.affiliateUrl())
                && offer.offerStatus() == OfferStatus.AVAILABLE;
    }

    /** Full recommendation and structured-data eligibility. */
    public static boolean eligible(
            LaptopOffer offer,
            RecommendationEngine engine,
            EnginePolicy policy,
            Instant now
    ) {
        if (offer == null || offer.id() <= 0 || engine == null || policy == null || now == null) {
            return false;
        }
        if (!linkable(offer)
                || !AffiliateLinks.identifiesOption(offer.sourceProductUrl())
                || !priceFresh(offer, policy.priceMaxAge(), now)) {
            return false;
        }
        Assessment assessment = engine.assess(offer);
        return assessment != null && assessment.specIssues().isEmpty();
    }

    public static boolean priceFresh(LaptopOffer offer, Duration maxAge, Instant now) {
        if (offer == null || maxAge == null || now == null) {
            return false;
        }
        if (offer.priceWon() == null || offer.priceWon() <= 0 || offer.priceCheckedAt() == null) {
            return false;
        }
        if (offer.priceCheckedAt().isAfter(now)) {
            return false;
        }
        return Duration.between(offer.priceCheckedAt(), now).compareTo(maxAge) <= 0;
    }

    public static boolean priceStale(LaptopOffer offer, Duration maxAge, Instant now) {
        if (offer == null || maxAge == null || now == null) {
            return false;
        }
        if (offer.priceCheckedAt() == null) {
            return true;
        }
        return Duration.between(offer.priceCheckedAt(), now).compareTo(maxAge) > 0;
    }

    /**
     * User-facing reason why a detail page cannot offer purchase. Internal status notes are never copied here.
     */
    public static String purchaseBlockedReason(
            LaptopOffer offer,
            RecommendationEngine engine,
            Duration maxAge,
            Instant now
    ) {
        if (offer == null) {
            return null;
        }
        OfferStatus status = offer.offerStatus() == null ? OfferStatus.AVAILABLE : offer.offerStatus();
        switch (status) {
            case SOLD_OUT:
                return "현재 품절된 상품이에요.";
            case MISMATCH:
                return "판매 옵션이 상품 정보와 일치하지 않아요.";
            case HELD:
                return "판매 정보를 확인하는 중이에요.";
            case AVAILABLE:
                break;
        }
        if (!AffiliateLinks.identifiesOption(offer.sourceProductUrl())) {
            return "판매 옵션을 특정할 수 없어요.";
        }
        if (!offer.active() || !AffiliateLinks.isPartnerLink(offer.affiliateUrl())) {
            return "판매 링크를 확인할 수 없어요.";
        }
        if (engine != null) {
            Assessment assessment = engine.assess(offer);
            if (assessment != null && !assessment.specIssues().isEmpty()) {
                return "사양 정보를 확인하는 중이에요.";
            }
        }
        if (!priceFresh(offer, maxAge, now)) {
            return "최근에 확인한 가격이 없어 다시 확인하는 중이에요.";
        }
        return null;
    }
}
