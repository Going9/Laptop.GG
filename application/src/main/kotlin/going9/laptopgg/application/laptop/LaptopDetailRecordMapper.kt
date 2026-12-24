package going9.laptopgg.application.laptop

import going9.laptopgg.application.common.LaptopDisplayTextPolicy
import going9.laptopgg.application.common.LaptopPriceFreshnessPolicy
import going9.laptopgg.application.laptop.port.LaptopDetailRecord
import java.time.ZoneId

internal fun LaptopDetailRecord.toLaptopDetailResult(): LaptopDetailResult {
    val freshPrice = price.takeIf { affiliateUrl != null || !priceCheckedAt.isBefore(LaptopPriceFreshnessPolicy.minimumCheckedAt()) }
    return LaptopDetailResult(
        id = id,
        name = name,
        imageUrl = imageUrl,
        manufacturer = LaptopDisplayTextPolicy.manufacturerName(name),
        detailPage = detailPage,
        price = freshPrice,
        cpuManufacturer = cpuManufacturer,
        cpu = cpu,
        os = LaptopDisplayTextPolicy.humanizeOs(os),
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
        usage = usage,
        affiliateUrl = affiliateUrl,
        displayColor = displayColor,
        affiliateManaged = affiliateManaged,
        recommendationReason = recommendationReason,
        affiliatePriceFresh = affiliateUrl != null && !priceCheckedAt.isBefore(LaptopPriceFreshnessPolicy.minimumCheckedAt()),
        affiliatePriceDate = if (affiliateUrl != null && freshPrice != null) {
            priceCheckedAt.atZone(ZoneId.of("Asia/Seoul")).toLocalDate().toString()
        } else null,
    )
}
