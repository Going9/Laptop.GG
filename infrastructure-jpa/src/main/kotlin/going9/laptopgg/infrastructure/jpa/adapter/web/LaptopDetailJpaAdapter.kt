package going9.laptopgg.infrastructure.jpa.adapter.web

import going9.laptopgg.application.common.ApplicationInvalidStateException
import going9.laptopgg.application.laptop.port.LaptopDetailRecord
import going9.laptopgg.application.laptop.port.LaptopPort
import going9.laptopgg.application.laptop.port.PriceRecord
import going9.laptopgg.persistence.model.laptop.Laptop
import going9.laptopgg.infrastructure.jpa.repository.web.LaptopOfferPriceHistoryRepository
import going9.laptopgg.infrastructure.jpa.repository.web.WebLaptopRepository
import org.springframework.stereotype.Component
import org.springframework.beans.factory.annotation.Value

@Component
internal class LaptopDetailJpaAdapter(
    private val laptopRepository: WebLaptopRepository,
    private val offerPrices: LaptopOfferPriceHistoryRepository,
    @Value("\${LAPTOPGG_AFFILIATE_ONLY:true}") private val affiliateOnly: Boolean = false,
) : LaptopPort {
    override fun findDetailById(laptopId: Long): LaptopDetailRecord? {
        return laptopRepository.findWithUsageById(laptopId)
            ?.takeIf { !affiliateOnly || (it.affiliateActive && it.affiliateUrl != null) }
            ?.toDetailRecord()
    }

    override fun findPriceHistory(laptopId: Long, affiliateUrl: String): List<PriceRecord> =
        offerPrices.findTop100ByLaptopIdAndAffiliateUrlOrderByCapturedAtDescIdDesc(laptopId, affiliateUrl)
            .asReversed().map { PriceRecord(it.price, it.capturedAt) }

    private fun Laptop.toDetailRecord(): LaptopDetailRecord {
        return LaptopDetailRecord(
            id = id ?: throw ApplicationInvalidStateException("Persisted laptop id must not be null."),
            name = name,
            imageUrl = imageUrl,
            detailPage = detailPage,
            price = price,
            priceCheckedAt = priceCheckedAt,
            cpuManufacturer = cpuManufacturer,
            cpu = cpu,
            os = os,
            screenSize = screenSize,
            resolution = resolution,
            brightness = brightness,
            refreshRate = refreshRate,
            ramSize = ramSize,
            ramType = ramType,
            isRamReplaceable = isRamReplaceable,
            graphicsType = graphicsType,
            tgp = tgp,
            thunderboltCount = thunderboltCount,
            usbCCount = usbCCount,
            usbACount = usbACount,
            sdCard = sdCard,
            isSupportsPdCharging = isSupportsPdCharging,
            batteryCapacity = batteryCapacity,
            storageCapacity = storageCapacity,
            storageSlotCount = storageSlotCount,
            weight = weight,
            usage = laptopUsage.map { it.usage },
            displayColor = displayColor(),
            affiliateManaged = affiliateUrl != null,
            affiliateUrl = affiliateUrl.takeIf { affiliateActive },
            recommendationReason = recommendationReason.takeIf { affiliateActive },
        )
    }
}
