package going9.laptopgg.application.catalog

import going9.laptopgg.recommendation.RecommendationUseCase
import java.time.Instant
import java.time.ZoneId

/** Read-only projection. Unpublished and legacy rows are never part of the public directory. */
interface PublicCatalog {
    fun page(index: Int, size: Int, useCase: RecommendationUseCase? = null): PublicCatalogPage
    fun publishedByIds(ids: Collection<Long>): List<PublicCatalogCard>
    fun publishedIds(): List<Long>
}

data class PublicCatalogCard(
    val id: Long, val name: String, val imageUrl: String, val price: Int?,
    val cpu: String?, val ramSize: Int?, val storageCapacity: Int?,
    val priceCheckedAt: Instant?,
) {
    val visiblePrice = price.takeIf { it != null && it > 0 && priceCheckedAt != null }
    val priceDate = priceCheckedAt?.takeIf { visiblePrice != null }?.atZone(ZoneId.of("Asia/Seoul"))?.toLocalDate()
    val specs get() = listOfNotNull(cpu, ramSize?.let { "메모리 ${it}GB" }, storageCapacity?.let { "저장공간 ${it}GB" })
}

data class PublicCatalogPage(val rows: List<PublicCatalogCard>, val total: Long, val pages: Int)
