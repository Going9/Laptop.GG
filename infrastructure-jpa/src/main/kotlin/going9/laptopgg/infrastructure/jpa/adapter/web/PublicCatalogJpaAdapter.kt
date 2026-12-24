package going9.laptopgg.infrastructure.jpa.adapter.web

import going9.laptopgg.application.catalog.PublicCatalog
import going9.laptopgg.application.catalog.PublicCatalogPage
import going9.laptopgg.infrastructure.jpa.repository.web.WebLaptopRepository
import going9.laptopgg.recommendation.RecommendationScoringPolicy
import going9.laptopgg.recommendation.RecommendationUseCase
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
@Transactional(readOnly = true)
internal class PublicCatalogJpaAdapter(private val repository: WebLaptopRepository) : PublicCatalog {
    override fun page(index: Int, size: Int, useCase: RecommendationUseCase?): PublicCatalogPage =
        repository.publishedCards(useCase?.name.orEmpty(), useCase?.let { RecommendationScoringPolicy().gateThreshold(it) } ?: 0, PageRequest.of(index, size)).let {
            PublicCatalogPage(it.content, it.totalElements, it.totalPages)
        }
    override fun publishedByIds(ids: Collection<Long>) = if (ids.isEmpty()) emptyList() else repository.publishedCardsByIds(ids)
    override fun publishedIds() = repository.publishedIds()
}
