package going9.laptopgg.web;

import going9.laptopgg.question.*;
import going9.laptopgg.config.PasswordHasher;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:question-flow;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ActiveProfiles("test")
class QuestionIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired QuestionService service;
    @Autowired going9.laptopgg.ai.AiCallLimiter aiLimiter;
    @org.springframework.test.context.bean.override.mockito.MockitoSpyBean PasswordHasher hasher;
    @MockitoBean Clock clock;
    static AtomicLong time = new AtomicLong(1800000000000L);
    String address;
    String password;
    @BeforeEach void reset() {
        jdbc.update("delete from question");
        long now = time.addAndGet(601000);
        when(clock.millis()).thenReturn(now);
        when(clock.instant()).thenReturn(Instant.ofEpochMilli(now));
        address = UUID.randomUUID().toString();
        password = UUID.randomUUID().toString();
        doAnswer(invocation -> {
            assertThat(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            return invocation.callRealMethod();
        }).when(hasher).hash(anyString());
        doAnswer(invocation -> {
            assertThat(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            return invocation.callRealMethod();
        }).when(hasher).matches(anyString(), anyString());
    }
    ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(r -> { r.setRemoteAddr(address); return r; }));
    }
    long create(String title, String content) throws Exception {
        String location = perform(post("/questions").param("title", title).param("content", content).param("passWord", password))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
    }
    @Test void writingReadingReplyingDeletingAndEscaping() throws Exception {
        perform(get("/questions")).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("올라온 문의"))));
        long id = create("<script>alert(1)</script>", "본문\n<a href='/'>주소</a>");
        assertThat(jdbc.queryForObject("select pass_word from question where id=?", String.class, id))
                .isNotEqualTo(password).startsWith("$2");
        perform(get("/questions")).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("&lt;script&gt;")));
        String html = perform(get("/questions/" + id)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(html).contains("noindex", "&lt;a href=").doesNotContain(password, "<script>alert");
        perform(post("/questions/" + id + "/replies").param("content", "유지할 답글").param("passWord", password + "wrong"))
                .andExpect(status().isForbidden()).andExpect(content().string(org.hamcrest.Matchers.containsString("유지할 답글")));
        perform(post("/questions/" + id + "/replies").param("content", "글쓴이 답글").param("passWord", password).param("curator", "true"))
                .andExpect(status().is3xxRedirection());
        assertThat(service.replies(id)).hasSize(1).allMatch(r -> !r.isCurator());
        perform(post("/questions/" + id + "/delete").param("passWord", password + "wrong")).andExpect(status().isForbidden());
        perform(post("/questions/" + id + "/delete").param("passWord", password)).andExpect(redirectedUrl("/questions"));
        assertThat(jdbc.queryForObject("select count(*) from question_reply where question_id=?", Long.class, id)).isZero();
        perform(get("/questions/" + id)).andExpect(status().isNotFound());
    }
    @Test void adminAuthenticationCsrfAndReplyDeletion() throws Exception {
        long id = create("관리자 확인", "내용");
        mvc.perform(get("/admin/questions")).andExpect(status().isUnauthorized());
        mvc.perform(get("/admin/questions/" + id)).andExpect(status().isUnauthorized());
        mvc.perform(post("/admin/questions/" + id + "/replies").with(user("admin").roles("ADMIN")).param("content", "답변"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/questions/" + id + "/replies").with(user("admin").roles("ADMIN")).with(csrf()).param("content", "<b>큐레이터</b>"))
                .andExpect(status().is3xxRedirection());
        assertThat(service.replies(id)).hasSize(1).allMatch(QuestionReply::isCurator);
        String html = perform(get("/questions/" + id)).andReturn().getResponse().getContentAsString();
        assertThat(html).contains("&lt;b&gt;큐레이터&lt;/b&gt;", "답변 완료").doesNotContain("name=\"robots\"");
        mvc.perform(get("/admin/questions").with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
        mvc.perform(get("/admin/questions/" + id).with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
        long reply = service.replies(id).getFirst().getId();
        mvc.perform(post("/admin/questions/" + id + "/replies/" + reply + "/delete").with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertThat(service.replies(id)).isEmpty();
        mvc.perform(post("/admin/questions/" + id + "/delete").with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(redirectedUrl("/admin/questions"));
    }
    @Test void lengthsPasswordsAndSharedVisitorLimit() throws Exception {
        for (String invalid : List.of("abc", "가".repeat(25), "a".repeat(73))) {
            perform(post("/questions").param("title", "제목").param("content", "내용").param("passWord", invalid)).andExpect(status().isBadRequest());
        }
        perform(post("/questions").param("title", "가".repeat(81)).param("content", "내용").param("passWord", password)).andExpect(status().isBadRequest());
        perform(post("/questions").param("title", "제목").param("content", "가".repeat(2001)).param("passWord", password)).andExpect(status().isBadRequest());
        password = "가".repeat(24);
        long id = create("가".repeat(80), "나".repeat(2000));
        perform(post("/questions/" + id + "/replies").param("content", "다".repeat(2001)).param("passWord", password)).andExpect(status().isBadRequest());
        perform(post("/questions/" + id + "/replies").param("content", "다".repeat(2000)).param("passWord", password)).andExpect(status().is3xxRedirection());
        perform(post("/questions/" + id + "/delete").param("passWord", "wrong")).andExpect(status().isForbidden());
        perform(post("/questions/" + id + "/replies").param("content", "내용").param("passWord", "wrong")).andExpect(status().isForbidden());
        clearInvocations(hasher);
        perform(post("/questions/" + id + "/delete").param("passWord", password)).andExpect(status().isTooManyRequests());
        verifyNoInteractions(hasher);
        perform(get("/questions/" + id)).andExpect(status().isOk());
        assertThat(service.replies(id)).hasSize(1);
        address = UUID.randomUUID().toString(); password = "abcd";
        create("4자", "경계");
        password = "a".repeat(72); create("72바이트", "경계");
    }
    @Test void paginationAndAdminLatestReplyPriority() throws Exception {
        long waiting = service.create("답변 없음", "내용", password);
        long done = service.create("답변 완료", "내용", password);
        service.curatorReply(done, "완료");
        long followup = service.create("추가 질문", "내용", password);
        service.curatorReply(followup, "첫 답변");
        service.reply(followup, "추가", password);
        assertThat(service.list(1, true).rows()).extracting(QuestionService.Summary::id).containsExactly(followup, waiting, done);
        for (int n = 0; n < 18; n++) service.create("문의 " + n, "내용", password);
        assertThat(service.list(1, false).rows()).hasSize(20);
        assertThat(service.list(2, false).rows()).hasSize(1);
        assertThat(service.list(1, false).pages()).isEqualTo(2);
        perform(get("/questions?page=2")).andExpect(status().isOk());
    }
    @Test void globalLimitIsIndependentOfVisitorAndAi() throws Exception {
        for (int n = 0; n < 30; n++) {
            address = "global-" + n;
            perform(post("/questions").param("passWord", "bad")).andExpect(status().isBadRequest());
        }
        address = "global-extra";
        perform(post("/questions")).andExpect(status().isTooManyRequests());
        assertThat(aiLimiter.tryAcquire("independent-ai-client")).isTrue();
        perform(get("/questions")).andExpect(status().isOk());
    }
}

