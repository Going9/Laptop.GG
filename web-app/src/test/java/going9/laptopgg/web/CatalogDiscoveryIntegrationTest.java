package going9.laptopgg.web;

import going9.laptopgg.catalog.CatalogInput;
import going9.laptopgg.catalog.CatalogLaptop;
import going9.laptopgg.catalog.CatalogService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "LAPTOPGG_AFFILIATE_ONLY=true",
        "spring.datasource.url=jdbc:h2:mem:laptopgg-discovery;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CatalogDiscoveryIntegrationTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private DataSource db;

    @Autowired
    private CatalogService catalog;

    @Test
    void directoryPagesAllPublishedModelsAndValidatesCategoryNameWithoutFilteringYet() throws Exception {
        List<Long> ids = new ArrayList<>();
        try {
            for (int index = 0; index < 106; index++) {
                CatalogLaptop row = catalog.create(new CatalogInput(
                        "Paged model " + index,
                        "https://link.coupang.com/a/paged-" + index,
                        500000,
                        null,
                        "Core Ultra 5 125H",
                        16,
                        null,
                        1.2,
                        "Intel Arc",
                        null,
                        null,
                        null,
                        null));
                ids.add(row.id());
            }
            catalog.disable(ids.get(ids.size() - 1));
            String result = mvc.perform(get("/laptops?page=5"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(result).contains("5 / 5", "Paged model 0");
            String filtered = mvc.perform(get("/laptops?category=OFFICE_STUDY"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(filtered).contains("category=OFFICE_STUDY", "문서·학습", "Paged model 104")
                    .doesNotContain("Paged model 105");
            mvc.perform(get("/laptops?category=OFFICE_STUDY&page=5")).andExpect(status().isOk());
            mvc.perform(get("/laptops?category=INVALID")).andExpect(status().isNotFound());
            mvc.perform(get("/laptops?category=NOT_SURE")).andExpect(status().isNotFound());
        } finally {
            for (Long id : ids) {
                catalog.disable(id);
            }
        }
    }

    @Test
    void directoryOnlyIndexesPublishedProductsAndImagePatchNeverChangesPriceDateOrPublication() throws Exception {
        CatalogLaptop record = catalog.create(new CatalogInput(
                "Discovery test", "https://link.coupang.com/a/discovery-test", 515000));
        Map<String, Object> before = row(record.id());
        String base = "/api/admin/laptops/" + record.id() + "/image";
        String image = "https://thumbnail7.coupangcdn.com/test.jpg";
        mvc.perform(patch(base).contentType("application/json").content("{\"imageUrl\":\"" + image + "\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch(base).contentType("application/json").content("{\"imageUrl\":\"http://invalid.test/\"}")
                        .with(user("fixture").roles("ADMIN")))
                .andExpect(status().isBadRequest());
        mvc.perform(patch(base).contentType("application/json").content("{\"imageUrl\":\"" + image + "\"}")
                        .with(user("fixture").roles("ADMIN")))
                .andExpect(status().isOk());
        Map<String, Object> after = row(record.id());
        Map<String, Object> filteredAfter = new LinkedHashMap<>();
        after.forEach((key, value) -> {
            if (!key.equalsIgnoreCase("image_url")) {
                filteredAfter.put(key, value);
            }
        });
        Map<String, Object> filteredBefore = new LinkedHashMap<>();
        before.forEach((key, value) -> {
            if (!key.equalsIgnoreCase("image_url")) {
                filteredBefore.put(key, value);
            }
        });
        assertThat(filteredAfter).isEqualTo(filteredBefore);
        assertThat(catalog.get(record.id()).imageUrl()).isEqualTo(image);

        String detail = "https://laptopgg.com/laptops/" + record.id();
        assertThat(body("/sitemap.xml")).contains("<loc>" + detail + "</loc>").doesNotContain("/admin/");
        assertThat(body("/laptops")).contains(record.name());
        assertThat(body("/robots.txt")).contains("Sitemap: https://laptopgg.com/sitemap.xml");
        catalog.disable(record.id());
        assertThat(body("/sitemap.xml")).doesNotContain("<loc>" + detail + "</loc>");
        assertThat(body("/laptops")).doesNotContain(record.name());
        mvc.perform(get("/api/laptops").param("id", record.id().toString()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/laptops?page=2147483647")).andExpect(status().isNotFound());
        mvc.perform(patch(base).contentType("application/json").content("{\"imageUrl\":\"" + image + "\"}")
                        .with(user("fixture").roles("ADMIN")))
                .andExpect(status().isOk());
        assertThat(catalog.get(record.id()).active()).isFalse();
    }

    @Test
    void directoryCompareCheckboxLabelsDistinguishDuplicateNamesWithSpecs() throws Exception {
        List<Long> ids = new ArrayList<>();
        try {
            for (String[] variant : new String[][]{
                    {"Core Ultra 5 125H", "16", "512"},
                    {"i5-1334U", "8", "256"}}) {
                ids.add(catalog.create(new CatalogInput(
                        "중복 노트북",
                        "https://link.coupang.com/a/duplicate-" + ids.size(),
                        700000,
                        null,
                        variant[0],
                        Integer.valueOf(variant[1]),
                        Integer.valueOf(variant[2]),
                        1.2,
                        "Intel Graphics",
                        null,
                        null,
                        null,
                        null)).id());
            }
            ids.add(catalog.create(new CatalogInput(
                    "단일 노트북", "https://link.coupang.com/a/single-label", 700000)).id());
            String html = mvc.perform(get("/laptops").param("q", "노트북"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(html)
                    .contains("aria-label=\"중복 노트북 (Core Ultra 5 125H · RAM 16GB · SSD 512GB) 비교에 담기\"")
                    .contains("aria-label=\"중복 노트북 (i5-1334U · RAM 8GB · SSD 256GB) 비교에 담기\"")
                    .contains("aria-label=\"단일 노트북 비교에 담기\"")
                    .contains("Core Ultra 5 125H · 16GB/512GB")
                    .contains("i5-1334U · 8GB/256GB");
        } finally {
            for (Long id : ids) {
                catalog.disable(id);
            }
        }
    }

    private String body(String path) throws Exception {
        return mvc.perform(get(path)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private Map<String, Object> row(long id) throws Exception {
        try (var connection = db.getConnection();
             var statement = connection.prepareStatement("select * from laptop where id = ?")) {
            statement.setLong(1, id);
            try (var result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                Map<String, Object> values = new LinkedHashMap<>();
                var meta = result.getMetaData();
                for (int i = 1; i <= meta.getColumnCount(); i++) {
                    values.put(meta.getColumnName(i), result.getObject(i));
                }
                return values;
            }
        }
    }
}
