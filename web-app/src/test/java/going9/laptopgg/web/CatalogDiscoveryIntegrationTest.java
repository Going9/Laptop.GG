package going9.laptopgg.web;

import going9.laptopgg.catalog.CatalogInput;
import going9.laptopgg.catalog.CatalogLaptop;
import going9.laptopgg.catalog.CatalogService;
import going9.laptopgg.recommendation.Manufacturer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void directoryPagesAllPublishedModelsAndRedirectsLegacyCategoryNames() throws Exception {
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
                        null,
                        "SAMSUNG"));
                ids.add(row.id());
            }
            catalog.disable(ids.get(ids.size() - 1));
            String result = mvc.perform(get("/laptops?page=5"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(result).contains("5 / 5", "Paged model 0");
            mvc.perform(get("/laptops?category=OFFICE_STUDY"))
                    .andExpect(status().isMovedPermanently())
                    .andExpect(header().string("Location", "/laptops?category=DOCUMENT"));
            String filtered = mvc.perform(get("/laptops?category=DOCUMENT"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(filtered).contains("category=DOCUMENT", "문서·강의 105", "Paged model 104")
                    .doesNotContain("Paged model 105");
            mvc.perform(get("/laptops?category=DOCUMENT&page=5")).andExpect(status().isOk());
            mvc.perform(get("/laptops?category=INVALID")).andExpect(status().isNotFound());
            mvc.perform(get("/laptops?category=NOT_SURE")).andExpect(status().isNotFound());
        } finally {
            for (Long id : ids) {
                catalog.disable(id);
            }
        }
    }

    @Test
    void categoriesUseEngineFitDefaultsSortsAndCounts() throws Exception {
        List<Long> ids = new ArrayList<>();
        try {
            long docOnly = create("문서 전용", 900_000, "120U", 16, 512, 1.5, "Intel Graphics", 14);
            long photo = create("사진 작업", 1_800_000, "125U", 16, 512, 1.4, "Intel Graphics", 14);
            jdbc.update("update laptop set color_gamut = ? where id = ?", "sRGB 100%", photo);
            long light = create("가벼운 하나", 1_200_000, "125U", 16, 512, 1.2, "Radeon 680M", 14);
            long light2 = create("가벼운 둘", 800_000, "125U", 16, 512, 1.3, "Intel Graphics", 14);
            long gaming = create("게이밍", 2_500_000, "255H", 16, 512, 2.42, "RTX5060", 16);
            long video = create("영상 작업", 3_000_000, "255H", 32, 1024, 2.0, "RTX5060", 16);
            long missingWeight = create("무게 미상", 500_000, "125U", 16, 512, null, "Intel Graphics", 14);
            long missingPrice = create("가격 미상", 700_000, "125U", 16, 512, 1.6, "Intel Graphics", 14);
            jdbc.update("update laptop set price = null where id = ?", missingPrice);
            ids.addAll(List.of(docOnly, photo, light, light2, gaming, video, missingWeight, missingPrice));

            assertThat(categoryNames("ALL")).containsExactly(
                    "가격 미상", "무게 미상", "영상 작업", "게이밍", "가벼운 둘", "가벼운 하나", "사진 작업", "문서 전용");
            assertThat(categoryNames("DOCUMENT")).containsExactly(
                    "무게 미상", "가벼운 둘", "문서 전용", "가벼운 하나", "사진 작업", "가격 미상");
            assertThat(categoryNames("CODING")).containsExactly(
                    "무게 미상", "가벼운 둘", "가벼운 하나", "사진 작업", "게이밍", "영상 작업", "가격 미상");
            assertThat(categoryNames("PHOTO_DESIGN")).containsExactly("사진 작업");
            assertThat(categoryNames("VIDEO_EDIT")).containsExactly("영상 작업");
            assertThat(categoryNames("LIGHT_GAME")).containsExactly("가벼운 하나", "게이밍", "영상 작업");
            assertThat(categoryNames("HEAVY_GAME")).containsExactly("게이밍", "영상 작업");
            assertThat(categoryNames("CAD_3D")).containsExactly("영상 작업");
            assertThat(categoryNames("LIGHTWEIGHT")).containsExactly("가벼운 하나", "가벼운 둘");

            assertThat(categoryNames("DOCUMENT", "newest")).containsExactly(
                    "가격 미상", "무게 미상", "가벼운 둘", "가벼운 하나", "사진 작업", "문서 전용");
            assertThat(categoryNames("DOCUMENT", "weight")).containsExactly(
                    "가벼운 하나", "가벼운 둘", "사진 작업", "문서 전용", "가격 미상", "무게 미상");
            assertThat(categoryNames("LIGHTWEIGHT", "price")).containsExactly("가벼운 둘", "가벼운 하나");
            assertThat(categoryNames("ALL", "weight")).containsExactly(
                    "가벼운 하나", "가벼운 둘", "사진 작업", "문서 전용", "가격 미상", "영상 작업", "게이밍", "무게 미상");
            assertThat(categoryNames("ALL", "price")).containsExactly(
                    "무게 미상", "가벼운 둘", "문서 전용", "가벼운 하나", "사진 작업", "게이밍", "영상 작업", "가격 미상");

            String documentHtml = mvc.perform(get("/laptops?category=DOCUMENT"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(documentHtml)
                    .contains("문서·강의 6", "href=\"/laptops?category=CODING\"", "href=\"/laptops?category=LIGHTWEIGHT\"")
                    .doesNotContain("sort=price", "q=&", "sort=&");
            String defaultSortHtml = mvc.perform(get("/laptops?category=DOCUMENT&sort=price"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(defaultSortHtml).doesNotContain("sort=price", "q=&", "sort=&");
            String defaultWeightHtml = mvc.perform(get("/laptops?category=LIGHTWEIGHT&sort=weight"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(defaultWeightHtml).doesNotContain("sort=weight", "q=&", "sort=&");
            var explicitSort = mvc.perform(get("/laptops?category=DOCUMENT&sort=weight"))
                    .andExpect(status().isOk())
                    .andReturn();
            assertThat(explicitSort.getModelAndView().getModel().get("sort")).isEqualTo("weight");
            assertThat(explicitSort.getResponse().getContentAsString())
                    .contains("href=\"/laptops?category=CODING&amp;sort=weight\"");
            String weightHtml = mvc.perform(get("/laptops?category=LIGHTWEIGHT"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(weightHtml).contains("가벼운 노트북 2", "가벼운 순");
            assertThat(weightHtml).containsPattern("<option value=\"weight\"[^>]*selected");
            assertThat(mvc.perform(get("/laptops"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString()).contains("전체 8");
        } finally {
            for (Long id : ids) {
                catalog.disable(id);
            }
        }
    }

    @Test
    void legacyCategoryAddressesRedirectPermanentlyAndKeepSearch() throws Exception {
        Map<String, String> redirects = new LinkedHashMap<>();
        redirects.put("OFFICE_STUDY", "/laptops?category=DOCUMENT");
        redirects.put("PORTABLE_OFFICE", "/laptops?category=LIGHTWEIGHT");
        redirects.put("BATTERY_FIRST", "/laptops");
        redirects.put("CASUAL_GAME", "/laptops?category=LIGHT_GAME");
        redirects.put("ONLINE_GAME", "/laptops?category=LIGHT_GAME");
        redirects.put("AAA_GAME", "/laptops?category=HEAVY_GAME");
        redirects.put("CREATOR", "/laptops?category=PHOTO_DESIGN");
        for (Map.Entry<String, String> redirect : redirects.entrySet()) {
            mvc.perform(get("/laptops?category=" + redirect.getKey()))
                    .andExpect(status().isMovedPermanently())
                    .andExpect(header().string("Location", redirect.getValue()));
        }
        String encoded = URLEncoder.encode("LG 그램 16", StandardCharsets.UTF_8);
        mvc.perform(get("/laptops?category=OFFICE_STUDY&q=LG 그램 16&sort=price&page=2"))
                .andExpect(status().isMovedPermanently())
                .andExpect(header().string("Location",
                        "/laptops?category=DOCUMENT&q=" + encoded + "&sort=price&page=2"));
        mvc.perform(get("/laptops?category=OFFICE_STUDY&q=&sort="))
                .andExpect(status().isMovedPermanently())
                .andExpect(header().string("Location", "/laptops?category=DOCUMENT"));
    }

    @Test
    void nameSearchFindsOperationalExamplesAndShowsEmptyState() throws Exception {
        List<Long> ids = new ArrayList<>();
        try {
            ids.add(create("LG전자 2025 그램 프로16 16Z90TR", 1_000_000, "125U", 16, 512, 1.2, "Intel Graphics", 16));
            ids.add(create("LG전자 2024 그램16 16Z90S", 1_000_000, "125U", 16, 512, 1.2, "Intel Graphics", 16));
            ids.add(create("LG 그램 AI 14", 1_000_000, "125U", 16, 512, 1.2, "Intel Graphics", 14));
            ids.add(create("삼성전자 갤럭시북6 울트라", 1_000_000, "125U", 16, 512, 1.2, "Intel Graphics", 16));
            ids.add(create("HP 오멘 16-am0123TX", 1_000_000, "255H", 16, 512, 2.3, "RTX5060", 16));
            ids.add(create("APPLE 맥북에어15 M5", 1_000_000, "125U", 16, 512, 1.2, "Intel Graphics", 15));
            ids.add(create("Apple 맥북 에어 13 M5", 1_000_000, "125U", 16, 512, 1.2, "Intel Graphics", 13));
            ids.add(create("APPLE 맥북에어13 M5", 1_000_000, "125U", 16, 512, 1.2, "Intel Graphics", 13));

            assertThat(searchNames("LG 그램 16")).containsExactlyInAnyOrder(
                    "LG전자 2025 그램 프로16 16Z90TR", "LG전자 2024 그램16 16Z90S");
            assertThat(searchNames("갤럭시 북")).containsExactly("삼성전자 갤럭시북6 울트라");
            assertThat(searchNames("오멘 hp")).containsExactly("HP 오멘 16-am0123TX");
            assertThat(searchNames("맥북 에어")).containsExactlyInAnyOrder(
                    "APPLE 맥북에어15 M5", "Apple 맥북 에어 13 M5", "APPLE 맥북에어13 M5");
            assertThat(searchNames("맥북에어")).containsExactlyInAnyOrder(
                    "APPLE 맥북에어15 M5", "Apple 맥북 에어 13 M5", "APPLE 맥북에어13 M5");
            assertThat(searchNames("16 그램 LG")).containsExactlyInAnyOrder(
                    "LG전자 2025 그램 프로16 16Z90TR", "LG전자 2024 그램16 16Z90S");

            String empty = mvc.perform(get("/laptops?q=없는상품검색어"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(empty).contains("찾는 노트북이 도감에 없어요", "내 조건으로 추천받기", "href=\"/recommends\"");
        } finally {
            for (Long id : ids) {
                catalog.disable(id);
            }
        }
    }

    @Test
    void priceSortUsesVisiblePriceAndPutsHiddenPriceLast() throws Exception {
        List<Long> ids = new ArrayList<>();
        try {
            long visible = create("보이는 가격", 500_000, "125U", 16, 512, 1.2, "Intel Graphics", 14);
            long hidden = create("숨긴 가격", 100_000, "125U", 16, 512, 1.2, "Intel Graphics", 14);
            long expensive = create("비싼 가격", 900_000, "125U", 16, 512, 1.2, "Intel Graphics", 14);
            jdbc.update("update laptop set price = 0 where id = ?", hidden);
            ids.addAll(List.of(visible, hidden, expensive));

            assertThat(categoryNames("DOCUMENT")).containsExactly("보이는 가격", "비싼 가격", "숨긴 가격");
        } finally {
            for (Long id : ids) {
                catalog.disable(id);
            }
        }
    }

    @Test
    void legacyCheckAddressesRedirectPermanentlyToCatalog() throws Exception {
        mvc.perform(get("/check"))
                .andExpect(status().isMovedPermanently())
                .andExpect(header().string("Location", "/laptops"));
        mvc.perform(get("/check?id=123"))
                .andExpect(status().isMovedPermanently())
                .andExpect(header().string("Location", "/laptops/123"));
        mvc.perform(get("/check?id=abc"))
                .andExpect(status().isMovedPermanently())
                .andExpect(header().string("Location", "/laptops"));
        mvc.perform(get("/check?id=0"))
                .andExpect(status().isMovedPermanently())
                .andExpect(header().string("Location", "/laptops"));
        String encoded = URLEncoder.encode("LG 그램 16", StandardCharsets.UTF_8);
        mvc.perform(get("/check?q=LG 그램 16"))
                .andExpect(status().isMovedPermanently())
                .andExpect(header().string("Location", "/laptops?q=" + encoded));
        mvc.perform(get("/check?id=123&q=foo"))
                .andExpect(status().isMovedPermanently())
                .andExpect(header().string("Location", "/laptops/123"));
        mvc.perform(get("/check?id=abc&q=foo"))
                .andExpect(status().isMovedPermanently())
                .andExpect(header().string("Location", "/laptops"));
        mvc.perform(post("/check/interpret")
                        .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                        .param("text", "삼성 노트북"))
                .andExpect(status().isNotFound());
    }

    private long create(String name, int price, String cpu, Integer ram, Integer storage,
                        Double weight, String gpu, Integer screen) {
        return catalog.create(new CatalogInput(
                name,
                "https://link.coupang.com/a/filter-" + name.hashCode() + "-" + System.nanoTime(),
                price,
                null,
                cpu,
                ram,
                storage,
                weight,
                gpu,
                null,
                screen,
                "Windows 11 Home",
                null,
                Manufacturer.fromProductName(name).map(Enum::name).orElse("SAMSUNG"))).id();
    }

    private List<String> categoryNames(String category) throws Exception {
        return categoryNames(category, null);
    }

    private List<String> categoryNames(String category, String sort) throws Exception {
        var request = get("/laptops").param("category", category);
        if (sort != null) {
            request.param("sort", sort);
        }
        var result = mvc.perform(request).andExpect(status().isOk()).andReturn();
        var page = (going9.laptopgg.catalog.PublicCatalogPage) result.getModelAndView().getModel().get("catalog");
        return page.rows().stream().map(going9.laptopgg.catalog.PublicCatalogCard::name).toList();
    }

    private List<String> searchNames(String query) throws Exception {
        var result = mvc.perform(get("/laptops").param("q", query)).andExpect(status().isOk()).andReturn();
        var page = (going9.laptopgg.catalog.PublicCatalogPage) result.getModelAndView().getModel().get("catalog");
        return page.rows().stream().map(going9.laptopgg.catalog.PublicCatalogCard::name).toList();
    }

    @Test
    void directoryOnlyIndexesPublishedProductsAndImagePatchNeverChangesPriceDateOrPublication() throws Exception {
        CatalogLaptop record = catalog.create(new CatalogInput(
                "LG Discovery test", "https://link.coupang.com/a/discovery-test", 515000));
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
                        null,
                        "SAMSUNG")).id());
            }
            ids.add(catalog.create(new CatalogInput(
                    "단일 노트북", "https://link.coupang.com/a/single-label", 700000,
                    null, null, null, null, null, null, null, null, null, null, "SAMSUNG")).id());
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
