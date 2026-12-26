package going9.laptopgg.catalog;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LaptopRepository extends JpaRepository<Laptop, Long> {
    List<Laptop> findTop50ByNameContainingIgnoreCaseOrderByIdDesc(String name);

    List<Laptop> findTop50ByAffiliateActiveTrueAndAffiliateUrlIsNotNullAndNameContainingIgnoreCaseOrderByIdDesc(String name);

    Optional<Laptop> findFirstByAffiliateUrl(String affiliateUrl);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Laptop l where l.id = :id")
    Optional<Laptop> findForCatalogUpdate(@Param("id") Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            update laptop set color_gamut=:#{#c.colorGamut}, gamut_source_url=:#{#c.gamutSourceUrl},
            delta_e=:#{#c.deltaE}, delta_e_qualifier=:#{#c.deltaEQualifier}, delta_e_method=:#{#c.deltaEMethod},
            accuracy_source_url=:#{#c.accuracySourceUrl}, color_evidence_note=:#{#c.evidenceNote}
            where id=:id
            """, nativeQuery = true)
    int updateDisplayColor(@Param("id") Long id, @Param("c") DisplayColor color);

    @Query(value = """
            select l.id as id, l.name as name, l.imageUrl as imageUrl, l.price as price,
                   l.cpu as cpu, l.ramSize as ramSize, l.storageCapacity as storageCapacity,
                   l.priceCheckedAt as priceCheckedAt, l.resolution as resolution,
                   l.cpuManufacturer as cpuManufacturer, l.os as os, l.screenSize as screenSize
            from Laptop l
            where l.affiliateActive = true and l.affiliateUrl is not null
            order by l.id desc
            """,
            countQuery = """
            select count(l) from Laptop l
            where l.affiliateActive = true and l.affiliateUrl is not null
            """)
    Page<PublicCatalogCardRow> findPublishedCards(Pageable pageable);

    @Query("""
            select new going9.laptopgg.catalog.PublicCatalogCard(
                l.id, l.name, l.imageUrl, l.price, l.cpu, l.ramSize, l.storageCapacity, l.priceCheckedAt,
                l.resolution, l.cpuManufacturer, l.os, l.screenSize)
            from Laptop l
            where l.affiliateActive = true and l.affiliateUrl is not null and l.id in :ids
            """)
    List<PublicCatalogCard> findPublishedCardsByIds(@Param("ids") Collection<Long> ids);

    @Query("""
            select l.id from Laptop l
            where l.affiliateActive = true and l.affiliateUrl is not null
            order by l.id
            """)
    List<Long> findPublishedIds();

    // ponytail: 활성 상품 전체를 한 번에 읽는다. 공개 상품이 수천 개까지 늘면 페이지 조회나 캐시로 바꿔야 한다.
    @Query("""
            select l from Laptop l
            where l.affiliateActive = true and l.affiliateUrl is not null
            order by l.id asc
            """)
    List<Laptop> findPublishedForEngine();

    @Query(value = """
            select new going9.laptopgg.catalog.PublicCatalogCard(
                l.id, l.name, l.imageUrl, l.price, l.cpu, l.ramSize, l.storageCapacity,
                l.priceCheckedAt, l.resolution, l.cpuManufacturer, l.os, l.screenSize)
            from Laptop l
            where l.affiliateActive = true and l.affiliateUrl is not null
            order by l.id desc
            """,
            countQuery = """
            select count(l) from Laptop l
            where l.affiliateActive = true and l.affiliateUrl is not null
            """)
    Page<PublicCatalogCard> findPublishedCardPage(Pageable pageable);

    @Query(value = """
            select new going9.laptopgg.catalog.PublicCatalogCard(
                l.id, l.name, l.imageUrl, l.price, l.cpu, l.ramSize, l.storageCapacity,
                l.priceCheckedAt, l.resolution, l.cpuManufacturer, l.os, l.screenSize)
            from Laptop l
            where l.affiliateActive = true and l.affiliateUrl is not null
            order by case when l.price is null then 1 else 0 end asc, l.price asc, l.id desc
            """,
            countQuery = """
            select count(l) from Laptop l
            where l.affiliateActive = true and l.affiliateUrl is not null
            """)
    Page<PublicCatalogCard> findPublishedCardPageByPrice(Pageable pageable);

    @Query(value = """
            select new going9.laptopgg.catalog.PublicCatalogCard(
                l.id, l.name, l.imageUrl, l.price, l.cpu, l.ramSize, l.storageCapacity,
                l.priceCheckedAt, l.resolution, l.cpuManufacturer, l.os, l.screenSize)
            from Laptop l
            where l.affiliateActive = true and l.affiliateUrl is not null
              and locate(lower(:query), lower(l.name)) > 0
            order by l.id desc
            """,
            countQuery = """
            select count(l) from Laptop l
            where l.affiliateActive = true and l.affiliateUrl is not null
              and locate(lower(:query), lower(l.name)) > 0
            """)
    Page<PublicCatalogCard> searchPublishedCardPageNewest(@Param("query") String query, Pageable pageable);

    @Query(value = """
            select new going9.laptopgg.catalog.PublicCatalogCard(
                l.id, l.name, l.imageUrl, l.price, l.cpu, l.ramSize, l.storageCapacity,
                l.priceCheckedAt, l.resolution, l.cpuManufacturer, l.os, l.screenSize)
            from Laptop l
            where l.affiliateActive = true and l.affiliateUrl is not null
              and locate(lower(:query), lower(l.name)) > 0
            order by case when l.price is null then 1 else 0 end asc, l.price asc, l.id desc
            """,
            countQuery = """
            select count(l) from Laptop l
            where l.affiliateActive = true and l.affiliateUrl is not null
              and locate(lower(:query), lower(l.name)) > 0
            """)
    Page<PublicCatalogCard> searchPublishedCardPageByPrice(@Param("query") String query, Pageable pageable);

    boolean existsByIdAndAffiliateActiveTrueAndAffiliateUrlIsNotNull(Long id);

    interface PublicCatalogCardRow {
        Long getId();

        String getName();

        String getImageUrl();

        Integer getPrice();

        String getCpu();

        Integer getRamSize();

        Integer getStorageCapacity();

        Instant getPriceCheckedAt();

        String getResolution();

        String getCpuManufacturer();

        String getOs();

        Integer getScreenSize();
    }
}
