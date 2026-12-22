package going9.laptopgg.infrastructure.jpa.adapter.web

import going9.laptopgg.application.catalog.PublicCatalog
import going9.laptopgg.application.catalog.PublicCatalogPage
import going9.laptopgg.infrastructure.jpa.repository.web.WebLaptopRepository
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
@Transactional(readOnly = true)
internal class PublicCatalogJpaAdapter(private val repository: WebLaptopRepository) : PublicCatalog {
    override fun page(index: Int, size: Int): PublicCatalogPage =
        repository.publishedCards(PageRequest.of(index, size)).let {
            PublicCatalogPage(it.content, it.totalElements, it.totalPages)
        }
    override fun publishedByIds(ids: Collection<Long>) = if (ids.isEmpty()) emptyList() else repository.publishedCardsByIds(ids)
    override fun publishedIds() = repository.publishedIds()
}
