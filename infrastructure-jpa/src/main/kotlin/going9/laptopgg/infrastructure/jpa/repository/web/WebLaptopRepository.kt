package going9.laptopgg.infrastructure.jpa.repository.web

import going9.laptopgg.persistence.model.laptop.Laptop
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface WebLaptopRepository : JpaRepository<Laptop, Long> {
    @Query(value = """select new going9.laptopgg.application.catalog.PublicCatalogCard(
        l.id, l.name, l.imageUrl, l.price, l.cpu, l.ramSize, l.storageCapacity, l.priceCheckedAt)
        from Laptop l where l.affiliateActive = true and l.affiliateUrl is not null
        and (:useCase = '' or exists (select 1 from RecommendationScore s where s.laptop = l
            and s.useCase = :useCase and s.gateScore >= :threshold)) order by l.id desc""",
        countQuery = """select count(l) from Laptop l where l.affiliateActive = true and l.affiliateUrl is not null
        and (:useCase = '' or exists (select 1 from RecommendationScore s where s.laptop = l
            and s.useCase = :useCase and s.gateScore >= :threshold))""")
    fun publishedCards(@Param("useCase") useCase: String, @Param("threshold") threshold: Int, page: org.springframework.data.domain.Pageable): org.springframework.data.domain.Page<going9.laptopgg.application.catalog.PublicCatalogCard>

    @Query("""select new going9.laptopgg.application.catalog.PublicCatalogCard(
        l.id, l.name, l.imageUrl, l.price, l.cpu, l.ramSize, l.storageCapacity, l.priceCheckedAt)
        from Laptop l where l.affiliateActive = true and l.affiliateUrl is not null and l.id in :ids""")
    fun publishedCardsByIds(@Param("ids") ids: Collection<Long>): List<going9.laptopgg.application.catalog.PublicCatalogCard>

    @Query("select l.id from Laptop l where l.affiliateActive = true and l.affiliateUrl is not null order by l.id")
    fun publishedIds(): List<Long>

    fun existsByIdAndAffiliateActiveTrueAndAffiliateUrlIsNotNull(id: Long): Boolean

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Laptop l where l.id = :id")
    fun findForCatalogUpdate(@Param("id") id: Long): Laptop?

    @org.springframework.data.jpa.repository.Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """update laptop set color_gamut=:#{#c.colorGamut}, gamut_source_url=:#{#c.gamutSourceUrl},
        delta_e=:#{#c.deltaE}, delta_e_qualifier=:#{#c.deltaEQualifier}, delta_e_method=:#{#c.deltaEMethod},
        accuracy_source_url=:#{#c.accuracySourceUrl}, color_evidence_note=:#{#c.evidenceNote} where id=:id""", nativeQuery = true)
    fun updateDisplayColor(@Param("id") id: Long, @Param("c") c: going9.laptopgg.application.catalog.DisplayColor): Int

    fun findTop50ByNameContainingIgnoreCaseOrderByIdDesc(name: String): List<Laptop>
    fun findTop50ByAffiliateActiveTrueAndAffiliateUrlIsNotNullAndNameContainingIgnoreCaseOrderByIdDesc(name: String): List<Laptop>
    fun findFirstByAffiliateUrl(affiliateUrl: String): Laptop?

    @Query(
        """
        select distinct l
        from Laptop l
        left join fetch l.laptopUsage
        where l.id = :id
        """,
    )
    fun findWithUsageById(@Param("id") id: Long): Laptop?
}
