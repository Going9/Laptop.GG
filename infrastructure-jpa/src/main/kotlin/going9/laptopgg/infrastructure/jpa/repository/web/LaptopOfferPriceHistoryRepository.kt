package going9.laptopgg.infrastructure.jpa.repository.web

import going9.laptopgg.persistence.model.web.LaptopOfferPriceHistory
import org.springframework.data.jpa.repository.JpaRepository

interface LaptopOfferPriceHistoryRepository : JpaRepository<LaptopOfferPriceHistory, Long> {
    // ponytail: the page shows the latest 100 changes; add a period filter if one offer ever outgrows that.
    fun findTop100ByLaptopIdAndAffiliateUrlOrderByCapturedAtDescIdDesc(laptopId: Long, affiliateUrl: String): List<LaptopOfferPriceHistory>
}
