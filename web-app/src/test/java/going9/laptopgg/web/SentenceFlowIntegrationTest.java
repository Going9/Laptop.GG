package going9.laptopgg.web;

import going9.laptopgg.ai.InterpretedNeeds;
import going9.laptopgg.ai.NeedsInterpreter;
import going9.laptopgg.ai.NeedsTemplateMerger;
import going9.laptopgg.catalog.CatalogInput;
import going9.laptopgg.catalog.CatalogLaptop;
import going9.laptopgg.catalog.CatalogService;
import going9.laptopgg.insight.InsightEvent;
import going9.laptopgg.insight.InsightRecorder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.net.URI;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "LAPTOPGG_AFFILIATE_ONLY=true",
        "spring.datasource.url=jdbc:h2:mem:sentence-flow;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SentenceFlowIntegrationTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private CatalogService catalog;

    @MockitoBean
    private NeedsInterpreter interpreter;

    @MockitoBean
    private InsightRecorder insights;

    @BeforeEach
    void fixtures() {
        jdbc.update("delete from laptop_spec_evidence");
        jdbc.update("delete from laptop_offer_price_history");
        jdbc.update("delete from comment");
        jdbc.update("delete from laptop");
        create("문서 추천 노트북", 700_000, 16, 512, 1.2);
        create("영상 추천 노트북", 1_100_000, 32, 1024, 1.5);
    }

    @Test
    void aiWithCategoryAndBudgetRedirectsToResultWithCookieAndRecordsOnce() throws Exception {
        InterpretedNeeds interpreted = new InterpretedNeeds(
                true, "STUDENT", List.of("LIGHT_GAME"), 1_200_000,
                List.of(new NeedsTemplateMerger.Change("ram", "MUST", 32L)),
                List.of("터치"));
        when(interpreter.interpret(eq("문장 원문은 어디에도 남지 않아요"), any())).thenReturn(interpreted);

        MvcResult postResult = mvc.perform(post("/recommends/interpret")
                        .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                        .param("text", "문장 원문은 어디에도 남지 않아요"))
                .andExpect(status().isSeeOther())
                .andReturn();
        String location = postResult.getResponse().getHeader("Location");
        assertThat(location).startsWith("/recommends/result?")
                .contains("category=STUDENT", "also=LIGHT_GAME", "budget=1200000", "set=ram:MUST:32")
                .doesNotContain("문장", "%EB%AC%B8", "터치", "purpose=");
        String setCookie = postResult.getResponse().getHeader("Set-Cookie");
        assertThat(setCookie).contains("needs_unmatched=", "Path=/recommends", "HttpOnly",
                "SameSite=Lax", "Max-Age=600");
        verify(insights, times(1)).record(eq(InsightEvent.INTERPRET_AI), eq(""), isNull(), any());
        verify(insights, never()).record(eq(InsightEvent.RESULT_SHOWN), any(), any(), any());

        MvcResult result = mvc.perform(get(URI.create(location))
                        .cookie(new jakarta.servlet.http.Cookie("needs_unmatched",
                                setCookie.substring(setCookie.indexOf('=') + 1, setCookie.indexOf(';')))))
                .andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("Max-Age=0")))
                .andReturn();
        String html = result.getResponse().getContentAsString();
        assertThat(html).contains("추천 결과", "대학생 과제", "「터치」는 아직 반영하지 못했어요.")
                .doesNotContain("문장 원문은 어디에도 남지 않아요");
        verify(insights, times(1)).record(eq(InsightEvent.RESULT_SHOWN), eq("A"), any(), any());
        verify(insights, times(2)).record(any(), any(), any(), any());
    }

    @Test
    void aiMissingBudgetAsksOnlyBudgetCardThenRedirectsResult() throws Exception {
        InterpretedNeeds interpreted = new InterpretedNeeds(
                true, "STUDENT", List.of(), null,
                List.of(new NeedsTemplateMerger.Change("weight", "WANT", 1.3)), List.of());
        when(interpreter.interpret(eq("예산만 없어요"), any())).thenReturn(interpreted);
        String location = mvc.perform(post("/recommends/interpret")
                        .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                        .param("text", "예산만 없어요"))
                .andExpect(status().isSeeOther())
                .andReturn().getResponse().getHeader("Location");
        assertThat(location).startsWith("/recommends/ask?")
                .contains("category=STUDENT", "set=weight:WANT:1.3")
                .doesNotContain("문장", "예산만");
        String html = mvc.perform(get(URI.create(location)))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Robots-Tag", "noindex, nofollow"))
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("예산은 얼마까지 괜찮으세요?", "card-budget", "확인")
                .doesNotContain("주로 무엇을 하세요?", "1 / 1");
        MvcResult redirect = mvc.perform(get("/recommends/ask")
                        .param("category", "STUDENT")
                        .param("budget", "1500000")
                        .param("set", "weight:WANT:1.3"))
                .andExpect(status().isSeeOther())
                .andReturn();
        assertThat(redirect.getResponse().getHeader("Location")).startsWith("/recommends/result?")
                .contains("category=STUDENT", "budget=1500000", "set=weight:WANT:1.3");
    }

    @Test
    void aiFailureAsksCategoryWithFailureNotice() throws Exception {
        when(interpreter.interpret(eq("읽지 못할 문장"), any())).thenReturn(InterpretedNeeds.failed());
        String location = mvc.perform(post("/recommends/interpret")
                        .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                        .param("text", "읽지 못할 문장"))
                .andExpect(status().isSeeOther())
                .andReturn().getResponse().getHeader("Location");
        assertThat(location).startsWith("/recommends/ask?")
                .contains("failed=interpret")
                .doesNotContain("읽지 못할 문장");
        String html = mvc.perform(get(URI.create(location)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("문장을 읽지 못했어요. 쓰는 일을 골라 주세요.", "주로 무엇을 하세요?",
                "대학생 과제", "맥북");
        verify(insights, times(1)).record(eq(InsightEvent.INTERPRET_AI), eq(""), isNull(), any());
    }

    private void create(String name, int price, int ram, int storage, double weight) {
        catalog.create(new CatalogInput(
                name,
                "https://link.coupang.com/a/sf-" + name.hashCode() + "-" + System.nanoTime(),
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
    }
}
