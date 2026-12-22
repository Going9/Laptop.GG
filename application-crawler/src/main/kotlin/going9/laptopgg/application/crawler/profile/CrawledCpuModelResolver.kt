package going9.laptopgg.application.crawler.profile

import going9.laptopgg.recommendation.profile.CpuTokenResolver

class CrawledCpuModelResolver {
    private val cpuTokenResolver = CpuTokenResolver()

    fun resolve(rawCpu: String?, cpuManufacturer: String?, productName: String): String? {
        return cpuTokenResolver.resolve(rawCpu, cpuManufacturer, productName)
            ?: rawCpu?.trim()?.takeIf { it.isNotBlank() }
    }
}
