package going9.laptopgg.catalog;

import going9.laptopgg.pricing.LaptopOfferPriceHistoryRepository;
import going9.laptopgg.pricing.LaptopPriceFreshnessPolicy;
import going9.laptopgg.pricing.PriceRecord;
import going9.laptopgg.recommendation.Assessment;
import going9.laptopgg.recommendation.Fit;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.Purpose;
import going9.laptopgg.recommendation.RecommendationEngine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

@Service
public class LaptopDetailService {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final LaptopRepository laptops;
    private final LaptopPriceFreshnessPolicy priceFreshness;
    private final LaptopOfferPriceHistoryRepository offerPrices;
    private final LaptopSpecEvidenceRepository specEvidence;
    private final RecommendationEngine engine;
    private final boolean affiliateOnly;

    public LaptopDetailService(
            LaptopRepository laptops,
            LaptopPriceFreshnessPolicy priceFreshness,
            LaptopOfferPriceHistoryRepository offerPrices,
            LaptopSpecEvidenceRepository specEvidence,
            RecommendationEngine engine,
            @Value("${LAPTOPGG_AFFILIATE_ONLY:true}") boolean affiliateOnly) {
        this.laptops = laptops;
        this.priceFreshness = priceFreshness;
        this.offerPrices = offerPrices;
        this.specEvidence = specEvidence;
        this.engine = engine;
        this.affiliateOnly = affiliateOnly;
    }

    @Transactional(readOnly = true)
    public LaptopDetail get(Long laptopId) {
        Laptop laptop = publicLaptop(laptopId);
        return toDetail(laptop);
    }

    @Transactional(readOnly = true)
    public LaptopDetailPageData getPage(Long laptopId) {
        Laptop laptop = publicLaptop(laptopId);
        LaptopDetail detail = toDetail(laptop);
        LaptopOffer offer = LaptopOfferMapper.toOffer(laptop);
        List<PriceRecord> history = new ArrayList<>();
        if (PurchaseEligibility.linkable(offer)) {
            history.addAll(offerPrices
                    .findTop100ByLaptopIdAndAffiliateUrlOrderByCapturedAtDescIdDesc(laptopId, laptop.getAffiliateUrl())
                    .stream()
                    .map(row -> new PriceRecord(row.getPrice(), row.getCapturedAt()))
                    .toList()
                    .reversed());
        }
        Assessment assessment = engine.assess(offer);
        List<Laptop> published = laptops.findPublishedForEngine();
        List<PublicCatalogCard> sameFamily = new ArrayList<>();
        if (laptop.getModelFamily() != null && !laptop.getModelFamily().isBlank()) {
            for (Laptop other : published) {
                if (!Objects.equals(other.getId(), laptop.getId())
                        && laptop.getModelFamily().equals(other.getModelFamily())) {
                    sameFamily.add(PublicCatalog.card(other));
                }
            }
        }
        sameFamily.sort(Comparator.comparing(PublicCatalogCard::id).reversed());
        List<PublicCatalogCard> similar = similarProducts(laptop, offer, assessment, published);
        List<LaptopSpecsView.SpecEvidenceView> evidence = specEvidence
                .findByLaptopIdOrderByFieldAsc(laptopId).stream()
                .map(row -> new LaptopSpecsView.SpecEvidenceView(
                        row.getField(), row.getValue(), row.getSourceType(), row.getSourceUrl(), row.getVerifiedAt()))
                .toList();
        return new LaptopDetailPageData(detail, List.copyOf(history), laptop.getPriceCheckedAt(),
                assessment, List.copyOf(sameFamily), similar, evidence, engine.generalCautions(offer));
    }

    private List<PublicCatalogCard> similarProducts(Laptop current, LaptopOffer offer, Assessment assessment,
                                                     List<Laptop> published) {
        List<Laptop> candidates = new ArrayList<>();
        for (Laptop other : published) {
            if (Objects.equals(other.getId(), current.getId())) {
                continue;
            }
            if (current.getModelFamily() != null && !current.getModelFamily().isBlank()
                    && current.getModelFamily().equals(other.getModelFamily())) {
                continue;
            }
            candidates.add(other);
        }
        candidates.sort(Comparator
                .comparingInt((Laptop other) -> fitDistance(assessment, engine.assess(LaptopOfferMapper.toOffer(other))))
                .thenComparingDouble(other -> priceDistance(offer, LaptopOfferMapper.toOffer(other)))
                .thenComparing(Laptop::getId));
        return candidates.stream().limit(3).map(PublicCatalog::card).toList();
    }

    private static int fitDistance(Assessment base, Assessment other) {
        int distance = 0;
        for (Purpose purpose : Purpose.values()) {
            Fit a = base.fits().getOrDefault(purpose, Fit.UNKNOWN);
            Fit b = other.fits().getOrDefault(purpose, Fit.UNKNOWN);
            distance += Math.abs(a.ordinal() - b.ordinal());
        }
        return distance;
    }

    private static double priceDistance(LaptopOffer base, LaptopOffer other) {
        if (base.priceWon() == null || other.priceWon() == null) {
            return Double.MAX_VALUE;
        }
        return Math.abs((double) base.priceWon() - other.priceWon());
    }

    private Laptop publicLaptop(Long laptopId) {
        if (laptopId == null || laptopId <= 0) {
            throw new InvalidCommandException("laptopId must be positive.");
        }
        Laptop laptop = laptops.findById(laptopId)
                .orElseThrow(() -> new ResourceNotFoundException("Laptop", laptopId));
        if (affiliateOnly && !(laptop.isAffiliateActive() && laptop.getAffiliateUrl() != null)) {
            throw new ResourceNotFoundException("Laptop", laptopId);
        }
        if (laptop.getId() == null) {
            throw new ApplicationInvalidStateException("Persisted laptop id must not be null.");
        }
        return laptop;
    }

    private LaptopDetail toDetail(Laptop laptop) {
        Instant minimum = priceFreshness.minimumCheckedAt();
        Instant checkedAt = laptop.getPriceCheckedAt();
        LaptopOffer detailOffer = LaptopOfferMapper.toOffer(laptop);
        String linkableUrl = PurchaseEligibility.linkable(detailOffer)
                ? laptop.getAffiliateUrl() : null;
        boolean priceFresh = checkedAt != null && !checkedAt.isBefore(minimum);
        Integer checkedPrice = laptop.getPrice() != null && laptop.getPrice() > 0 && checkedAt != null
                ? laptop.getPrice() : null;
        boolean affiliateFresh = linkableUrl != null && priceFresh;
        String affiliatePriceDate = checkedPrice != null
                ? checkedAt.atZone(SEOUL).toLocalDate().toString()
                : null;
        boolean priceStale = checkedPrice != null
                && PurchaseEligibility.priceStale(detailOffer, priceFreshness.maxAge(), priceFreshness.now());
        String blockedReason = PurchaseEligibility.purchaseBlockedReason(
                detailOffer, engine, priceFreshness.maxAge(), priceFreshness.now());
        String affiliateUrl = blockedReason == null ? laptop.getAffiliateUrl() : null;
        List<String> usage = new ArrayList<>(laptop.getUsage());
        return new LaptopDetail(
                laptop.getId(),
                laptop.getName(),
                laptop.getImageUrl(),
                LaptopDisplayTextPolicy.manufacturerName(laptop.getName()),
                laptop.getDetailPage(),
                checkedPrice,
                laptop.getCpuManufacturer(),
                laptop.getCpu(),
                LaptopDisplayTextPolicy.humanizeOs(laptop.getOs()),
                laptop.getScreenSize(),
                laptop.getResolution(),
                laptop.getBrightness(),
                laptop.getRefreshRate(),
                laptop.getRamSize(),
                laptop.getRamType(),
                laptop.getIsRamReplaceable(),
                laptop.getGraphicsType(),
                laptop.getTgp(),
                laptop.getThunderboltCount(),
                laptop.getUsbCCount(),
                laptop.getUsbACount(),
                laptop.getSdCard(),
                laptop.getIsSupportsPdCharging(),
                laptop.getBatteryCapacity(),
                laptop.getStorageCapacity(),
                laptop.getStorageSlotCount(),
                laptop.getWeight(),
                usage,
                affiliateUrl,
                laptop.displayColor(),
                laptop.getAffiliateUrl() != null,
                affiliatePriceDate,
                affiliateFresh,
                priceStale,
                blockedReason);
    }
}
