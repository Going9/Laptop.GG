package going9.laptopgg.web;

import going9.laptopgg.advice.NeedsForm;
import going9.laptopgg.catalog.CatalogInput;
import going9.laptopgg.catalog.CatalogLaptop;
import going9.laptopgg.catalog.CatalogService;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.catalog.PublicCatalogPage;
import going9.laptopgg.web.view.RecommendationPageModelFactory;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "LAPTOPGG_AFFILIATE_ONLY=true",
        "spring.datasource.url=jdbc:h2:mem:query-count;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
@ActiveProfiles("test")
class QueryCountIntegrationTest {
    @Autowired
    private CatalogService catalog;

    @Autowired
    private PublicCatalog publicCatalog;

    @Autowired
    private RecommendationPageModelFactory pageModelFactory;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private Statistics statistics() {
        return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    }

    @BeforeEach
    void reset() {
        jdbc.update("delete from laptop_spec_evidence");
        jdbc.update("delete from laptop_offer_price_history");
        jdbc.update("delete from comment");
        jdbc.update("delete from laptop_usage");
        jdbc.update("delete from laptop");
    }

    @Test
    void recommendationResultLoadsOffersOnceAndReusesThemForEveryAdjustment() {
        create("A 추천 노트북", 700_000, 16, 512, 1.2);
        create("B 추천 노트북", 900_000, 32, 512, 1.4);

        NeedsForm form = new NeedsForm();
        form.setBudget("1500000");
        form.setPurpose("DOCUMENT");
        form.setCarry("HOME");
        Statistics stats = statistics();
        stats.clear();

        var result = pageModelFactory.resultPage(form);

        assertThat(result.errors()).isEmpty();
        assertThat(result.a()).isNotNull();
        assertThat(result.adjustments()).hasSize(4);
        assertThat(stats.getPrepareStatementCount()).isEqualTo(2L);
    }

    @Test
    void directoryPageUsesDatabasePaginationAndSearchQueriesWithoutCategoryScans() {
        for (int i = 0; i < 30; i++) {
            create("Paged catalog " + i, 500_000 + i * 10_000, 16, 512, 1.2);
        }
        Statistics stats = statistics();
        stats.clear();

        PublicCatalogPage newest = publicCatalog.directoryPage(0, 24, null, "newest");
        assertThat(newest.rows()).hasSize(24);
        assertThat(newest.total()).isEqualTo(30);
        assertThat(newest.pages()).isEqualTo(2);
        assertThat(newest.rows().get(0).name()).isEqualTo("Paged catalog 29");
        assertThat(stats.getPrepareStatementCount()).isEqualTo(2L);

        stats.clear();
        PublicCatalogPage searched = publicCatalog.directoryPage(0, 24, "catalog 1", "price");
        assertThat(searched.rows()).isNotEmpty();
        assertThat(searched.rows()).allMatch(row -> row.name().contains("catalog 1"));
        assertThat(searched.total()).isLessThanOrEqualTo(30);
        assertThat(stats.getPrepareStatementCount()).isBetween(1L, 2L);

        stats.clear();
        assertThat(publicCatalog.searchPublished("catalog 2")).isNotEmpty();
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1L);
    }

    @Test
    void engineOffersQueryDoesNotJoinOrLoadUsageCollection() {
        long id = create("엔진 상품", 700_000, 16, 512, 1.2);
        jdbc.update("insert into laptop_usage (laptop_id, laptop_usage) values (?, ?)", id, "사무/인강용");
        Statistics stats = statistics();
        stats.clear();

        assertThat(publicCatalog.engineOffers()).hasSize(1);
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1L);
    }

    private long create(String name, int price, int ram, int storage, double weight) {
        List<CatalogLaptop> created = new ArrayList<>();
        CatalogLaptop laptop = catalog.create(new CatalogInput(
                name,
                "https://link.coupang.com/a/q-" + name.hashCode() + "-" + System.nanoTime(),
                price,
                "https://example.com/" + name.hashCode() + ".jpg",
                "Core Ultra 5 125H",
                ram,
                storage,
                weight,
                "Intel Graphics",
                null,
                14,
                "Windows 11 Home",
                "https://www.coupang.com/vp/products/123?itemId=4&vendorItemId=5"));
        created.add(laptop);
        return laptop.id();
    }
}
