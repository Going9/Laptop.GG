package going9.laptopgg.web;

import going9.laptopgg.catalog.CatalogInput;
import going9.laptopgg.catalog.CatalogService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:instagram;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InstagramCollectionIntegrationTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private CatalogService catalog;

    @Test
    void realPageReflectsOrderedActiveProductsAndAuthenticatedEditorialChangesOnly() throws Exception {
        Long id = catalog.create(new CatalogInput(
                "LG 현재 상품", "https://link.coupang.com/a/ig-ex", 515000)).id();
        String api = "/api/admin/laptops/collections/instagram/design-test";
        var admin = user("editor").roles("ADMIN");
        String payload = "{\"title\":\"게시글 제목\",\"postedOn\":\"2026-12-22\","
                + "\"postCode\":\"INSTAG001\",\"productIds\":[%s]}";
        mvc.perform(put(api).contentType("application/json").content(payload.formatted(id)))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/laptops/collections/instagram"))
                .andExpect(status().isUnauthorized());
        mvc.perform(put(api).contentType("application/json").content(payload.formatted(id + "," + id))
                        .with(admin))
                .andExpect(status().isBadRequest());
        mvc.perform(put(api).contentType("application/json").content(payload.formatted("999999"))
                        .with(admin))
                .andExpect(status().isBadRequest());
        mvc.perform(put(api).contentType("application/json").content(payload.formatted(id))
                        .with(admin))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.post.postedOn").value("2026-12-22"));
        assertThat(page()).contains("게시글 제목", "/laptops/" + id, "515,000원", "현재 상품", "INSTAG001")
                .doesNotContain("link.coupang.com");
        catalog.disable(id);
        assertThat(page()).contains("1번 제품은 현재 공개되지 않습니다.")
                .doesNotContain("/laptops/" + id, "현재 상품", "515,000원");
        mvc.perform(delete(api).with(admin)).andExpect(status().isNoContent());
        assertThat(page()).contains("아직 등록된 게시물이 없습니다.").doesNotContain("게시글 제목");
    }

    @Test
    void instagramInputRejectsNulAndControlCharacters() throws Exception {
        Long id = catalog.create(new CatalogInput(
                "LG 제어 문자 상품", "https://link.coupang.com/a/ig-control", 515000)).id();
        String api = "/api/admin/laptops/collections/instagram/control-test";
        var admin = user("editor").roles("ADMIN");
        mvc.perform(put(api).contentType("application/json").content(
                        "{\"title\":\"bad\\u0000title\",\"postedOn\":\"2026-12-22\","
                                + "\"postCode\":\"INSTAG002\",\"productIds\":[" + id + "]}")
                        .with(admin))
                .andExpect(status().isBadRequest());
        mvc.perform(put(api).contentType("application/json").content(
                        "{\"title\":\"bad\\u0007title\",\"postedOn\":\"2026-12-22\","
                                + "\"postCode\":\"INSTAG003\",\"productIds\":[" + id + "]}")
                        .with(admin))
                .andExpect(status().isBadRequest());
        catalog.disable(id);
    }

    private String page() throws Exception {
        return mvc.perform(get("/instagram")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }
}
