package going9.laptopgg;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LaptopGgApplicationTests {
    @Autowired
    private ListableBeanFactory beanFactory;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Environment environment;

    @Test
    void contextLoads() {
    }

    @Test
    void unversionedIconUrlsAreServedWithTheirContentTypes() throws Exception {
        mockMvc.perform(get("/favicon.ico"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/x-icon"));
        mockMvc.perform(get("/favicon.svg"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/svg+xml"));
        mockMvc.perform(get("/apple-touch-icon.png"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"));
    }

    @Test
    void webContextDoesNotLoadCrawlerBeans() {
        Set<String> beanNames = Set.of(beanFactory.getBeanDefinitionNames());

        assertThat(beanNames).doesNotContain(
                "crawlerService",
                "danawaClient",
                "crawlerStartupRunner",
                "saveCrawledLaptopService",
                "trackCrawlerRunService",
                "crawledCpuModelResolver",
                "laptopProfileService",
                "laptopPriceHistoryService",
                "recommendationScoreService",
                "crawledLaptopJpaAdapter",
                "crawledLaptopPersistenceJpaAdapter",
                "crawledLaptopProfileJpaAdapter",
                "crawledLaptopProfileSourceJpaAdapter",
                "crawlerAdvisoryLockJpaAdapter",
                "crawlerRunJpaAdapter",
                "crawlerTransactionJpaAdapter",
                "laptopPriceHistoryJpaAdapter",
                "recommendationScoreJpaAdapter",
                "crawlerLaptopRepository",
                "crawlerLaptopProfileRepository",
                "crawlerRunRepository",
                "laptopPriceHistoryRepository",
                "recommendationScoreRepository");
    }

    @Test
    void webContextScansOnlyMigratedPersistenceEntities() {
        Set<String> entityTypes = entitySimpleNames();

        assertThat(entityTypes).contains(
                "Laptop",
                "LaptopSpecEvidence",
                "LaptopOfferPriceHistory",
                "InstagramCollection",
                "Comment");
        assertThat(entityTypes).doesNotContain(
                "LaptopProfile",
                "LaptopUsage",
                "RecommendationScore",
                "CrawlerRun",
                "LaptopPriceHistory");
    }

    private Set<String> entitySimpleNames() {
        Object entityManagerFactory = beanFactory.getBean("entityManagerFactory");
        Object metamodel = zeroArgMethod(entityManagerFactory, "getMetamodel");
        Object entities = zeroArgMethod(metamodel, "getEntities");
        return ((Collection<?>) entities).stream()
                .map(entityType -> (Class<?>) zeroArgMethod(entityType, "getJavaType"))
                .map(Class::getSimpleName)
                .collect(Collectors.toSet());
    }

    private static Object zeroArgMethod(Object target, String name) {
        try {
            var method = target.getClass().getMethod(name);
            return method.invoke(target);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @Test
    void webContextKeepsCrawlerHttpApiOutOfPublicSurface() throws Exception {
        mockMvc.perform(get("/api/crawl/laptops"))
                .andExpect(status().isNotFound());
    }

    @Test
    void webContextKeepsLegacySpecFormOutOfPublicSurface() throws Exception {
        mockMvc.perform(get("/spec-form"))
                .andExpect(status().isNotFound());
    }

    @Test
    void webContextExposesHealthButNotOtherActuatorEndpoints() throws Exception {
        mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/actuator/env"))
                .andExpect(status().isNotFound());
    }

    @Test
    void webRuntimeUsesGracefulShutdownAndMigratedSettings() {
        assertThat(environment.getProperty("server.shutdown")).isEqualTo("graceful");
        assertThat(environment.getProperty("spring.lifecycle.timeout-per-shutdown-phase")).isEqualTo("20s");
        assertThat(environment.getProperty("server.request.header.forwarded.strategy")).isEqualTo("framework");
        assertThat(environment.getProperty("laptopgg.price.max-age")).isEqualTo("48h");
        assertThat(environment.getProperty("laptopgg.cost.windows-license-won")).isNullOrEmpty();
        assertThat(environment.getProperty("spring.jackson.use-jackson2-defaults")).isEqualTo("true");
    }

    @Test
    void webApiMapsMissingApplicationResourcesTo404Response() throws Exception {
        mockMvc.perform(get("/api/laptops").param("id", "999999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("not_found"));
    }

    @Test
    void webApiMapsInvalidLaptopDetailIdTo400Response() throws Exception {
        mockMvc.perform(get("/api/laptops").param("id", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("bad_request"));
    }

    @Test
    void webApiMapsInvalidRequestParameterTypesTo400Response() throws Exception {
        mockMvc.perform(get("/api/laptops").param("id", "not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("bad_request"));
    }

    @Test
    void webApiMapsMissingRequestParameterTo400Response() throws Exception {
        mockMvc.perform(get("/api/laptops"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("bad_request"));
    }
}
