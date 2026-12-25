package going9.laptopgg.application.laptop.port

import java.time.Instant

interface LaptopPort {
    fun findDetailById(laptopId: Long): LaptopDetailRecord?

    /** Oldest first, for one affiliate link only: another link may be another seller. */
    fun findPriceHistory(laptopId: Long, affiliateUrl: String): List<PriceRecord>
}

data class PriceRecord(val price: Int, val capturedAt: Instant)

data class LaptopDetailRecord(
    val id: Long,
    val name: String,
    val imageUrl: String,
    val detailPage: String,
    val price: Int?,
    val priceCheckedAt: Instant,
    val cpuManufacturer: String?,
    val cpu: String?,
    val os: String?,
    val screenSize: Int?,
    val resolution: String?,
    val brightness: Int?,
    val refreshRate: Int?,
    val ramSize: Int?,
    val ramType: String?,
    val isRamReplaceable: Boolean?,
    val graphicsType: String?,
    val tgp: Int?,
    val thunderboltCount: Int?,
    val usbCCount: Int?,
    val usbACount: Int?,
    val sdCard: String?,
    val isSupportsPdCharging: Boolean?,
    val batteryCapacity: Double?,
    val storageCapacity: Int?,
    val storageSlotCount: Int?,
    val weight: Double?,
    val usage: List<String>,
    val affiliateUrl: String? = null,
    val recommendationReason: String? = null,
    val displayColor: going9.laptopgg.application.catalog.DisplayColor = going9.laptopgg.application.catalog.DisplayColor(),
    val affiliateManaged: Boolean = false,
)
