package going9.laptopgg.catalog;

import going9.laptopgg.pricing.LaptopOfferPriceHistory;
import going9.laptopgg.pricing.LaptopOfferPriceHistoryRepository;
import going9.laptopgg.pricing.LaptopPriceFreshnessPolicy;
import going9.laptopgg.pricing.PriceRecord;
import going9.laptopgg.recommendation.Assessment;
import going9.laptopgg.recommendation.Fit;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.OfferStatus;
import going9.laptopgg.recommendation.Purpose;
import going9.laptopgg.recommendation.RecommendationEngine;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class LaptopDetailServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-25T00:00:00Z");
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    @Test
    void checkedPriceAndDateStayVisibleEvenWhenStaleOrNotLinkable() {
        LaptopRepository repository = mock(LaptopRepository.class);
        LaptopDetailService service = service(repository, false);
        Laptop fresh = laptop(1L, NOW);
        when(repository.findById(1L)).thenReturn(Optional.of(fresh));
        assertThat(service.get(1L).price()).isEqualTo(1_490_000);

        Laptop stale = laptop(2L, NOW.minusSeconds(49 * 3600));
        when(repository.findById(2L)).thenReturn(Optional.of(stale));
        LaptopDetail notLinkable = service.get(2L);
        assertThat(notLinkable.price()).isEqualTo(1_490_000);
        assertThat(notLinkable.affiliatePriceDate()).isEqualTo("2026-12-23");
        assertThat(notLinkable.affiliatePriceFresh()).isFalse();
        assertThat(notLinkable.priceStale()).isTrue();
        assertThat(notLinkable.affiliateUrl()).isNull();

        stale.setAffiliateUrl("https://link.coupang.com/a/example");
        stale.setAffiliateActive(true);
        stale.setOfferStatus(OfferStatus.HELD);
        LaptopDetail held = service.get(2L);
        assertThat(held.price()).isEqualTo(1_490_000);
        assertThat(held.affiliatePriceDate()).isEqualTo("2026-12-23");
        assertThat(held.affiliatePriceFresh()).isFalse();
        assertThat(held.priceStale()).isTrue();
        assertThat(held.affiliateUrl()).isNull();
        assertThat(held.purchaseBlockedReason()).contains("확인");
    }

    @Test
    void uncheckedOrNonPositivePriceIsUnavailableWithoutStaleNote() {
        LaptopRepository repository = mock(LaptopRepository.class);
        LaptopDetailService service = service(repository, false);
        Laptop unchecked = linkedLaptop(1L, null);
        when(repository.findById(1L)).thenReturn(Optional.of(unchecked));
        LaptopDetail uncheckedDetail = service.get(1L);
        assertThat(uncheckedDetail.price()).isNull();
        assertThat(uncheckedDetail.affiliatePriceDate()).isNull();
        assertThat(uncheckedDetail.priceStale()).isFalse();

        Laptop zero = linkedLaptop(2L, NOW.minusSeconds(49 * 3600));
        zero.setPrice(0);
        when(repository.findById(2L)).thenReturn(Optional.of(zero));
        LaptopDetail zeroDetail = service.get(2L);
        assertThat(zeroDetail.price()).isNull();
        assertThat(zeroDetail.affiliatePriceDate()).isNull();
        assertThat(zeroDetail.priceStale()).isFalse();
    }

    @Test
    void detailAddsLinkableUrlStalenessAndSafeBlockedReasons() {
        LaptopRepository repository = mock(LaptopRepository.class);
        LaptopDetailService service = service(repository, false);

        Laptop fresh = linkedLaptop(1L, NOW);
        when(repository.findById(1L)).thenReturn(Optional.of(fresh));
        LaptopDetail available = service.get(1L);
        assertThat(available.affiliateUrl()).isEqualTo("https://link.coupang.com/a/example");
        assertThat(available.priceStale()).isFalse();
        assertThat(available.purchaseBlockedReason()).isNull();

        Laptop stale = linkedLaptop(2L, NOW.minusSeconds(49 * 3600));
        when(repository.findById(2L)).thenReturn(Optional.of(stale));
        LaptopDetail staleDetail = service.get(2L);
        assertThat(staleDetail.priceStale()).isTrue();
        assertThat(staleDetail.affiliateUrl()).isNull();
        assertThat(staleDetail.purchaseBlockedReason())
                .isEqualTo("최근에 확인한 가격이 없어 다시 확인하는 중이에요.");
        assertThat(staleDetail.price()).isEqualTo(1_490_000);
        assertThat(staleDetail.affiliatePriceDate()).isEqualTo("2026-12-23");
        assertThat(staleDetail.affiliatePriceFresh()).isFalse();

        Laptop soldOut = linkedLaptop(3L, NOW);
        soldOut.setOfferStatus(OfferStatus.SOLD_OUT);
        soldOut.setOfferStatusNote("내부 메모");
        when(repository.findById(3L)).thenReturn(Optional.of(soldOut));
        LaptopDetail soldOutDetail = service.get(3L);
        assertThat(soldOutDetail.affiliateUrl()).isNull();
        assertThat(soldOutDetail.purchaseBlockedReason()).contains("품절").doesNotContain("내부 메모");

        Laptop mismatch = linkedLaptop(4L, NOW);
        mismatch.setOfferStatus(OfferStatus.MISMATCH);
        mismatch.setOfferStatusNote("내부 메모");
        when(repository.findById(4L)).thenReturn(Optional.of(mismatch));
        LaptopDetail mismatchDetail = service.get(4L);
        assertThat(mismatchDetail.affiliateUrl()).isNull();
        assertThat(mismatchDetail.purchaseBlockedReason()).contains("옵션").doesNotContain("내부 메모");

        Laptop held = linkedLaptop(5L, NOW);
        held.setOfferStatus(OfferStatus.HELD);
        held.setOfferStatusNote("내부 메모");
        when(repository.findById(5L)).thenReturn(Optional.of(held));
        LaptopDetail heldDetail = service.get(5L);
        assertThat(heldDetail.affiliateUrl()).isNull();
        assertThat(heldDetail.purchaseBlockedReason()).contains("확인").doesNotContain("내부 메모");

        Laptop badLink = linkedLaptop(6L, NOW);
        badLink.setAffiliateUrl("https://evil.example/a");
        when(repository.findById(6L)).thenReturn(Optional.of(badLink));
        assertThat(service.get(6L).affiliateUrl()).isNull();

        Laptop noOption = linkedLaptop(7L, NOW);
        noOption.setSourceProductUrl("https://www.coupang.com/vp/products/7");
        when(repository.findById(7L)).thenReturn(Optional.of(noOption));
        LaptopDetail noOptionDetail = service.get(7L);
        assertThat(noOptionDetail.purchaseBlockedReason()).contains("옵션");
        assertThat(noOptionDetail.affiliateUrl()).isNull();

        Laptop unchecked = linkedLaptop(8L, null);
        when(repository.findById(8L)).thenReturn(Optional.of(unchecked));
        LaptopDetail uncheckedDetail = service.get(8L);
        assertThat(uncheckedDetail.affiliateUrl()).isNull();
        assertThat(uncheckedDetail.affiliatePriceDate()).isNull();
        assertThat(uncheckedDetail.purchaseBlockedReason())
                .isEqualTo("최근에 확인한 가격이 없어 다시 확인하는 중이에요.");
        assertThat(uncheckedDetail.price()).isNull();
        assertThat(uncheckedDetail.priceStale()).isFalse();
    }

    @Test
    void staleAffiliatePriceKeepsPriceDateAndHistoryWhileHidingLink() {
        LaptopRepository repository = mock(LaptopRepository.class);
        LaptopOfferPriceHistoryRepository offerPrices = mock(LaptopOfferPriceHistoryRepository.class);
        RecommendationEngine engine = mock(RecommendationEngine.class);
        when(engine.assess(any())).thenReturn(new Assessment(Map.of(), 3, 1, List.of()));
        Laptop stale = linkedLaptop(2L, NOW.minusSeconds(49 * 3600));
        when(repository.findById(2L)).thenReturn(Optional.of(stale));
        when(repository.findPublishedForEngine()).thenReturn(List.of());
        Instant capturedAt = NOW.minusSeconds(3600);
        when(offerPrices.findTop100ByLaptopIdAndAffiliateUrlOrderByCapturedAtDescIdDesc(
                2L, "https://link.coupang.com/a/example"))
                .thenReturn(List.of(new LaptopOfferPriceHistory(
                        stale, "https://link.coupang.com/a/example", 1_400_000, capturedAt)));
        LaptopDetailService service = new LaptopDetailService(
                repository,
                new LaptopPriceFreshnessPolicy(clock, Duration.ofHours(48)),
                offerPrices,
                engine,
                false);

        LaptopDetailPageData page = service.getPage(2L);

        assertThat(page.detail().affiliateUrl()).isNull();
        assertThat(page.detail().purchaseBlockedReason())
                .isEqualTo("최근에 확인한 가격이 없어 다시 확인하는 중이에요.");
        assertThat(page.detail().price()).isEqualTo(1_490_000);
        assertThat(page.detail().affiliatePriceDate()).isEqualTo("2026-12-23");
        assertThat(page.detail().affiliatePriceFresh()).isFalse();
        assertThat(page.detail().priceStale()).isTrue();
        assertThat(page.priceHistory()).containsExactly(new PriceRecord(1_400_000, capturedAt));
        verify(offerPrices).findTop100ByLaptopIdAndAffiliateUrlOrderByCapturedAtDescIdDesc(
                2L, "https://link.coupang.com/a/example");
    }

    @Test
    void similarProductsRanksFitThenPriceAndSkipsSelfAndSameFamily() {
        LaptopRepository repository = mock(LaptopRepository.class);
        LaptopOfferPriceHistoryRepository offerPrices = mock(LaptopOfferPriceHistoryRepository.class);
        RecommendationEngine engine = mock(RecommendationEngine.class);
        Laptop current = laptop(1L, NOW);
        current.setModelFamily("FAMILY-A");
        current.setPrice(1_490_000);
        Laptop sameFamily = laptop(2L, NOW);
        sameFamily.setModelFamily("FAMILY-A");
        sameFamily.setPrice(1_490_000);
        Laptop expensiveSameFit = laptop(10L, NOW);
        expensiveSameFit.setPrice(1_990_000);
        Laptop closerCheaper = laptop(11L, NOW);
        closerCheaper.setPrice(1_590_000);
        Laptop closerPricier = laptop(12L, NOW);
        closerPricier.setPrice(1_390_000);
        Laptop oneFitAwayExactPrice = laptop(13L, NOW);
        oneFitAwayExactPrice.setPrice(1_490_000);
        Laptop twoFitsAway = laptop(14L, NOW);
        twoFitsAway.setPrice(1_490_000);
        Laptop threeFitsAway = laptop(15L, NOW);
        threeFitsAway.setPrice(1_490_000);
        Laptop missingPrice = laptop(16L, NOW);
        missingPrice.setPrice(null);

        Map<Long, Assessment> assessments = Map.of(
                1L, assessment(Fit.SUFFICIENT),
                2L, assessment(Fit.SUFFICIENT),
                10L, assessment(Fit.SUFFICIENT),
                11L, assessment(Fit.SUFFICIENT),
                12L, assessment(Fit.SUFFICIENT),
                13L, assessment(Fit.POSSIBLE),
                14L, assessment(Fit.INSUFFICIENT),
                15L, assessment(Fit.UNKNOWN),
                16L, assessment(Fit.SUFFICIENT));
        when(repository.findById(1L)).thenReturn(Optional.of(current));
        when(repository.findPublishedForEngine()).thenReturn(List.of(
                current, sameFamily, expensiveSameFit, closerCheaper, closerPricier,
                oneFitAwayExactPrice, twoFitsAway, threeFitsAway, missingPrice));
        when(offerPrices.findTop100ByLaptopIdAndAffiliateUrlOrderByCapturedAtDescIdDesc(any(), any()))
                .thenReturn(List.of());
        when(engine.assess(any())).thenAnswer(invocation ->
                assessments.get(invocation.<LaptopOffer>getArgument(0).id()));
        when(engine.generalCautions(any())).thenReturn(List.of());
        LaptopDetailService service = new LaptopDetailService(
                repository,
                new LaptopPriceFreshnessPolicy(clock, Duration.ofHours(48)),
                offerPrices,
                engine,
                false);

        LaptopDetailPageData page = service.getPage(1L);

        assertThat(page.sameFamilyConfigurations()).extracting(PublicCatalogCard::id)
                .containsExactly(2L);
        assertThat(page.similarProducts()).extracting(PublicCatalogCard::id)
                .containsExactly(11L, 12L, 10L);
    }

    private static Assessment assessment(Fit documentFit) {
        return new Assessment(Map.of(Purpose.DOCUMENT, documentFit), 3, 1, List.of());
    }

    @Test
    void detailQueryRejectsInvalidLaptopIdBeforePersistence() {
        LaptopRepository repository = mock(LaptopRepository.class);
        LaptopDetailService service = service(repository, true);

        assertThatThrownBy(() -> service.get(0L))
                .isInstanceOf(InvalidCommandException.class);
        verifyNoInteractions(repository);
    }

    private LaptopDetailService service(LaptopRepository repository, boolean affiliateOnly) {
        RecommendationEngine engine = mock(RecommendationEngine.class);
        when(engine.assess(any())).thenReturn(new Assessment(java.util.Map.of(), 3, 1, List.of()));
        return new LaptopDetailService(
                repository,
                new LaptopPriceFreshnessPolicy(clock, Duration.ofHours(48)),
                mock(LaptopOfferPriceHistoryRepository.class),
                engine,
                affiliateOnly);
    }

    private Laptop linkedLaptop(long id, Instant checkedAt) {
        Laptop laptop = laptop(id, checkedAt);
        laptop.setAffiliateUrl("https://link.coupang.com/a/example");
        laptop.setAffiliateActive(true);
        laptop.setSourceProductUrl("https://www.coupang.com/vp/products/123?itemId=4&vendorItemId=5");
        laptop.setOfferStatus(OfferStatus.AVAILABLE);
        return laptop;
    }

    private Laptop laptop(long id, Instant checkedAt) {
        Laptop laptop = new Laptop();
        laptop.setId(id);
        laptop.setName("테스트 노트북");
        laptop.setImageUrl("https://example.com/laptop.jpg");
        laptop.setDetailPage("https://prod.danawa.com/info/?pcode=1&cate=112758");
        laptop.setPrice(1_490_000);
        laptop.setPriceCheckedAt(checkedAt);
        laptop.setCpuManufacturer("인텔");
        laptop.setCpu("Core Ultra");
        laptop.setOs("윈도우11홈");
        laptop.setScreenSize(14);
        laptop.setResolution("1920x1200");
        laptop.setBrightness(300);
        laptop.setRefreshRate(60);
        laptop.setRamSize(16);
        laptop.setRamType("LPDDR5X");
        laptop.setIsRamReplaceable(false);
        laptop.setGraphicsType("Intel Graphics");
        laptop.setTgp(0);
        laptop.setThunderboltCount(1);
        laptop.setUsbCCount(2);
        laptop.setUsbACount(1);
        laptop.setSdCard(null);
        laptop.setIsSupportsPdCharging(true);
        laptop.setBatteryCapacity(60.0);
        laptop.setStorageCapacity(512);
        laptop.setStorageSlotCount(1);
        laptop.setWeight(1.2);
        laptop.setUsage(List.of("사무/인강용"));
        return laptop;
    }
}
