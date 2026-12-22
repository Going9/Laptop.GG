package going9.laptopgg.integration.recommendation

import going9.laptopgg.application.catalog.AdminLaptopCatalog
import going9.laptopgg.application.catalog.CatalogInput
import going9.laptopgg.application.recommendation.LaptopRecommendationQuery
import going9.laptopgg.integration.recommendation.support.RecommendationIntegrationTestSupport
import going9.laptopgg.recommendation.RecommendationUseCase
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired

class ManualCatalogProjectionIntegrationTest : RecommendationIntegrationTestSupport() {
    @Autowired
    private lateinit var catalog: AdminLaptopCatalog

    @Test
    fun `manual item is recommended immediately and an edit replaces scores without duplicates`() {
        val input = CatalogInput(
            name = "Manual ultrabook", affiliateUrl = "https://link.coupang.com/a/synthetic",
            price = 1_100_000, cpu = "i7-1355U", ramSize = 16, weight = 1.2, screenSize = 14,
            graphicsType = "Intel Iris Xe",
        )
        val item = catalog.create(input)
        val request = LaptopRecommendationQuery(budget = 1_500_000, maxWeightKg = 2.0)
        fun recommendedNames() = recommendLaptopsUseCase.recommend(request, page(0, 10)).content.map { it.name }
        fun scores() = recommendationScoreRepository.findAll().associateBy { it.useCase }
        assertThat(recommendedNames()).containsExactly(input.name)
        val before = scores().getValue(RecommendationUseCase.AAA_GAME.name).staticScore

        catalog.update(item.id, input.copy(name = "Manual updated", graphicsType = "RTX 5070 Ti", ramSize = 32))
        assertThat(recommendedNames()).containsExactly("Manual updated")
        assertThat(laptopProfileRepository.count()).isEqualTo(1L)
        assertThat(recommendationScoreRepository.count()).isEqualTo(RecommendationUseCase.entries.size.toLong())
        assertThat(scores().getValue(RecommendationUseCase.AAA_GAME.name).staticScore).isGreaterThan(before)
    }
}
