package going9.laptopgg.recommendation

import going9.laptopgg.taxonomy.LaptopProfileSnapshot

data class ProjectedScore(
    val useCase: RecommendationUseCase,
    val gateScore: Int,
    val staticScore: Double,
    val budgetWeight: Double,
)

object ProfileRecommendationScores {
    private val policy = RecommendationScoringPolicy()

    fun calculate(profile: LaptopProfileSnapshot): List<ProjectedScore> {
        val inputs = scoreInputs(profile)
        val gates = gateInputs(profile)
        return RecommendationUseCase.entries.map { useCase ->
            ProjectedScore(useCase, policy.gateScore(gates, useCase), policy.staticScore(useCase, inputs), policy.budgetWeight(useCase))
        }
    }

    private fun scoreInputs(profile: LaptopProfileSnapshot): RecommendationScoreInputs {
        return RecommendationScoreInputs(
            budgetScore = 0,
            portabilityScore = profile.portabilityScore,
            displayScore = profile.displayScore,
            ramScore = profile.ramScore,
            tgpScore = profile.tgpScore,
            cpuPerformanceScore = profile.cpuPerformanceScore,
            lowPowerCpuScore = profile.lowPowerCpuScore,
            gpuScore = profile.gpuPerformanceScore,
            creatorGpuScore = (profile.gpuPerformanceScore + profile.gpuCreatorBonus).coerceAtMost(100),
            officeScore = profile.officeScore,
            batteryScore = profile.batteryScore,
        )
    }

    private fun gateInputs(profile: LaptopProfileSnapshot): RecommendationGateInputs {
        return RecommendationGateInputs(
            officeScore = profile.officeScore,
            batteryScore = profile.batteryScore,
            casualGameScore = profile.casualGameScore,
            onlineGameScore = profile.onlineGameScore,
            aaaGameScore = profile.aaaGameScore,
            creatorScore = profile.creatorScore,
        )
    }
}
