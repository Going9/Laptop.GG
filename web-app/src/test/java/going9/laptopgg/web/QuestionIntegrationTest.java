package going9.laptopgg.web;

import going9.laptopgg.ai.AiCallLimiter;
import going9.laptopgg.catalog.InvalidCommandException;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.catalog.PublicCatalogCard;
import going9.laptopgg.config.PasswordHasher;
import going9.laptopgg.question.QuestionReply;
import going9.laptopgg.question.QuestionService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:question-flow;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ActiveProfiles("test")
class QuestionIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    QuestionService service;

    @Autowired
    AiCallLimiter aiLimiter;

    @MockitoSpyBean
    PasswordHasher hasher;

    @MockitoBean
    Clock clock;

    @MockitoBean
    PublicCatalog catalog;

    @Test
    void attachedQuestionsNormalizeAndPreserveContextWithoutGrantingAuthority() throws Exception {
        var first = new PublicCatalogCard(4L, "공개 제품", null, 900000, null, 16, 512, clock.instant());
        var second = new PublicCatalogCard(5L, "다른 제품", null, 950000, null, 16, 512, clock.instant());
        when(catalog.cardsByIds(anyCollection())).thenReturn(Map.of(4L, first, 5L, second));
        perform(get("/questions/new")).andExpect(redirectedUrl("/questions"));
        perform(get("/questions/new?laptops=bad,1,9223372036854775808")).andExpect(redirectedUrl("/questions"));
        for (String ids : List.of("", "4", "5,4,5,1")) {
            var form = perform(get("/questions/new").param("laptops", ids).param("category", "OFFICE").param("budget", "150만원"))
                    .andExpect(status().isOk()).andReturn().getModelAndView();
            assertThat(form.getModel()).doesNotContainKey("myQuestions");
            var attachment = (QuestionContext.Attachment) form.getModel().get("attachment");
            assertThat(attachment.products()).hasSize(ids.isEmpty() ? 0 : ids.equals("4") ? 1 : 2);
            assertThat(attachment.conditionLine()).isEqualTo("직장인 사무 · 150만원 이하");
            assertThat(attachment.defaultTitle()).doesNotContain("이하");
            if (ids.equals("5,4,5,1")) {
                assertThat(attachment.laptopIds()).isEqualTo("5,4");
                assertThat(attachment.defaultTitle()).isEqualTo("직장인 사무 150만원, 둘 중 뭐가 나을까요?");
            }
            String location = perform(post("/questions").param("title", "확인").param("content", "")
                            .param("passWord", password).param("laptops", ids).param("resultQuery", "category=OFFICE&budget=150만원")
                            .param("attachedForm", "true"))
                    .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
            long id = Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
            assertThat(service.get(id).getContent()).isEmpty();
            assertThat(service.get(id).getResultQuery()).isEqualTo("category=OFFICE&budget=1500000");
            perform(get(location)).andExpect(content().string(containsString("/recommends/result?category=OFFICE&amp;budget=1500000")))
                    .andExpect(content().string(containsString("class=\"button button-small\"")))
                    .andExpect(content().string(not(containsString("class=\"thread-text\"></p>"))));
            var thread = perform(get(location)).andReturn().getModelAndView();
            assertThat(thread.getModel()).doesNotContainKey("myQuestions");
            perform(post(location + "/delete").cookie(new Cookie("my_questions", String.valueOf(id)))
                    .param("passWord", "wrong")).andExpect(status().isForbidden());
            address = UUID.randomUUID().toString();
        }
        var error = perform(post("/questions").param("title", "유지").param("content", "")
                        .param("passWord", password).param("attachedForm", "true")
                        .param("resultQuery", "category=INVALID&budget=broken").param("laptops", "1,bad"))
                .andExpect(status().isBadRequest()).andReturn().getModelAndView();
        assertThat(error.getViewName()).isEqualTo("question-new");
        assertThat(error.getModel().get("title")).isEqualTo("유지");
    }

    static AtomicLong time = new AtomicLong(1800000000000L);

    String address;

    String password;

    @BeforeEach
    void reset() {
        jdbc.update("delete from question");
        long now = time.addAndGet(601000);
        when(clock.millis()).thenReturn(now);
        when(clock.instant()).thenReturn(Instant.ofEpochMilli(now));
        address = UUID.randomUUID().toString();
        password = UUID.randomUUID().toString();
        doAnswer(invocation -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            return invocation.callRealMethod();
        }).when(hasher).hash(anyString());
        doAnswer(invocation -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            return invocation.callRealMethod();
        }).when(hasher).matches(anyString(), anyString());
    }

    ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(r -> {
            r.setRemoteAddr(address);
            return r;
        }));
    }

    long create(String title, String content) throws Exception {
        String location = perform(post("/questions").param("title", title).param("content", content).param("passWord", password))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
    }

    @Test
    void writingReadingReplyingDeletingAndEscaping() throws Exception {
        perform(get("/questions")).andExpect(status().isOk()).andExpect(content().string(not(containsString("올라온 문의"))));
        long id = create("<script>alert(1)</script>", "본문\n<a href='/'>주소</a>");
        assertThat(jdbc.queryForObject("select pass_word from question where id=?", String.class, id))
                .isNotEqualTo(password).startsWith("$2");
        perform(get("/questions")).andExpect(status().isOk()).andExpect(content().string(containsString("&lt;script&gt;")));
        String html = perform(get("/questions/" + id)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(html).contains("noindex", "&lt;a href=").doesNotContain(password, "<script>alert");
        perform(post("/questions/" + id + "/replies").param("content", "유지할 답글").param("passWord", password + "wrong"))
                .andExpect(status().isForbidden()).andExpect(content().string(containsString("유지할 답글")));
        perform(post("/questions/" + id + "/replies").param("content", "글쓴이 답글").param("passWord", password).param("curator", "true"))
                .andExpect(status().is3xxRedirection());
        assertThat(service.replies(id)).hasSize(1).allMatch(r -> !r.isCurator());
        perform(post("/questions/" + id + "/delete").param("passWord", password + "wrong")).andExpect(status().isForbidden());
        perform(post("/questions/" + id + "/delete").param("passWord", password)).andExpect(redirectedUrl("/questions"));
        assertThat(jdbc.queryForObject("select count(*) from question_reply where question_id=?", Long.class, id)).isZero();
        perform(get("/questions/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void adminAuthenticationCsrfAndReplyDeletion() throws Exception {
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

    @Test
    void lengthsPasswordsAndSharedVisitorLimit() throws Exception {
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
        address = UUID.randomUUID().toString();
        password = "abcd";
        create("4자", "경계");
        password = "a".repeat(72);
        create("72바이트", "경계");
    }

    @Test
    void paginationAndAdminLatestReplyPriority() throws Exception {
        long waiting = service.create("답변 없음", "내용", password);
        long done = service.create("답변 완료", "내용", password);
        service.curatorReply(done, "완료");
        long followup = service.create("추가 질문", "내용", password);
        service.curatorReply(followup, "첫 답변");
        service.reply(followup, "추가", password);
        assertThat(service.list(1, true).rows()).extracting(QuestionService.Summary::id).containsExactly(followup, waiting, done);
        for (int n = 0; n < 18; n++) {
            service.create("문의 " + n, "내용", password);
        }
        assertThat(service.list(1, false).rows()).hasSize(20);
        assertThat(service.list(2, false).rows()).hasSize(1);
        assertThat(service.list(1, false).pages()).isEqualTo(2);
        perform(get("/questions?page=2")).andExpect(status().isOk());
    }

    @Test
    void recentQuestionsKeepCookieOrderAndLimitTwo() throws Exception {
        long first = service.create("첫째", "내용", password);
        long second = service.create("둘째", "내용", password);
        long third = service.create("셋째", "내용", password);
        service.curatorReply(second, "답변");
        var recent = service.recent(List.of(third, second, first));
        assertThat(recent).extracting(QuestionService.Summary::id).containsExactly(third, second);
        assertThat(recent).extracting(QuestionService.Summary::answered).containsExactly(false, true);
    }

    @Test
    void writingErrorAppearsFirstInsideComposerAndKeepsInputsWithoutPassword() throws Exception {
        String html = perform(post("/questions").param("title", "").param("content", "유지할 본문")
                        .param("passWord", password))
                .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();
        int form = html.indexOf("class=\"composer board-form\"");
        int error = html.indexOf("제목을 적어 주세요.", form);
        int title = html.indexOf("class=\"board-title\"", form);
        assertThat(form).isGreaterThan(0);
        assertThat(error).isGreaterThan(form).isLessThan(title);
        assertThat(html).contains("유지할 본문").doesNotContain(password);
    }

    @Test
    void validationUsesFieldSpecificMessages() {
        assertThatThrownBy(() -> service.create("", "본문", password))
                .isInstanceOf(InvalidCommandException.class).hasMessage("제목을 적어 주세요.");
        assertThatThrownBy(() -> service.create("가".repeat(81), "본문", password))
                .hasMessage("제목은 80자까지 적을 수 있어요.");
        assertThatThrownBy(() -> service.create("제목", "", password))
                .hasMessage("본문을 적어 주세요.");
        assertThatThrownBy(() -> service.create("제목", "가".repeat(2001), password))
                .hasMessage("본문은 2,000자까지 적을 수 있어요.");
        assertThatThrownBy(() -> service.create("제목", "본문", "abc"))
                .hasMessage("비밀번호는 4자 이상으로 적어 주세요.");
        assertThatThrownBy(() -> service.create("제목", "본문", "가".repeat(25)))
                .hasMessage("비밀번호가 너무 길어요.");
        long id = service.create("제목", "본문", password);
        assertThatThrownBy(() -> service.reply(id, "", password)).hasMessage("답글을 적어 주세요.");
        assertThatThrownBy(() -> service.reply(id, "가".repeat(2001), password))
                .hasMessage("답글은 2,000자까지 적을 수 있어요.");
        assertThatThrownBy(() -> service.curatorReply(id, "")).hasMessage("답글을 적어 주세요.");
        assertThatThrownBy(() -> service.curatorReply(id, "가".repeat(2001)))
                .hasMessage("답글은 2,000자까지 적을 수 있어요.");
    }

    @Test
    void crLfIsNormalizedBeforeLengthsAndStorage() throws Exception {
        String title = "가".repeat(78) + "\r\n나";
        String content = "가" + "\r\n나".repeat(999) + "다";
        long id = create(title, content);
        assertThat(service.get(id).getTitle()).isEqualTo(title.replace("\r\n", "\n")).hasSize(80);
        assertThat(service.get(id).getContent()).isEqualTo(content.replace("\r\n", "\n")).hasSize(2000);
        perform(post("/questions/" + id + "/replies").param("content", content).param("passWord", password))
                .andExpect(status().is3xxRedirection());
        mvc.perform(post("/admin/questions/" + id + "/replies").with(user("admin").roles("ADMIN"))
                        .with(csrf()).param("content", content))
                .andExpect(status().is3xxRedirection());
        assertThat(service.replies(id)).hasSize(2)
                .allSatisfy(reply -> assertThat(reply.getContent()).isEqualTo(content.replace("\r\n", "\n")).hasSize(2000));
    }

    @Test
    void globalLimitIsIndependentOfVisitorAndAi() throws Exception {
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
