package going9.laptopgg.web;

import going9.laptopgg.catalog.CatalogInput;
import going9.laptopgg.catalog.CatalogLaptop;
import going9.laptopgg.catalog.CatalogService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "LAPTOPGG_AFFILIATE_ONLY=true",
        "spring.datasource.url=jdbc:h2:mem:comment-flow;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CommentIntegrationTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private CatalogService catalog;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void commentPageEnforcesLimitsPasswordHashAndRedirectBehavior() throws Exception {
        CatalogLaptop laptop = catalog.create(new CatalogInput(
                "LG 댓글 노트북", "https://link.coupang.com/a/" + UUID.randomUUID(), 900_000));
        long id = laptop.id();
        String password = UUID.randomUUID().toString();
        String content255 = "가".repeat(255);
        String content256 = "가".repeat(256);

        mvc.perform(post("/comments")
                        .param("laptopId", String.valueOf(id)).param("author", "작성자")
                        .param("passWord", password).param("content", content256))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("입력값을 다시 확인")));
        mvc.perform(post("/comments")
                        .param("laptopId", String.valueOf(id)).param("author", "작성자")
                        .param("passWord", password).param("content", content255))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/laptops/" + id));

        long commentId = jdbc.queryForObject(
                "select id from comment where laptop_id = ?", Long.class, id);
        String storedPassword = jdbc.queryForObject(
                "select pass_word from comment where id = ?", String.class, commentId);
        assertThat(storedPassword).isNotEqualTo(password).startsWith("$2");

        String detail = mvc.perform(get("/laptops/" + id))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(detail).contains(content255, "작성자", "/comments/" + commentId + "/edit",
                        "/comments/" + commentId + "/delete")
                .doesNotContain(password);

        mvc.perform(post("/comments/" + commentId + "/edit")
                        .param("passWord", password + "wrong").param("content", "수정"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("403")));
        mvc.perform(post("/comments/" + commentId + "/delete")
                        .param("passWord", password + "wrong"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/comments/" + commentId + "/edit")
                        .param("passWord", password).param("content", content256))
                .andExpect(status().isBadRequest());

        String updated255 = "나".repeat(255);
        mvc.perform(post("/comments/" + commentId + "/edit")
                        .param("passWord", password).param("content", updated255))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/laptops/" + id));
        detail = mvc.perform(get("/laptops/" + id))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(detail).contains(updated255, "작성자").doesNotContain(content255);

        mvc.perform(post("/comments/" + commentId + "/delete")
                        .param("passWord", password))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/laptops/" + id));
        detail = mvc.perform(get("/laptops/" + id))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(detail).doesNotContain(updated255);
        assertThat(jdbc.queryForObject(
                "select count(*) from comment where laptop_id = ?", Long.class, id)).isZero();

        mvc.perform(post("/comments")
                        .param("laptopId", "999999").param("author", "작성자")
                        .param("passWord", password).param("content", "내용"))
                .andExpect(status().isNotFound());
    }
}
