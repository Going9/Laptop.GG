package going9.laptopgg.application.crawler.recommendation

import going9.laptopgg.application.crawler.common.port.CrawlerTransactionPort
import going9.laptopgg.application.crawler.profile.CrawledLaptopProfileState
import going9.laptopgg.application.crawler.recommendation.port.RecommendationScorePort
import going9.laptopgg.recommendation.ProfileRecommendationScores
import java.time.LocalDateTime

internal interface RecommendationScoreRefresher {
    fun refreshScoresInTransaction(profileState: CrawledLaptopProfileState)
}

internal class RecommendationScoreService(
    private val recommendationScorePort: RecommendationScorePort,
    private val transactionPort: CrawlerTransactionPort,
    private val now: () -> LocalDateTime = LocalDateTime::now,
) : RecommendationScoreRefresher {
    fun refreshScores(profileState: CrawledLaptopProfileState) {
        transactionPort.write {
            refreshScoresInTransaction(profileState)
        }
    }

    override fun refreshScoresInTransaction(profileState: CrawledLaptopProfileState) {
        val updatedAt = now()
        recommendationScorePort.saveAll(ProfileRecommendationScores.calculate(profileState.profile).map { score ->
            UpsertRecommendationScoreCommand(
                laptopId = profileState.laptopId,
                useCase = score.useCase,
                gateScore = score.gateScore,
                staticScore = score.staticScore,
                budgetWeight = score.budgetWeight,
                updatedAt = updatedAt,
            )
        })
    }
}
