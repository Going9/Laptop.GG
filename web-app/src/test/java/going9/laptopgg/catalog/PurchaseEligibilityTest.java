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
                14, 300, 16, true, 512, 1, 1.2, 60.0, "sRGB 100%");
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
        AdviceService advice = new AdviceService(new PublicCatalog(null), ENGINE, POLICY,
                Clock.fixed(NOW, ZoneOffset.UTC));
        assertThat(advice.linkable(eligible)).isTrue();
        assertThat(advice.eligible(eligible)).isTrue();

        LaptopOffer stale = offer(true, "https://link.coupang.com/a/test", OfferStatus.AVAILABLE, 900_000,
                NOW.minus(Duration.ofHours(49)), "https://www.coupang.com/vp/products/1?itemId=2&vendorItemId=3",
                "Intel Graphics");
        assertThat(PurchaseEligibility.linkable(stale)).isTrue();
        assertThat(PurchaseEligibility.eligible(stale, ENGINE, POLICY, NOW)).isFalse();

        LaptopOffer unverifiedOption = offer(true, "https://link.coupang.com/a/test", OfferStatus.AVAILABLE,
                900_000, NOW.minus(Duration.ofHours(1)), "https://www.coupang.com/vp/products/1",
                "Intel Graphics");
        assertThat(PurchaseEligibility.linkable(unverifiedOption)).isTrue();
        assertThat(PurchaseEligibility.eligible(unverifiedOption, ENGINE, POLICY, NOW)).isFalse();

        LaptopOffer specIssue = new LaptopOffer(1L, "테스트", null, 900_000,
                NOW.minus(Duration.ofHours(1)), "https://link.coupang.com/a/test",
                "https://www.coupang.com/vp/products/1?itemId=2&vendorItemId=3",
                true, OfferStatus.AVAILABLE, "인텔", "Core Ultra 5 125H", "Intel Graphics", 0,
                "Windows 11 Home", 14, 300, 16, true, 512, 1, 0.5, 60.0, "sRGB 100%");
        assertThat(PurchaseEligibility.linkable(specIssue)).isTrue();
        assertThat(PurchaseEligibility.eligible(specIssue, ENGINE, POLICY, NOW)).isFalse();

        for (OfferStatus status : new OfferStatus[]{OfferStatus.SOLD_OUT, OfferStatus.MISMATCH,
                OfferStatus.HELD}) {
            LaptopOffer blocked = offer(true, "https://link.coupang.com/a/test", status, 900_000,
                    NOW.minus(Duration.ofHours(1)),
                    "https://www.coupang.com/vp/products/1?itemId=2&vendorItemId=3", "Intel Graphics");
            assertThat(PurchaseEligibility.linkable(blocked)).isFalse();
            assertThat(PurchaseEligibility.eligible(blocked, ENGINE, POLICY, NOW)).isFalse();
            assertThat(PurchaseEligibility.purchaseBlockedReason(blocked, ENGINE)).isNotBlank()
                    .doesNotContain("내부 메모");
        }

        LaptopOffer inactive = offer(false, "https://link.coupang.com/a/test", OfferStatus.AVAILABLE,
                900_000, NOW.minus(Duration.ofHours(1)),
                "https://www.coupang.com/vp/products/1?itemId=2&vendorItemId=3", "Intel Graphics");
        assertThat(PurchaseEligibility.linkable(inactive)).isFalse();
        assertThat(PurchaseEligibility.eligible(inactive, ENGINE, POLICY, NOW)).isFalse();

        LaptopOffer badLink = offer(true, "https://evil.example/a", OfferStatus.AVAILABLE,
                900_000, NOW.minus(Duration.ofHours(1)),
                "https://www.coupang.com/vp/products/1?itemId=2&vendorItemId=3", "Intel Graphics");
        assertThat(PurchaseEligibility.linkable(badLink)).isFalse();
        assertThat(PurchaseEligibility.eligible(badLink, ENGINE, POLICY, NOW)).isFalse();
    }
}
