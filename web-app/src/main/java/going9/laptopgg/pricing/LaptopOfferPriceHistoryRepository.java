package going9.laptopgg.pricing;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface LaptopOfferPriceHistoryRepository extends JpaRepository<LaptopOfferPriceHistory, Long> {
    // The page shows the latest 100 changes; add a period filter if one offer ever outgrows that.
    List<LaptopOfferPriceHistory> findTop100ByLaptopIdAndAffiliateUrlOrderByCapturedAtDescIdDesc(
            Long laptopId, String affiliateUrl);

    List<LaptopOfferPriceHistory> findByLaptopIdInAndCapturedAtGreaterThanEqualOrderByLaptopIdAscCapturedAtAscIdAsc(
            Collection<Long> laptopIds, Instant capturedAt);
}
