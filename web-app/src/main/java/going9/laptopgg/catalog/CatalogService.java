package going9.laptopgg.catalog;

import going9.laptopgg.pricing.LaptopOfferPriceHistory;
import going9.laptopgg.pricing.LaptopOfferPriceHistoryRepository;
import going9.laptopgg.recommendation.Manufacturer;
import going9.laptopgg.recommendation.OfferStatus;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

@Service
@Transactional
public class CatalogService {
    private static final String PLACEHOLDER = "/image-placeholder.svg";

    private final LaptopRepository laptops;
    private final LaptopOfferPriceHistoryRepository offerPrices;
    private final Clock clock;

    public CatalogService(LaptopRepository laptops, LaptopOfferPriceHistoryRepository offerPrices, Clock clock) {
        this.laptops = laptops;
        this.offerPrices = offerPrices;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<CatalogLaptop> search(String query) {
        String normalized = query == null ? "" : InputText.sanitize(query, 255);
        return laptops.findTop50ByNameContainingIgnoreCaseOrderByIdDesc(normalized).stream()
                .map(this::view)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CatalogLaptop> searchActive(String query) {
        String normalized = query == null ? "" : InputText.sanitize(query, 255);
        return laptops.findTop50ByAffiliateActiveTrueAndAffiliateUrlIsNotNullAndNameContainingIgnoreCaseOrderByIdDesc(normalized)
                .stream().map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public CatalogLaptop get(Long id) {
        return view(existing(id));
    }

    public CatalogLaptop create(CatalogInput input) {
        CatalogInput data = input.validated();
        Laptop laptop = new Laptop();
        laptop.setName(data.name());
        laptop.setImageUrl(PLACEHOLDER);
        laptop.setPrice(null);
        return persist(laptop, data);
    }

    public CatalogLaptop update(Long id, CatalogInput input) {
        return persist(locked(id), input.validated());
    }

    public CatalogLaptop attachOffer(Long id, CatalogOffer offer) {
        Laptop laptop = locked(id);
        String trimmedOfferUrl = offer.affiliateUrl() == null ? null : offer.affiliateUrl().trim();
        String source = offer.sourceProductUrl() != null
                ? offer.sourceProductUrl()
                : (trimmedOfferUrl != null && Objects.equals(laptop.getAffiliateUrl(), trimmedOfferUrl)
                        ? laptop.getSourceProductUrl() : null);
        CatalogInput data = new CatalogInput(
                laptop.getName(),
                offer.affiliateUrl(),
                offer.price(),
                null,
                null,
                null,
                null,
                null,
                null,
                offer.recommendationReason(),
                null,
                null,
                source,
                laptop.getManufacturer() == null ? null : laptop.getManufacturer().name()).validated();
        return saveOffer(laptop, data, true);
    }

    public CatalogLaptop setSource(Long id, CatalogSource source) {
        String canonical = CatalogInput.canonicalSourceProductUrl(
                source == null ? null : source.sourceProductUrl());
        if (canonical == null) {
            throw new IllegalArgumentException("쿠팡 원본 상품 주소를 입력해 주세요.");
        }
        Laptop laptop = locked(id);
        laptop.setSourceProductUrl(canonical);
        return view(laptop);
    }

    public CatalogLaptop setImage(Long id, String imageUrl) {
        String clean = CatalogInput.validatedCatalogImage(imageUrl);
        Laptop laptop = locked(id);
        laptop.setImageUrl(clean);
        return view(laptop);
    }

    public CatalogLaptop setDisplayColor(Long id, DisplayColor color) {
        if (laptops.updateDisplayColor(id, color.validated()) != 1) {
            throw new NoSuchElementException("상품을 찾을 수 없습니다.");
        }
        return view(existing(id));
    }

    public CatalogLaptop updateOfferStatus(Long id, OfferStatus status, String note) {
        if (status == null) {
            throw new IllegalArgumentException("판매 상태를 입력해 주세요.");
        }
        InputText.requireNoControl(note, "상태 메모");
        String cleanedNote = note == null ? null : note.trim();
        if (cleanedNote != null && cleanedNote.isEmpty()) {
            cleanedNote = null;
        }
        if (cleanedNote != null && cleanedNote.length() > 500) {
            throw new IllegalArgumentException("상태 메모는 500자 이하로 입력해 주세요.");
        }
        Laptop laptop = locked(id);
        laptop.setOfferStatus(status);
        laptop.setOfferStatusNote(cleanedNote);
        laptop.setOfferStatusAt(clock.instant());
        return view(laptop);
    }

    public void disable(Long id) {
        Laptop laptop = locked(id);
        if (laptop.getAffiliateUrl() == null) {
            throw new IllegalArgumentException("제휴 링크가 연결된 상품만 노출을 중단할 수 있습니다.");
        }
        laptop.setAffiliateActive(false);
    }

    private CatalogLaptop persist(Laptop laptop, CatalogInput data) {
        laptop.setName(data.name());
        laptop.setManufacturer(Manufacturer.valueOf(data.manufacturer()));
        laptop.setImageUrl(data.imageUrl() != null ? data.imageUrl() : PLACEHOLDER);
        laptop.setScreenSize(data.screenSize());
        laptop.setOs(data.os());
        laptop.setCpu(data.cpu());
        laptop.setRamSize(data.ramSize());
        laptop.setStorageCapacity(data.storageCapacity());
        laptop.setWeight(data.weight());
        laptop.setGraphicsType(data.graphicsType());
        return saveOffer(laptop, data, false);
    }

    private CatalogLaptop saveOffer(Laptop laptop, CatalogInput data, boolean priceConfirmed) {
        Laptop other = laptops.findFirstByAffiliateUrl(data.affiliateUrl()).orElse(null);
        if (other != null && !Objects.equals(other.getId(), laptop.getId())) {
            throw new CatalogConflictException();
        }
        boolean offerChanged = !Objects.equals(laptop.getPrice(), data.price())
                || !Objects.equals(laptop.getAffiliateUrl(), data.affiliateUrl());
        laptop.setPrice(data.price());
        if (priceConfirmed || offerChanged) {
            laptop.setPriceCheckedAt(clock.instant());
        }
        laptop.setSourceProductUrl(data.sourceProductUrl());
        laptop.setAffiliateUrl(data.affiliateUrl());
        laptop.setAffiliateActive(true);
        laptop.setRecommendationReason(data.recommendationReason());
        if (priceConfirmed) {
            OfferStatus status = laptop.getOfferStatus() == null
                    ? OfferStatus.AVAILABLE : laptop.getOfferStatus();
            if (status == OfferStatus.SOLD_OUT || status == OfferStatus.MISMATCH) {
                laptop.setOfferStatus(OfferStatus.AVAILABLE);
                laptop.setOfferStatusNote(null);
                laptop.setOfferStatusAt(clock.instant());
            }
        }

        Laptop saved;
        try {
            saved = laptops.saveAndFlush(laptop);
        } catch (DataIntegrityViolationException ex) {
            Throwable cause = ex;
            while (cause != null) {
                if (cause instanceof ConstraintViolationException constraint
                        && "uq_laptop_affiliate_url".equals(constraint.getConstraintName())) {
                    throw new CatalogConflictException();
                }
                cause = cause.getCause();
            }
            throw ex;
        }
        if (offerChanged) {
            offerPrices.save(new LaptopOfferPriceHistory(
                    saved, data.affiliateUrl(), data.price(), saved.getPriceCheckedAt()));
        }
        return view(saved);
    }

    private Laptop locked(Long id) {
        return laptops.findForCatalogUpdate(id)
                .orElseThrow(() -> new NoSuchElementException("상품을 찾을 수 없습니다."));
    }

    private Laptop existing(Long id) {
        return laptops.findById(id)
                .orElseThrow(() -> new NoSuchElementException("상품을 찾을 수 없습니다."));
    }

    private CatalogLaptop view(Laptop laptop) {
        Long id = laptop.getId();
        if (id == null) {
            throw new IllegalStateException("Persisted laptop id must not be null.");
        }
        String image = PLACEHOLDER.equals(laptop.getImageUrl()) ? null : laptop.getImageUrl();
        return new CatalogLaptop(
                id,
                laptop.getName(),
                laptop.getAffiliateUrl(),
                laptop.getPrice(),
                image,
                laptop.getCpu(),
                laptop.getRamSize(),
                laptop.getStorageCapacity(),
                laptop.getWeight(),
                laptop.getGraphicsType(),
                laptop.getRecommendationReason(),
                laptop.isAffiliateActive(),
                laptop.getScreenSize(),
                laptop.getOs(),
                laptop.displayColor(),
                laptop.getSourceProductUrl(),
                laptop.getOfferStatus() == null ? OfferStatus.AVAILABLE : laptop.getOfferStatus(),
                laptop.getOfferStatusNote(),
                laptop.getOfferStatusAt(),
                laptop.getModelFamily(),
                laptop.getManufacturer() == null ? null : laptop.getManufacturer().name());
    }
}
