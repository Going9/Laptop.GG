package going9.laptopgg.catalog;

import going9.laptopgg.advice.AdviceService;
import going9.laptopgg.recommendation.EnginePolicy;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.OfferStatus;
import going9.laptopgg.recommendation.RecommendationEngine;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class PurchaseEligibilityTest {
    private static final Instant NOW = Instant.parse("2026-12-25T12:00:00Z");
    private static final EnginePolicy POLICY = EnginePolicy.defaults();
    private static final RecommendationEngine ENGINE = new RecommendationEngine(POLICY);

    private static LaptopOffer offer(boolean active, String affiliateUrl, OfferStatus status,
                                     Integer price, Instant checkedAt, String sourceUrl,
                                     String gpu) {
        return new LaptopOffer(1L, "테스트", null, price, checkedAt, affiliateUrl, sourceUrl,
                active, status, "인텔", "Core Ultra 5 125H", gpu, 0, "Windows 11 Home",
                14, 300, 16, true, 512, 1, 1.2, 60.0, "sRGB 100%", null, null, null);
    }

    private static LaptopOffer eligibleOffer() {
        return offer(true, "https://link.coupang.com/a/test", OfferStatus.AVAILABLE, 900_000,
                NOW.minus(Duration.ofHours(1)), "https://www.coupang.com/vp/products/1?itemId=2&vendorItemId=3",
                "Intel Graphics");
    }

    @Test
    void linkableAndEligibleAreSeparateDecisions() {
        LaptopOffer eligible = eligibleOffer();
        assertThat(PurchaseEligibility.linkable(eligible)).isTrue();
        assertThat(PurchaseEligibility.eligible(eligible, ENGINE, POLICY, NOW)).isTrue();
        assertThat(PurchaseEligibility.purchaseBlockedReason(
                eligible, ENGINE, POLICY.priceMaxAge(), NOW)).isNull();
        assertReasonMatchesEligibility(eligible);
        AdviceService advice = new AdviceService(new PublicCatalog(null), ENGINE, POLICY,
                Clock.fixed(NOW, ZoneOffset.UTC));
        assertThat(advice.linkable(eligible)).isTrue();
        assertThat(advice.eligible(eligible)).isTrue();

        LaptopOffer stale = offer(true, "https://link.coupang.com/a/test", OfferStatus.AVAILABLE, 900_000,
                NOW.minus(Duration.ofHours(49)), "https://www.coupang.com/vp/products/1?itemId=2&vendorItemId=3",
                "Intel Graphics");
        assertThat(PurchaseEligibility.linkable(stale)).isTrue();
        assertThat(PurchaseEligibility.eligible(stale, ENGINE, POLICY, NOW)).isFalse();
        assertThat(PurchaseEligibility.purchaseBlockedReason(
                stale, ENGINE, POLICY.priceMaxAge(), NOW))
                .isEqualTo("최근에 확인한 가격이 없어 다시 확인하는 중이에요.");
        assertReasonMatchesEligibility(stale);

        LaptopOffer unverifiedOption = offer(true, "https://link.coupang.com/a/test", OfferStatus.AVAILABLE,
                900_000, NOW.minus(Duration.ofHours(1)), "https://www.coupang.com/vp/products/1",
                "Intel Graphics");
        assertThat(PurchaseEligibility.linkable(unverifiedOption)).isTrue();
        assertThat(PurchaseEligibility.eligible(unverifiedOption, ENGINE, POLICY, NOW)).isFalse();
        assertThat(PurchaseEligibility.purchaseBlockedReason(
                unverifiedOption, ENGINE, POLICY.priceMaxAge(), NOW)).contains("옵션");
        assertReasonMatchesEligibility(unverifiedOption);

        LaptopOffer specIssue = new LaptopOffer(1L, "테스트", null, 900_000,
                NOW.minus(Duration.ofHours(1)), "https://link.coupang.com/a/test",
                "https://www.coupang.com/vp/products/1?itemId=2&vendorItemId=3",
                true, OfferStatus.AVAILABLE, "인텔", "Core Ultra 5 125H", "Intel Graphics", 0,
                "Windows 11 Home", 14, 300, 16, true, 512, 1, 0.5, 60.0, "sRGB 100%", null, null, null);
        assertThat(PurchaseEligibility.linkable(specIssue)).isTrue();
        assertThat(PurchaseEligibility.eligible(specIssue, ENGINE, POLICY, NOW)).isFalse();
        assertThat(PurchaseEligibility.purchaseBlockedReason(
                specIssue, ENGINE, POLICY.priceMaxAge(), NOW)).contains("사양");
        assertReasonMatchesEligibility(specIssue);

        for (OfferStatus status : new OfferStatus[]{OfferStatus.SOLD_OUT, OfferStatus.MISMATCH,
                OfferStatus.HELD}) {
            LaptopOffer blocked = offer(true, "https://link.coupang.com/a/test", status, 900_000,
                    NOW.minus(Duration.ofHours(1)),
                    "https://www.coupang.com/vp/products/1?itemId=2&vendorItemId=3", "Intel Graphics");
            assertThat(PurchaseEligibility.linkable(blocked)).isFalse();
            assertThat(PurchaseEligibility.eligible(blocked, ENGINE, POLICY, NOW)).isFalse();
            assertThat(PurchaseEligibility.purchaseBlockedReason(
                    blocked, ENGINE, POLICY.priceMaxAge(), NOW)).isNotBlank()
                    .doesNotContain("내부 메모");
            assertReasonMatchesEligibility(blocked);
        }

        LaptopOffer inactive = offer(false, "https://link.coupang.com/a/test", OfferStatus.AVAILABLE,
                900_000, NOW.minus(Duration.ofHours(1)),
                "https://www.coupang.com/vp/products/1?itemId=2&vendorItemId=3", "Intel Graphics");
        assertThat(PurchaseEligibility.linkable(inactive)).isFalse();
        assertThat(PurchaseEligibility.eligible(inactive, ENGINE, POLICY, NOW)).isFalse();
        assertThat(PurchaseEligibility.purchaseBlockedReason(
                inactive, ENGINE, POLICY.priceMaxAge(), NOW)).contains("판매 링크");
        assertReasonMatchesEligibility(inactive);

        LaptopOffer badLink = offer(true, "https://evil.example/a", OfferStatus.AVAILABLE,
                900_000, NOW.minus(Duration.ofHours(1)),
                "https://www.coupang.com/vp/products/1?itemId=2&vendorItemId=3", "Intel Graphics");
        assertThat(PurchaseEligibility.linkable(badLink)).isFalse();
        assertThat(PurchaseEligibility.eligible(badLink, ENGINE, POLICY, NOW)).isFalse();
        assertThat(PurchaseEligibility.purchaseBlockedReason(
                badLink, ENGINE, POLICY.priceMaxAge(), NOW)).contains("판매 링크");
        assertReasonMatchesEligibility(badLink);
    }

    @Test
    void priceFreshnessBoundaryMissingValuesAndReasonPriority() {
        String priceReason = "최근에 확인한 가격이 없어 다시 확인하는 중이에요.";
        String validSource = "https://www.coupang.com/vp/products/1?itemId=2&vendorItemId=3";
        String partnerLink = "https://link.coupang.com/a/test";

        LaptopOffer exactly48Hours = offer(true, partnerLink, OfferStatus.AVAILABLE, 900_000,
                NOW.minus(Duration.ofHours(48)), validSource, "Intel Graphics");
        assertThat(PurchaseEligibility.priceFresh(exactly48Hours, POLICY.priceMaxAge(), NOW)).isTrue();
        assertThat(PurchaseEligibility.eligible(exactly48Hours, ENGINE, POLICY, NOW)).isTrue();
        assertThat(PurchaseEligibility.purchaseBlockedReason(
                exactly48Hours, ENGINE, POLICY.priceMaxAge(), NOW)).isNull();
        assertReasonMatchesEligibility(exactly48Hours);

        LaptopOffer over48Hours = offer(true, partnerLink, OfferStatus.AVAILABLE, 900_000,
                NOW.minus(Duration.ofHours(48)).minusSeconds(1), validSource, "Intel Graphics");
        assertThat(PurchaseEligibility.priceFresh(over48Hours, POLICY.priceMaxAge(), NOW)).isFalse();
        assertThat(PurchaseEligibility.eligible(over48Hours, ENGINE, POLICY, NOW)).isFalse();
        assertThat(PurchaseEligibility.purchaseBlockedReason(
                over48Hours, ENGINE, POLICY.priceMaxAge(), NOW)).isEqualTo(priceReason);
        assertReasonMatchesEligibility(over48Hours);

        LaptopOffer nullPrice = offer(true, partnerLink, OfferStatus.AVAILABLE, null,
                NOW.minus(Duration.ofHours(1)), validSource, "Intel Graphics");
        assertThat(PurchaseEligibility.purchaseBlockedReason(
                nullPrice, ENGINE, POLICY.priceMaxAge(), NOW)).isEqualTo(priceReason);
        assertReasonMatchesEligibility(nullPrice);

        LaptopOffer nullCheckedAt = offer(true, partnerLink, OfferStatus.AVAILABLE, 900_000,
                null, validSource, "Intel Graphics");
        assertThat(PurchaseEligibility.purchaseBlockedReason(
                nullCheckedAt, ENGINE, POLICY.priceMaxAge(), NOW)).isEqualTo(priceReason);
        assertReasonMatchesEligibility(nullCheckedAt);

        LaptopOffer futureCheckedAt = offer(true, partnerLink, OfferStatus.AVAILABLE, 900_000,
                NOW.plusSeconds(1), validSource, "Intel Graphics");
        assertThat(PurchaseEligibility.purchaseBlockedReason(
                futureCheckedAt, ENGINE, POLICY.priceMaxAge(), NOW)).isEqualTo(priceReason);
        assertReasonMatchesEligibility(futureCheckedAt);

        LaptopOffer heldExpired = offer(true, partnerLink, OfferStatus.HELD, 900_000,
                NOW.minus(Duration.ofHours(49)), validSource, "Intel Graphics");
        assertThat(PurchaseEligibility.purchaseBlockedReason(
                heldExpired, ENGINE, POLICY.priceMaxAge(), NOW)).isEqualTo("판매 정보를 확인하는 중이에요.");
        assertReasonMatchesEligibility(heldExpired);

        LaptopOffer optionExpired = offer(true, partnerLink, OfferStatus.AVAILABLE, 900_000,
                NOW.minus(Duration.ofHours(49)), "https://www.coupang.com/vp/products/1",
                "Intel Graphics");
        assertThat(PurchaseEligibility.purchaseBlockedReason(
                optionExpired, ENGINE, POLICY.priceMaxAge(), NOW)).isEqualTo("판매 옵션을 특정할 수 없어요.");
        assertReasonMatchesEligibility(optionExpired);
    }

    private static void assertReasonMatchesEligibility(LaptopOffer offer) {
        String reason = PurchaseEligibility.purchaseBlockedReason(
                offer, ENGINE, POLICY.priceMaxAge(), NOW);
        boolean eligible = PurchaseEligibility.eligible(offer, ENGINE, POLICY, NOW);
        assertThat(reason == null).as("blocked reason null matches eligible").isEqualTo(eligible);
    }
}
