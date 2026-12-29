package going9.laptopgg.web;

import going9.laptopgg.advice.NeedsQueryService;
import going9.laptopgg.advice.RecommendationNeeds;
import going9.laptopgg.ai.NeedsTemplateCatalog;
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
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "LAPTOPGG_AFFILIATE_ONLY=true",
        "spring.datasource.url=jdbc:h2:mem:query-count;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
@ActiveProfiles("test")
@AutoConfigureMockMvc
class QueryCountIntegrationTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private CatalogService catalog;

    @Autowired
    private PublicCatalog publicCatalog;

    @Autowired
    private RecommendationPageModelFactory pageModelFactory;

    @Autowired
    private NeedsQueryService queryService;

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
        jdbc.update("delete from laptop");
    }

    @Test
    void recommendationResultLoadsOffersOnceAndReusesThemForEveryAdjustment() {
        create("A 추천 노트북", 700_000, 16, 512, 1.2);
        create("B 추천 노트북", 900_000, 32, 512, 1.4);
        long lighter = create("가벼운 제안 전용 노트북", 1_450_000, 16, 512, 1.0);

        RecommendationNeeds needs = new RecommendationNeeds(
                "OFFICE", java.util.List.of(), 1_500_000,
                java.util.List.of(new going9.laptopgg.ai.NeedsTemplateMerger.Change(
                        "carry", "MUST", "HOME")));
        Statistics stats = statistics();
        stats.clear();

        var result = pageModelFactory.resultPage(needs, java.util.List.of(), java.util.List.of());

        assertThat(result.errors()).isEmpty();
        assertThat(result.a()).isNotNull();
        assertThat(result.a().id()).isNotEqualTo(lighter);
        assertThat(result.b()).isNotNull();
        assertThat(result.b().id()).isNotEqualTo(lighter);
        assertThat(result.adjustments()).extracting(item -> item.key()).containsExactly("lighter");
        assertThat(result.adjustments()).singleElement().satisfies(adjustment -> {
            assertThat(adjustment.adjustedAName()).contains("가벼운 제안 전용 노트북");
            assertThat(adjustment.adjustedATotalCostWon()).isEqualTo(1_450_000L);
        });
        assertThat(stats.getPrepareStatementCount()).isEqualTo(2L);
    }

    @Test
    void homeLoadsPublishedCatalogInOneQueryForRecentItemsAndCategoryStartPrices() throws Exception {
        create("A 홈 노트북", 700_000, 16, 512, 1.2);
        create("B 홈 노트북", 900_000, 32, 512, 1.4);
        Statistics stats = statistics();
        stats.clear();

        MvcResult home = mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(home.getResponse().getContentAsString())
                .contains("쓰는 일로 바로 고르기", "대학생 과제", "만원부터");
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1L);
    }

    @Test
    void directoryPageLoadsPublishedCatalogInOneQueryForBrowseAndSearch() throws Exception {
        for (int i = 0; i < 30; i++) {
            create("Paged catalog " + i, 500_000 + i * 10_000, 16, 512, 1.2);
        }
        Statistics stats = statistics();
        stats.clear();

        MvcResult browse = mvc.perform(get("/laptops"))
                .andExpect(status().isOk())
                .andReturn();
        PublicCatalogPage newest = (PublicCatalogPage) browse.getModelAndView().getModel().get("catalog");
        assertThat(newest.rows()).hasSize(24);
        assertThat(newest.total()).isEqualTo(30);
        assertThat(newest.pages()).isEqualTo(2);
        assertThat(newest.rows().get(0).name()).isEqualTo("Paged catalog 29");
        assertThat(browse.getResponse().getContentAsString()).contains("Paged catalog 29");
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1L);

        stats.clear();
        MvcResult search = mvc.perform(get("/laptops").param("q", "catalog 1"))
                .andExpect(status().isOk())
                .andReturn();
        PublicCatalogPage searched = (PublicCatalogPage) search.getModelAndView().getModel().get("catalog");
        assertThat(searched.rows()).isNotEmpty();
        assertThat(searched.rows()).allMatch(row -> CatalogSearch.matches(row.name(), "catalog 1"));
        assertThat(searched.total()).isLessThanOrEqualTo(30);
        assertThat(search.getResponse().getContentAsString()).contains("catalog 1");
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1L);
    }

    @Test
    void engineOffersQueryLoadsOffersInOneQuery() {
        create("엔진 상품", 700_000, 16, 512, 1.2);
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
                "https://www.coupang.com/vp/products/123?itemId=4&vendorItemId=5",
                "SAMSUNG"));
        created.add(laptop);
        return laptop.id();
    }
}
