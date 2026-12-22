package going9.laptopgg.infrastructure.jpa.repository.web

import going9.laptopgg.persistence.model.laptop.Laptop
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface WebLaptopRepository : JpaRepository<Laptop, Long> {
    fun existsByIdAndAffiliateActiveTrueAndAffiliateUrlIsNotNull(id: Long): Boolean

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Laptop l where l.id = :id")
    fun findForCatalogUpdate(@Param("id") id: Long): Laptop?

    fun findTop50ByNameContainingIgnoreCaseOrderByIdDesc(name: String): List<Laptop>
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
