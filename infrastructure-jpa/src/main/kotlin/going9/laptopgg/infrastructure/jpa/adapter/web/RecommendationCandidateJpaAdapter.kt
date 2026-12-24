package going9.laptopgg.infrastructure.jpa.adapter.web

import going9.laptopgg.application.common.ApplicationInvalidStateException
import going9.laptopgg.application.common.PagedResult
import going9.laptopgg.application.recommendation.port.RecommendationCandidatePort
import going9.laptopgg.application.recommendation.port.RecommendationCandidateRecord
import going9.laptopgg.application.recommendation.port.RecommendationCandidatePageQuery
import going9.laptopgg.infrastructure.jpa.repository.web.RecommendationCandidateProjection
import going9.laptopgg.infrastructure.jpa.repository.web.WebLaptopProfileRepository
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Component
import org.springframework.beans.factory.annotation.Value

@Component
internal class RecommendationCandidateJpaAdapter(
    private val laptopProfileRepository: WebLaptopProfileRepository,
    @Value("\${LAPTOPGG_AFFILIATE_ONLY:true}") private val affiliateOnly: Boolean = false,
) : RecommendationCandidatePort {
    override fun findRecommendationCandidatePage(query: RecommendationCandidatePageQuery): PagedResult<RecommendationCandidateRecord> {
        val page = laptopProfileRepository.findRecommendationCandidatePage(
            minimumPriceCheckedAt = query.filter.minimumPriceCheckedAt,
            minPriceExclusive = query.filter.minPriceExclusive,
            maxPrice = query.filter.maxPrice,
            maxWeight = query.filter.maxWeight,
            screenSizes = query.filter.screenSizes,
            screenFilterEnabled = query.filter.screenFilterEnabled,
            includeUnknownScreen = query.filter.includeUnknownScreen,
            gateThreshold = query.gateThreshold,
            budget = query.budget,
            useCase = query.useCase.name,
            sortMode = query.sortMode.queryValue,
            pageable = PageRequest.of(query.pageQuery.page, query.pageQuery.size),
            affiliateOnly = affiliateOnly,
        )

        return PagedResult(
            content = page.content.map { it.toRecommendationCandidateRecord() },
            page = query.pageQuery.page,
            size = query.pageQuery.size,
            totalElements = page.totalElements,
            sort = query.pageQuery.sort,
        )
    }

    private fun RecommendationCandidateProjection.toRecommendationCandidateRecord(): RecommendationCandidateRecord {
        val persistedLaptopId = laptopId ?: throw ApplicationInvalidStateException("Persisted laptop id must not be null.")
        val laptopPrice = price
            ?: throw ApplicationInvalidStateException("Recommendation candidate price must not be null.")
        return RecommendationCandidateRecord(
            id = persistedLaptopId,
            name = name,
            imageUrl = imageUrl,
            price = laptopPrice,
            affiliatePriceDate = affiliatePriceCheckedAt?.atZone(java.time.ZoneId.of("Asia/Seoul"))?.toLocalDate()?.toString(),
            weight = weight,
            screenSize = screenSize,
            cpu = cpu,
            graphicsType = graphicsType,
            resolution = resolution,
            portabilityScore = portabilityScore,
            displayScore = displayScore,
            ramScore = ramScore,
            tgpScore = tgpScore,
            cpuPerformanceScore = cpuPerformanceScore,
            lowPowerCpuScore = lowPowerCpuScore,
            gpuPerformanceScore = gpuPerformanceScore,
            gpuCreatorBonus = gpuCreatorBonus,
            officeScore = officeScore,
            batteryScore = batteryScore,
            casualGameScore = casualGameScore,
            onlineGameScore = onlineGameScore,
            aaaGameScore = aaaGameScore,
            creatorScore = creatorScore,
        )
    }
}
