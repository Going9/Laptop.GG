package going9.laptopgg.infrastructure.jpa.adapter.web

import going9.laptopgg.application.catalog.CatalogProjection
import going9.laptopgg.persistence.model.laptop.Laptop
import going9.laptopgg.persistence.model.laptop.LaptopProfile
import going9.laptopgg.persistence.model.recommendation.RecommendationScore
import going9.laptopgg.recommendation.ProfileRecommendationScores
import going9.laptopgg.recommendation.profile.LaptopProfileFactory
import going9.laptopgg.recommendation.profile.LaptopProfileSource
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Component
import java.time.LocalDateTime

@Component
internal class CatalogProjectionJpaAdapter(private val em: EntityManager) : CatalogProjection {
    private val factory = LaptopProfileFactory()

    override fun refresh(laptopId: Long) {
        val laptop = requireNotNull(em.find(Laptop::class.java, laptopId))
        val snapshot = factory.build(with(laptop) {
            LaptopProfileSource(
                name, cpuManufacturer, cpu, resolution, brightness, refreshRate, ramSize,
                graphicsType, tgp, batteryCapacity, weight, laptopUsage.map { it.usage },
            )
        })
        val profileId = em.createQuery(
            "select p.id from LaptopProfile p where p.laptop.id = :id", Long::class.javaObjectType,
        ).setParameter("id", laptopId).resultList.singleOrNull()
        val profile = LaptopProfile(
            laptop = laptop,
            cpuClass = snapshot.cpuClass,
            gpuClass = snapshot.gpuClass,
            batteryTier = snapshot.batteryTier,
            portabilityTier = snapshot.portabilityTier,
            officeScore = snapshot.officeScore,
            batteryScore = snapshot.batteryScore,
            casualGameScore = snapshot.casualGameScore,
            onlineGameScore = snapshot.onlineGameScore,
            aaaGameScore = snapshot.aaaGameScore,
            creatorScore = snapshot.creatorScore,
            cpuPerformanceScore = snapshot.cpuPerformanceScore,
            lowPowerCpuScore = snapshot.lowPowerCpuScore,
            gpuPerformanceScore = snapshot.gpuPerformanceScore,
            gpuCreatorBonus = snapshot.gpuCreatorBonus,
            portabilityScore = snapshot.portabilityScore,
            displayScore = snapshot.displayScore,
            ramScore = snapshot.ramScore,
            tgpScore = snapshot.tgpScore,
            id = profileId,
        )
        if (profileId == null) em.persist(profile) else em.merge(profile)

        val existing = em.createQuery(
            "select s from RecommendationScore s where s.laptop.id = :id", RecommendationScore::class.java,
        ).setParameter("id", laptopId).resultList.associateBy { it.useCase }
        val now = LocalDateTime.now()
        ProfileRecommendationScores.calculate(snapshot).forEach { score ->
            val row = existing[score.useCase.name]
            if (row == null) {
                em.persist(RecommendationScore(laptop, score.useCase.name, score.gateScore, score.staticScore, score.budgetWeight, now))
            } else {
                row.gateScore = score.gateScore
                row.staticScore = score.staticScore
                row.budgetWeight = score.budgetWeight
                row.updatedAt = now
            }
        }
    }
}
