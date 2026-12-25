package going9.laptopgg.infrastructure.jpa.repository.web

import going9.laptopgg.persistence.model.web.LaptopOfferPriceHistory
import org.springframework.data.jpa.repository.JpaRepository

interface LaptopOfferPriceHistoryRepository : JpaRepository<LaptopOfferPriceHistory, Long>
