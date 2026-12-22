package going9.laptopgg.recommendation.profile

import going9.laptopgg.taxonomy.LaptopProfileSnapshot

class LaptopProfileFactory {
    private val cpuClassifier = CpuClassifier()
    private val gpuClassifier = GpuClassifier()
    private val profileScorePolicy = ProfileScorePolicy()

    fun build(laptop: LaptopProfileSource): LaptopProfileSnapshot {
        val cpu = cpuClassifier.classify(laptop)
        val gpu = gpuClassifier.classify(laptop)
        val scores = profileScorePolicy.calculate(laptop, cpu, gpu)

        return LaptopProfileSnapshot(
            cpuClass = cpu.cpuClass,
            gpuClass = gpu.gpuClass,
            batteryTier = scores.batteryTier,
            portabilityTier = scores.portabilityTier,
            officeScore = scores.officeScore,
            batteryScore = scores.batteryScore,
            casualGameScore = scores.casualGameScore,
            onlineGameScore = scores.onlineGameScore,
            aaaGameScore = scores.aaaGameScore,
            creatorScore = scores.creatorScore,
            cpuPerformanceScore = cpu.performanceScore,
            lowPowerCpuScore = cpu.lowPowerScore,
            gpuPerformanceScore = gpu.performanceScore,
            gpuCreatorBonus = gpu.creatorBonus,
            portabilityScore = scores.portabilityScore,
            displayScore = scores.displayScore,
            ramScore = scores.ramScore,
            tgpScore = scores.tgpScore,
        )
    }

    internal fun resolveCpuInsights(laptop: LaptopProfileSource): CpuInsights {
        return cpuClassifier.classify(laptop)
    }

    internal fun resolveGpuInsights(laptop: LaptopProfileSource): GpuInsights {
        return gpuClassifier.classify(laptop)
    }
}
