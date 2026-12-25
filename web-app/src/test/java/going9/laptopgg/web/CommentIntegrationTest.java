package going9.laptopgg.web;

import going9.laptopgg.catalog.CatalogInput;
import going9.laptopgg.catalog.CatalogLaptop;
import going9.laptopgg.catalog.CatalogService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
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

    @Test
    void commentApiAndPageShareValidationPasswordAndRedirectBehavior() throws Exception {
        CatalogLaptop laptop = catalog.create(new CatalogInput(
                "댓글 노트북", "https://link.coupang.com/a/" + UUID.randomUUID(), 900_000));
        long id = laptop.id();
        String password = UUID.randomUUID().toString();
        String content255 = "가".repeat(255);
        String content256 = "가".repeat(256);

        mvc.perform(post("/api/comments").contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson(id, "작성자", content256, password)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("bad_request"));
        mvc.perform(post("/api/comments").contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson(id, "작성자", content255, password)))
                .andExpect(status().isOk());
        String list = mvc.perform(get("/api/comments").param("laptopId", String.valueOf(id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].author").value("작성자"))
                .andExpect(jsonPath("$[0].content").value(content255))
                .andReturn().getResponse().getContentAsString();
        assertThat(list).doesNotContain(password, "passWord", "password");
        long commentId = 1L;

        mvc.perform(post("/comments")
                        .param("laptopId", String.valueOf(id)).param("author", "폼작성자")
                        .param("passWord", password).param("content", content256))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("입력값을 다시 확인")));
        mvc.perform(post("/comments")
                        .param("laptopId", String.valueOf(id)).param("author", "폼작성자")
                        .param("passWord", password).param("content", "폼 댓글"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/laptops/" + id));
        String detail = mvc.perform(get("/laptops/" + id))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(detail).contains("폼 댓글", "폼작성자", "/comments/" + commentId + "/edit",
                "/comments/" + commentId + "/delete");
        long secondId = commentId + 1;

        mvc.perform(post("/comments/" + secondId + "/edit")
                        .param("passWord", password + "wrong").param("content", "수정"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("403")));
        mvc.perform(post("/comments/" + secondId + "/edit")
                        .param("passWord", password).param("content", "수정된 댓글"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/laptops/" + id));
        mvc.perform(put("/api/comments/" + commentId + "/edit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passWord\":\"" + password + "\",\"content\":\"API 수정\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/comments").param("laptopId", String.valueOf(id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].content").value("API 수정"))
                .andExpect(jsonPath("$[1].content").value("수정된 댓글"));

        mvc.perform(post("/comments/" + secondId + "/delete")
                        .param("passWord", password))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/laptops/" + id));
        mvc.perform(delete("/api/comments/" + commentId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passWord\":\"" + password + "\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/comments").param("laptopId", String.valueOf(id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mvc.perform(post("/api/comments").contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson(999999L, "작성자", "내용", password)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("not_found"));
    }

    private static String requestJson(long laptopId, String author, String content, String password) {
        return "{\"laptopId\":" + laptopId + ",\"author\":\"" + author + "\",\"content\":\""
                + content + "\",\"passWord\":\"" + password + "\"}";
    }
}
