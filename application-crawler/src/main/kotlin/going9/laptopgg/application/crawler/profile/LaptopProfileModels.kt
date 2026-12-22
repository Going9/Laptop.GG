package going9.laptopgg.application.crawler.profile

typealias LaptopProfileSnapshot = going9.laptopgg.taxonomy.LaptopProfileSnapshot

data class UpsertCrawledLaptopProfileCommand(
    val laptopId: Long,
    val profile: LaptopProfileSnapshot,
)

data class CrawledLaptopProfileState(
    val laptopId: Long,
    val profile: LaptopProfileSnapshot,
)
